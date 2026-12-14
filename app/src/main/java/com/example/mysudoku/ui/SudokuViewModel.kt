package com.example.mysudoku.ui

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mysudoku.data.GameRepository
import com.example.mysudoku.data.PlayerData
import com.example.mysudoku.domain.Achievement
import com.example.mysudoku.domain.AppAppearance
import com.example.mysudoku.domain.BoardTheme
import com.example.mysudoku.domain.Difficulty
import com.example.mysudoku.domain.GameAids
import com.example.mysudoku.domain.GameSession
import com.example.mysudoku.domain.PlacementAudio
import com.example.mysudoku.domain.PuzzleGenerator
import com.example.mysudoku.domain.SudokuGenerator
import com.example.mysudoku.domain.SudokuGrid
import com.example.mysudoku.domain.SudokuHint
import com.example.mysudoku.domain.findHint
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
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
    val newGameOptions: NewGameOptions = NewGameOptions(),
    val celebrationGameId: String? = null,
)

internal data class NewGameOptions(
    val difficulty: Difficulty = Difficulty.EASY,
    val aids: GameAids = GameAids(highlightMatchingDigits = true, disableCompletedDigits = true),
    val theme: BoardTheme? = null,
)

internal sealed interface NewGameState {
    data object Closed : NewGameState
    data object Choosing : NewGameState
    data object Confirm : NewGameState
    data class Generating(val difficulty: Difficulty) : NewGameState
    data class Saving(val difficulty: Difficulty) : NewGameState
    data class Ready(val gameId: String) : NewGameState
    data object Failed : NewGameState
    data class Closing(val previous: NewGameState) : NewGameState
}

internal data class ClockReading(val gameId: String, val elapsedMillis: Long)

internal data class PlacementAudioEvent(val gameId: String, val audio: PlacementAudio)

