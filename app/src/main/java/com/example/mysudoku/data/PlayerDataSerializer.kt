package com.example.mysudoku.data

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.Serializer
import com.example.mysudoku.domain.Achievement
import com.example.mysudoku.domain.CELL_COUNT
import com.example.mysudoku.domain.Difficulty
import com.example.mysudoku.domain.EMPTY_CELL
import com.example.mysudoku.domain.GameSession
import com.example.mysudoku.domain.LevelStats
import com.example.mysudoku.domain.Move
import com.example.mysudoku.domain.PlayerProgress
import com.example.mysudoku.domain.Puzzle
import com.example.mysudoku.domain.SudokuGrid
import com.example.mysudoku.domain.UNDO_LIMIT
import com.example.mysudoku.domain.Victory
import java.io.InputStream
import java.io.OutputStream
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private const val FORMAT_VERSION = 1

internal object PlayerDataSerializer : Serializer<PlayerData> {
    private val json = Json { encodeDefaults = true }
    override val defaultValue = PlayerData()

    override suspend fun readFrom(input: InputStream): PlayerData = try {
        json.decodeFromString<SavedPlayer>(input.readBytes().decodeToString()).toPlayerData()
    } catch (error: IllegalArgumentException) {
        throw CorruptionException("Invalid MySudoku save", error)
    }

    override suspend fun writeTo(t: PlayerData, output: OutputStream) {
        output.write(json.encodeToString(SavedPlayer(t)).encodeToByteArray())
    }
}

@Serializable
private data class SavedPlayer(
    val formatVersion: Int = FORMAT_VERSION,
    val game: SavedGame? = null,
    val levels: Map<String, SavedLevel> = emptyMap(),
) {
    constructor(data: PlayerData) : this(
        game = data.game?.let(::SavedGame),
        levels = data.progress.levels.mapKeys { it.key.name }.mapValues { SavedLevel(it.value) },
    )

    fun toPlayerData(): PlayerData {
        require(formatVersion == FORMAT_VERSION)
        return PlayerData(
            game = game?.toSession(),
            progress = PlayerProgress(levels.mapKeys { Difficulty.valueOf(it.key) }.mapValues { it.value.toStats() }),
        )
    }
}

@Serializable
private data class SavedGame(
    val id: String,
    val difficulty: String,
    val givens: String,
    val solution: String,
    val board: String,
    val moves: List<SavedMove>,
    val elapsedMillis: Long,
    val victory: SavedVictory?,
) {
    constructor(game: GameSession) : this(
        id = game.id,
        difficulty = game.puzzle.difficulty.name,
        givens = game.puzzle.givens.encoded,
        solution = game.puzzle.solution.encoded,
        board = game.board.encoded,
        moves = game.moves.map { SavedMove(it.cell, it.previousDigit) },
        elapsedMillis = game.elapsedMillis,
        victory = game.victory?.let { SavedVictory(it.newRecord, it.unlocked.map(Achievement::name)) },
    )

    fun toSession(): GameSession {
        val puzzle = Puzzle(Difficulty.valueOf(difficulty), SudokuGrid.parse(givens), SudokuGrid.parse(solution))
        val current = SudokuGrid.parse(board)
        require(id.isNotBlank() && elapsedMillis >= 0 && moves.size <= UNDO_LIMIT)
        require((0 until CELL_COUNT).all { puzzle.givens[it] == EMPTY_CELL || puzzle.givens[it] == current[it] })
        require((victory != null) == (current == puzzle.solution))
        return GameSession(
            id = id,
            puzzle = puzzle,
            board = current,
            moves = moves.map { Move(it.cell, it.previousDigit) },
            elapsedMillis = elapsedMillis,
            victory = victory?.let { Victory(it.newRecord, it.unlocked.map(Achievement::valueOf)) },
        )
    }
}

@Serializable
private data class SavedMove(val cell: Int, val previousDigit: Int)

@Serializable
private data class SavedVictory(val newRecord: Boolean, val unlocked: List<String>)

@Serializable
private data class SavedLevel(val completed: Int, val totalMillis: Long, val bestMillis: Long?) {
    constructor(stats: LevelStats) : this(stats.completed, stats.totalMillis, stats.bestMillis)

    fun toStats(): LevelStats {
        require(completed >= 0 && totalMillis >= 0)
        if (completed == 0) {
            require(bestMillis == null && totalMillis == 0L)
        } else {
            require(bestMillis != null && bestMillis in 0L..totalMillis)
        }
        return LevelStats(completed, totalMillis, bestMillis)
    }
}
