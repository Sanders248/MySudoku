package com.example.mysudoku.data

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.Serializer
import com.example.mysudoku.domain.Achievement
import com.example.mysudoku.domain.AchievementSuggestion
import com.example.mysudoku.domain.AppAppearance
import com.example.mysudoku.domain.ALL_DIGITS
import com.example.mysudoku.domain.BoardTheme
import com.example.mysudoku.domain.CELL_COUNT
import com.example.mysudoku.domain.Difficulty
import com.example.mysudoku.domain.EMPTY_CELL
import com.example.mysudoku.domain.GameAids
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

private const val FORMAT_VERSION = 10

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
    val formatVersion: Int = 1,
    val game: SavedGame? = null,
    val levels: Map<String, SavedLevel> = emptyMap(),
    val earnedAchievements: Set<String> = emptySet(),
    val winsWithAids: Int = 0,
    val winsWithoutAids: Int = 0,
    val theme: String = BoardTheme.NUMBERS.name,
    val appearance: String = AppAppearance.SYSTEM.name,
    val winsByTheme: Map<String, Int> = emptyMap(),
    val achievementSuggestion: SavedAchievementSuggestion? = null,
) {
    constructor(data: PlayerData) : this(
        formatVersion = FORMAT_VERSION,
        game = data.game?.let(::SavedGame),
        levels = data.progress.levels.mapKeys { it.key.name }.mapValues { SavedLevel(it.value) },
        earnedAchievements = data.progress.earned.mapTo(mutableSetOf(), Achievement::id),
        winsWithAids = data.progress.winsWithAids,
        winsWithoutAids = data.progress.winsWithoutAids,
        theme = data.theme.name,
        appearance = data.appearance.name,
        winsByTheme = data.progress.winsByTheme.mapKeys { it.key.name },
        achievementSuggestion = data.achievementSuggestion?.let(::SavedAchievementSuggestion),
    )

    fun toPlayerData(): PlayerData {
        require(formatVersion in 1..FORMAT_VERSION)
        val progress = PlayerProgress(
            levels = levels.mapKeys { Difficulty.valueOf(it.key) }.mapValues { it.value.toStats() },
            earned = earnedAchievements.mapTo(mutableSetOf(), Achievement::fromId),
            winsWithAids = winsWithAids,
            winsWithoutAids = winsWithoutAids,
            winsByTheme = winsByTheme.mapKeys { BoardTheme.valueOf(it.key) },
        )
        require(winsWithAids >= 0 && winsWithoutAids >= 0 && winsWithAids.toLong() + winsWithoutAids <= progress.completed)
        require(winsByTheme.values.all { it >= 0 } && winsByTheme.values.sumOf { it.toLong() } <= progress.completed)
        val originalLevels = listOf(Difficulty.EASY, Difficulty.MEDIUM, Difficulty.HARD)
        val earned = if (formatVersion == 1 && originalLevels.all { progress[it].completed > 0 }) {
            progress.earned + Achievement.Milestone.ALL_LEVELS
        } else {
            progress.earned
        }
        // Version 4 used COLORS for the colored tiles with a shape inside.
        val savedTheme = if (formatVersion == 4 && theme == "COLORS") BoardTheme.SHAPES.name else theme
        return PlayerData(
            game = game?.toSession(),
            progress = progress.copy(earned = earned),
            theme = BoardTheme.entries.firstOrNull { it.name == savedTheme } ?: BoardTheme.NUMBERS,
            appearance = AppAppearance.entries.firstOrNull { it.name == appearance } ?: AppAppearance.SYSTEM,
            achievementSuggestion = achievementSuggestion?.toSuggestion(),
        )
    }
}

@Serializable
private data class SavedAchievementSuggestion(
    val achievementId: String,
    val shownAtMillis: Long,
    val lastTheme: String? = null,
) {
    constructor(suggestion: AchievementSuggestion) : this(
        achievementId = suggestion.achievement.id,
        shownAtMillis = suggestion.shownAtMillis,
        lastTheme = suggestion.lastTheme?.name,
    )

    fun toSuggestion(): AchievementSuggestion? {
        val achievement = Achievement.entries.firstOrNull { it.id == achievementId } ?: return null
        return AchievementSuggestion(achievement, shownAtMillis, BoardTheme.entries.firstOrNull { it.name == lastTheme })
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
    val highlightMatchingDigits: Boolean = false,
    val disableCompletedDigits: Boolean = false,
    val highlightRelatedCells: Boolean = true,
    val notes: Map<Int, Int> = emptyMap(),
    val usedHint: Boolean = false,
    val finalStretchAnnounced: Boolean = false,
) {
    constructor(game: GameSession) : this(
        id = game.id,
        difficulty = game.puzzle.difficulty.name,
        givens = game.puzzle.givens.encoded,
        solution = game.puzzle.solution.encoded,
        board = game.board.encoded,
        moves = game.moves.map { SavedMove(it.cell, it.previousDigit, it.previousNotes) },
        elapsedMillis = game.elapsedMillis,
        victory = game.victory?.let { SavedVictory(it.newRecord, it.unlocked.map(Achievement::id)) },
        highlightMatchingDigits = game.aids.highlightMatchingDigits,
        disableCompletedDigits = game.aids.disableCompletedDigits,
        highlightRelatedCells = game.aids.highlightRelatedCells,
        notes = game.notes,
        usedHint = game.usedHint,
        finalStretchAnnounced = game.finalStretchAnnounced,
    )

    fun toSession(): GameSession {
        val puzzle = Puzzle(Difficulty.valueOf(difficulty), SudokuGrid.parse(givens), SudokuGrid.parse(solution))
        val current = SudokuGrid.parse(board)
        require(id.isNotBlank() && elapsedMillis >= 0 && moves.size <= UNDO_LIMIT)
        require((0 until CELL_COUNT).all { puzzle.givens[it] == EMPTY_CELL || puzzle.givens[it] == current[it] })
        require(notes.all { (cell, mask) -> cell in 0 until CELL_COUNT && current[cell] == EMPTY_CELL && mask in 1..ALL_DIGITS })
        require((victory != null) == (current == puzzle.solution))
        return GameSession(
            id = id,
            puzzle = puzzle,
            board = current,
            moves = moves.map { Move(it.cell, it.previousDigit, it.previousNotes) },
            elapsedMillis = elapsedMillis,
            victory = victory?.let { Victory(it.newRecord, it.unlocked.map(Achievement::fromId)) },
            aids = GameAids(
                highlightMatchingDigits = highlightMatchingDigits,
                disableCompletedDigits = disableCompletedDigits,
                highlightRelatedCells = highlightRelatedCells,
            ),
            notes = notes,
            usedHint = usedHint,
            finalStretchAnnounced = finalStretchAnnounced,
        )
    }
}

@Serializable
private data class SavedMove(val cell: Int, val previousDigit: Int, val previousNotes: Int = 0)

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