internal class SudokuViewModel(
    private val repository: GameRepository,
    private val generator: PuzzleGenerator = SudokuGenerator(),
    private val generationDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val nowMillis: () -> Long = SystemClock::elapsedRealtime,
    private val nowEpochMillis: () -> Long = System::currentTimeMillis,
) : ViewModel() {
    private val _uiState = MutableStateFlow(SudokuUiState())
    val uiState = _uiState.asStateFlow()

    private val _clock = MutableStateFlow<ClockReading?>(null)
    val clock = _clock.asStateFlow()

    private val _placementAudio = MutableSharedFlow<PlacementAudioEvent>(extraBufferCapacity = 8)
    val placementAudio = _placementAudio.asSharedFlow()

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
            }.collect { player ->
                _uiState.update { state ->
                    val previous = state.player?.game
                    val celebration = player.game?.takeIf { it.victory != null }?.id?.takeIf { id ->
                        id == state.celebrationGameId || (previous?.id == id && previous.victory == null)
                    }
                    state.copy(player = player, celebrationGameId = celebration)
                }
            }
        }
    }

    fun onHomeShown() = save { repository.refreshAchievementSuggestion(nowEpochMillis()) }

    fun openNewGame(suggestion: Achievement? = null) {
        _uiState.update { state ->
            if (state.newGame != NewGameState.Closed) return@update state
            state.copy(
                newGame = NewGameState.Choosing,
                newGameOptions = state.newGameOptions.copy(
                    difficulty = (suggestion as? Achievement.Time)?.difficulty ?: state.newGameOptions.difficulty,
                    theme = (suggestion as? Achievement.ThemeWins)?.theme,
                ),
            )
        }
    }

    fun chooseDifficulty(difficulty: Difficulty) = updateNewGameOptions { copy(difficulty = difficulty) }

    fun setHighlightMatchingDigits(enabled: Boolean) = updateNewGameOptions {
        copy(aids = aids.copy(highlightMatchingDigits = enabled))
    }

    fun setHighlightRelatedCells(enabled: Boolean) = updateNewGameOptions {
        copy(aids = aids.copy(highlightRelatedCells = enabled))
    }

    fun setDisableCompletedDigits(enabled: Boolean) = updateNewGameOptions {
        copy(aids = aids.copy(disableCompletedDigits = enabled))
    }

    fun startNewGame() {
        val state = _uiState.value
        if (state.newGame != NewGameState.Choosing || state.player == null) return
        val game = state.player.game
        if (game != null && game.victory == null) {
            setNewGame(NewGameState.Confirm)
        } else {
            generate(state.newGameOptions)
        }
    }

    fun confirmReplacement() {
        val state = _uiState.value
        if (state.newGame == NewGameState.Confirm) generate(state.newGameOptions)
    }

    fun retryGeneration() {
        val state = _uiState.value
        if (state.newGame == NewGameState.Failed) generate(state.newGameOptions)
    }

    fun returnToDifficulties() {
        when (_uiState.value.newGame) {
            NewGameState.Confirm, NewGameState.Failed -> setNewGame(NewGameState.Choosing)
            else -> Unit
        }
    }

    fun closeNewGame(animate: Boolean = false) {
        when (val state = _uiState.value.newGame) {
            NewGameState.Closed, is NewGameState.Saving, is NewGameState.Ready -> Unit
            is NewGameState.Closing -> if (!animate) setNewGame(NewGameState.Closed) else Unit
            else -> {
                generationJob?.cancel()
                setNewGame(if (animate) NewGameState.Closing(state) else NewGameState.Closed)
            }
        }
    }

    fun onNewGameOpened(gameId: String) {
        if (_uiState.value.newGame == NewGameState.Ready(gameId)) setNewGame(NewGameState.Closed)
    }

    fun enterDigit(gameId: String, cell: Int, digit: Int) = play(gameId) { elapsed ->
        repository.enterDigit(gameId, elapsed, cell, digit)?.let { audio ->
            _placementAudio.emit(PlacementAudioEvent(gameId, audio))
        }
    }

    fun enterNote(gameId: String, cell: Int, digit: Int) = play(gameId) { elapsed ->
        repository.play(gameId, elapsed) { it.enterNote(cell, digit) }
    }

    fun undo(gameId: String) = play(gameId) { elapsed -> repository.play(gameId, elapsed, GameSession::undo) }

    suspend fun requestHint(gameId: String, board: SudokuGrid): SudokuHint? {
        val game = _uiState.value.player?.game?.takeIf { it.id == gameId && it.board == board && it.victory == null }
            ?: return null
        val hint = withContext(generationDispatcher) { game.findHint() }
        if (hint !is SudokuHint.Steps) return hint

        return try {
            if (repository.markHintUsed(gameId, board)) hint else null
        } catch (_: IOException) {
            _uiState.update { it.copy(writeFailed = true) }
            null
        }
    }

    fun dismissVictory(gameId: String) = save { repository.dismissVictory(gameId) }

    fun selectTheme(theme: BoardTheme) = save { repository.selectTheme(theme) }

    fun selectAppearance(appearance: AppAppearance) = save { repository.selectAppearance(appearance) }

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

    private fun play(gameId: String, move: suspend (elapsedMillis: Long) -> Unit) {
        val game = _uiState.value.player?.game?.takeIf { it.id == gameId } ?: return
        val elapsed = elapsedFor(game)
        save { move(elapsed) }
    }

    private fun generate(options: NewGameOptions) {
        val difficulty = options.difficulty
        val expectedGameId = _uiState.value.player?.game?.id
        setNewGame(NewGameState.Generating(difficulty))
        generationJob = viewModelScope.launch {
            try {
                val puzzle = withContext(generationDispatcher) {
                    val context = currentCoroutineContext()
                    generator.generate(difficulty, context::ensureActive)
                }
                setNewGame(NewGameState.Saving(difficulty))
                val game = GameSession(id = UUID.randomUUID().toString(), puzzle = puzzle, aids = options.aids)
                if (repository.replaceGame(expectedGameId, game, theme = options.theme)) {
                    setNewGame(NewGameState.Ready(game.id))
                } else {
                    setNewGame(NewGameState.Failed)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: IOException) {
                setNewGame(NewGameState.Failed)
            } catch (_: IllegalStateException) {
                setNewGame(NewGameState.Failed)
            }
        }
    }

    private fun setNewGame(newGame: NewGameState) = _uiState.update { it.copy(newGame = newGame) }

    private fun updateNewGameOptions(update: NewGameOptions.() -> NewGameOptions) {
        _uiState.update { state ->
            if (state.newGame == NewGameState.Choosing) state.copy(newGameOptions = state.newGameOptions.update())
            else state
        }
    }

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
