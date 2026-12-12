package com.example.mysudoku.ui

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mysudoku.data.GameRepository
import com.example.mysudoku.data.PlayerData
import com.example.mysudoku.domain.Difficulty
import com.example.mysudoku.domain.GameSession
import com.example.mysudoku.domain.PuzzleGenerator
import com.example.mysudoku.domain.SudokuGenerator
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class SudokuUiState(
    val player: PlayerData? = null,
    val readFailed: Boolean = false,
    val writeFailed: Boolean = false,
    val newGame: NewGameState = NewGameState.Closed,
)

internal sealed interface NewGameState {
    data object Closed : NewGameState
    data object Choosing : NewGameState
    data class Confirm(val difficulty: Difficulty) : NewGameState
    data class Generating(val difficulty: Difficulty) : NewGameState
    data class Saving(val difficulty: Difficulty) : NewGameState
    data class Ready(val gameId: String) : NewGameState
    data class Failed(val difficulty: Difficulty) : NewGameState
}

internal data class ClockReading(val gameId: String, val elapsedMillis: Long)

internal class SudokuViewModel(
    private val repository: GameRepository,
    private val generator: PuzzleGenerator = SudokuGenerator(),
    private val generationDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val nowMillis: () -> Long = SystemClock::elapsedRealtime,
) : ViewModel() {
    private val _uiState = MutableStateFlow(SudokuUiState())
    val uiState = _uiState.asStateFlow()

    private val _clock = MutableStateFlow<ClockReading?>(null)
    val clock = _clock.asStateFlow()

    private var readJob: Job? = null
    private var generationJob: Job? = null
    private var clockJob: Job? = null
    private var runningClock: RunningClock? = null

    init {
        readPlayer()
    }

    fun readPlayer() {
        if (readJob?.isActive == true) return
        _uiState.update { it.copy(readFailed = false) }
        readJob = viewModelScope.launch {
            repository.data.catch { error ->
                if (error !is IOException) throw error
                _uiState.update { it.copy(readFailed = true) }
            }.collect { player -> _uiState.update { it.copy(player = player) } }
        }
    }

    fun openNewGame() {
        if (_uiState.value.newGame == NewGameState.Closed) setNewGame(NewGameState.Choosing)
    }

    fun chooseDifficulty(difficulty: Difficulty) {
        val state = _uiState.value
        if (state.newGame != NewGameState.Choosing || state.player == null) return
        val game = state.player.game
        if (game != null && game.victory == null) {
            setNewGame(NewGameState.Confirm(difficulty))
        } else {
            generate(difficulty)
        }
    }

    fun confirmReplacement() {
        val choice = _uiState.value.newGame as? NewGameState.Confirm ?: return
        generate(choice.difficulty)
    }

    fun retryGeneration() {
        val failure = _uiState.value.newGame as? NewGameState.Failed ?: return
        generate(failure.difficulty)
    }

    fun returnToDifficulties() {
        when (_uiState.value.newGame) {
            is NewGameState.Confirm, is NewGameState.Failed -> setNewGame(NewGameState.Choosing)
            else -> Unit
        }
    }

    fun closeNewGame() {
        when (_uiState.value.newGame) {
            is NewGameState.Saving, is NewGameState.Ready -> return
            else -> {
                generationJob?.cancel()
                setNewGame(NewGameState.Closed)
            }
        }
    }

    fun onNewGameOpened(gameId: String) {
        if (_uiState.value.newGame == NewGameState.Ready(gameId)) setNewGame(NewGameState.Closed)
    }

    fun enterDigit(gameId: String, cell: Int, digit: Int) = play(gameId) { it.enterDigit(cell, digit) }

    fun undo(gameId: String) = play(gameId, GameSession::undo)

    fun dismissVictory(gameId: String) = save { repository.dismissVictory(gameId) }

    fun clearWriteFailure() = _uiState.update { it.copy(writeFailed = false) }

    fun resumeClock(gameId: String) {
        val game = _uiState.value.player?.game ?: return
        if (game.id != gameId || game.victory != null || runningClock?.gameId == gameId) return
        runningClock?.let { pauseClock(it.gameId) }
        val start = nowMillis()
        val clock = RunningClock(gameId, elapsedFor(game), start)
        runningClock = clock
        _clock.value = ClockReading(gameId, clock.initialMillis)
        clockJob = viewModelScope.launch {
            var lastSave = start
            while (true) {
                delay(TICK_MILLIS)
                val now = nowMillis()
                val elapsed = clock.elapsedAt(now)
                _clock.value = ClockReading(gameId, elapsed)
                if (now - lastSave >= SAVE_INTERVAL_MILLIS) {
                    lastSave = now
                    save { repository.checkpoint(gameId, elapsed) }
                }
            }
        }
    }

    fun pauseClock(gameId: String) {
        val clock = runningClock?.takeIf { it.gameId == gameId } ?: return
        val elapsed = clock.elapsedAt(nowMillis())
        runningClock = null
        clockJob?.cancel()
        _clock.value = ClockReading(gameId, elapsed)
        save { repository.checkpoint(gameId, elapsed) }
    }

    private fun elapsedFor(game: GameSession): Long {
        val active = runningClock?.takeIf { it.gameId == game.id }?.elapsedAt(nowMillis())
        val lastReading = _clock.value?.takeIf { it.gameId == game.id }?.elapsedMillis
        return maxOf(game.elapsedMillis, active ?: lastReading ?: 0)
    }

    private fun play(gameId: String, move: (GameSession) -> GameSession) {
        val game = _uiState.value.player?.game?.takeIf { it.id == gameId } ?: return
        val elapsed = elapsedFor(game)
        save { repository.play(game.id, elapsed, move) }
    }

    private fun generate(difficulty: Difficulty) {
        val expectedGameId = _uiState.value.player?.game?.id
        setNewGame(NewGameState.Generating(difficulty))
        generationJob = viewModelScope.launch {
            try {
                val puzzle = withContext(generationDispatcher) {
                    val context = currentCoroutineContext()
                    generator.generate(difficulty, context::ensureActive)
                }
                setNewGame(NewGameState.Saving(difficulty))
                val game = GameSession(id = UUID.randomUUID().toString(), puzzle = puzzle)
                if (repository.replaceGame(expectedGameId, game)) {
                    setNewGame(NewGameState.Ready(game.id))
                } else {
                    setNewGame(NewGameState.Failed(difficulty))
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: IOException) {
                setNewGame(NewGameState.Failed(difficulty))
            } catch (_: IllegalStateException) {
                setNewGame(NewGameState.Failed(difficulty))
            }
        }
    }

    private fun setNewGame(newGame: NewGameState) = _uiState.update { it.copy(newGame = newGame) }

    private fun save(action: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                action()
            } catch (_: IOException) {
                _uiState.update { it.copy(writeFailed = true) }
            }
        }
    }

    private data class RunningClock(val gameId: String, val initialMillis: Long, val startedAt: Long) {
        fun elapsedAt(now: Long): Long = initialMillis + (now - startedAt)
    }

    private companion object {
        const val TICK_MILLIS = 1_000L
        const val SAVE_INTERVAL_MILLIS = 5_000L
    }
}
