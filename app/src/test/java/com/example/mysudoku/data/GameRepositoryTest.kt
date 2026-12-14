package com.example.mysudoku.data

import androidx.datastore.core.DataStoreFactory
import com.example.mysudoku.domain.Achievement
import com.example.mysudoku.domain.AppAppearance
import com.example.mysudoku.domain.BoardTheme
import com.example.mysudoku.domain.Difficulty
import com.example.mysudoku.domain.GameAids
import com.example.mysudoku.domain.GameMusic
import com.example.mysudoku.domain.GameSession
import com.example.mysudoku.domain.PlacementAudio
import com.example.mysudoku.domain.PlayerProgress
import com.example.mysudoku.domain.Puzzle
import com.example.mysudoku.domain.SudokuGrid
import com.example.mysudoku.domain.digitsIn
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class GameRepositoryTest {
    @get:Rule val folder = TemporaryFolder()

    @Test
    fun savesNotesAndRestoresThemFromUndoAfterReload() = runBlocking {
        val file = File(folder.root, "notes.json")
        val game = gameWithOneEmptyCell().let {
            val givens = it.board.withDigit(1, 0)
            it.copy(puzzle = it.puzzle.copy(givens = givens), board = givens)
        }
        withRepository(file) { repository ->
            repository.replaceGame(expectedId = null, game)
            repository.play(game.id, 100) { it.enterNote(0, 3).enterNote(0, 5).enterNote(1, 3).enterDigit(0, 5) }
        }
        withRepository(file) { repository ->
            val filled = checkNotNull(repository.data.first().game)
            assertEquals(0, filled.notesAt(0))
            assertEquals(listOf(3), digitsIn(filled.notesAt(1)))
            repository.play(game.id, 200, GameSession::undo)
            val restored = checkNotNull(repository.data.first().game)
            assertEquals(0, restored.board[0])
            assertEquals(listOf(3, 5), digitsIn(restored.notesAt(0)))
        }
    }

    @Test
    fun recordsExplainedHintsAsAssistanceEvenAfterReload() = runBlocking {
        val file = File(folder.root, "hint.json")
        val game = gameWithOneEmptyCell().copy(aids = GameAids(highlightRelatedCells = false))
        withRepository(file) { repository ->
            repository.replaceGame(expectedId = null, game)
            assertFalse(repository.markHintUsed(game.id, game.board.withDigit(0, 7)))
            assertTrue(repository.markHintUsed(game.id, game.board))
        }
        withRepository(file) { repository ->
            assertEquals(true, repository.data.first().game?.usedHint)
            repository.play(game.id, 1_000) { it.enterDigit(0, 5) }
            val progress = repository.data.first().progress
            assertEquals(1, progress.winsWithAids)
            assertEquals(0, progress.winsWithoutAids)
        }
    }

    @Test
    fun fixedCellsAndUndoSurviveReload() = runBlocking {
        val file = File(folder.root, "game.json")
        val game = gameWithOneEmptyCell()
        withRepository(file) { repository ->
            assertTrue(repository.replaceGame(expectedId = null, game))
            repository.play(game.id, 100) { it.enterDigit(1, 8) }
            repository.play(game.id, 200) { it.enterDigit(0, 8) }
            assertTrue(checkNotNull(repository.data.first().game).isIncorrect(0))
            repository.play(game.id, 300) { it.enterDigit(0, 0) }
            repository.checkpoint(game.id, 1_750)
            repository.checkpoint(game.id, 1_500)
        }
        withRepository(file) { repository ->
            val loaded = checkNotNull(repository.data.first().game)
            assertEquals(1_750L, loaded.elapsedMillis)
            assertEquals(3, loaded.board[1])
            assertEquals(0, loaded.board[0])
            assertEquals(2, loaded.moves.size)
            repository.play(game.id, 2_000, GameSession::undo)
            val restored = checkNotNull(repository.data.first().game)
            assertEquals(8, restored.board[0])
            assertTrue(restored.isIncorrect(0))
        }
    }

    @Test
    fun concurrentCompletionAndReloadCountOneVictory() = runBlocking {
        val file = File(folder.root, "game.json")
        val game = gameWithOneEmptyCell()
        withRepository(file) { repository ->
            repository.replaceGame(expectedId = null, game)
            repository.selectTheme(BoardTheme.CHESS)
            val first = async { repository.play(game.id, 6_000) { it.enterDigit(0, 5) } }
            val second = async { repository.play(game.id, 6_000) { it.enterDigit(0, 5) } }
            first.await()
            second.await()
        }
        withRepository(file) { repository ->
            repository.checkpoint(game.id, 12_000)
            repository.play(game.id, 12_000) { it.enterDigit(0, 5) }
            val saved = repository.data.first()
            val victory = checkNotNull(saved.game?.victory)
            assertEquals(1, saved.progress.completed)
            assertEquals(6_000L, saved.game.elapsedMillis)
            assertEquals(6_000L, saved.progress[Difficulty.EASY].bestMillis)
            assertTrue(victory.newRecord)
            assertEquals(1, saved.progress.winsWithAids)
            assertEquals(0, saved.progress.winsWithoutAids)
            assertEquals(mapOf(BoardTheme.CHESS to 1), saved.progress.winsByTheme)
            assertEquals(
                listOf(Achievement.Milestone.FIRST_GRID) + Achievement.timesFor(Difficulty.EASY) +
                    Achievement.Aid.FIRST_WITH_AIDS + Achievement.ThemeWins(BoardTheme.CHESS, 1),
                victory.unlocked,
            )

            val withoutAids = game.copy(id = "without-aids", aids = GameAids(highlightRelatedCells = false))
            assertTrue(repository.replaceGame(expectedId = game.id, withoutAids))
            repository.selectTheme(BoardTheme.FRUITS)
            repository.play(withoutAids.id, 600_000) { it.enterDigit(0, 5) }
            val secondWin = repository.data.first()
            assertEquals(1, secondWin.progress.winsWithAids)
            assertEquals(1, secondWin.progress.winsWithoutAids)
            assertEquals(mapOf(BoardTheme.CHESS to 1, BoardTheme.FRUITS to 1), secondWin.progress.winsByTheme)
            assertEquals(
                listOf(Achievement.Aid.FIRST_WITHOUT_AIDS, Achievement.ThemeWins(BoardTheme.FRUITS, 1)),
                secondWin.game?.victory?.unlocked,
            )
        }
    }

    @Test
    fun staleReplacementAndEditsLeaveTheCurrentGameIntact() = runBlocking {
        withRepository(File(folder.root, "game.json")) { repository ->
            val game = gameWithOneEmptyCell()
            val next = game.copy(id = "next")
            repository.replaceGame(expectedId = null, game)
            assertTrue(repository.replaceGame(expectedId = game.id, next, theme = BoardTheme.FRUITS))
            assertFalse(repository.replaceGame(expectedId = game.id, game.copy(id = "stale"), theme = BoardTheme.CHESS))
            repository.play(game.id, 500) { it.enterDigit(0, 5) }
            assertEquals(PlayerData(game = next, theme = BoardTheme.FRUITS), repository.data.first())
        }
    }

    @Test
    fun progressComputesRecordsAveragesAndAchievements() {
        var progress = PlayerProgress().record(Difficulty.EASY, 7_000, assisted = true, theme = BoardTheme.NUMBERS)
            .record(Difficulty.EASY, 3_000, assisted = true, theme = BoardTheme.NUMBERS)
        assertEquals(3_000L, progress[Difficulty.EASY].bestMillis)
        assertEquals(5_000L, progress[Difficulty.EASY].averageMillis)
        assertFalse(progress.unlocked(Achievement.Milestone.ALL_LEVELS))
        progress = progress.record(Difficulty.MEDIUM, 8_000, assisted = true, theme = BoardTheme.NUMBERS)
            .record(Difficulty.HARD, 9_000, assisted = true, theme = BoardTheme.NUMBERS)
        assertFalse(progress.unlocked(Achievement.Milestone.ALL_LEVELS))
        progress = progress.record(Difficulty.ADVANCED, 9_000, assisted = true, theme = BoardTheme.NUMBERS)
            .record(Difficulty.EXPERT, 10_000, assisted = true, theme = BoardTheme.NUMBERS)
        assertTrue(progress.unlocked(Achievement.Milestone.ALL_LEVELS))
        repeat(4) { progress = progress.record(Difficulty.EASY, 5_000, assisted = true, theme = BoardTheme.NUMBERS) }
        assertTrue(progress.unlocked(Achievement.Milestone.TEN_GRIDS))
    }

    @Test
    fun savesTheSelectedAidsAndNewDifficulty() = runBlocking {
        val file = File(folder.root, "game.json")
        val game = gameWithOneEmptyCell().let {
            it.copy(
                puzzle = it.puzzle.copy(difficulty = Difficulty.EXPERT),
                aids = GameAids(disableCompletedDigits = true, highlightRelatedCells = false),
            )
        }
        withRepository(file) { repository ->
            assertTrue(repository.replaceGame(expectedId = null, game))
        }
        withRepository(file) { repository ->
            assertEquals(game, repository.data.first().game)
        }
    }

    @Test
    fun savesTheBoardThemeWithTheSameGameAndProgress() = runBlocking {
        val file = File(folder.root, "theme.json")
        val game = gameWithOneEmptyCell()
        val expected = withRepository(file) { repository ->
            repository.replaceGame(expectedId = null, game)
            repository.play(game.id, 100) { it.enterDigit(0, 5) }
            val before = repository.data.first()
            assertEquals(BoardTheme.NUMBERS, before.theme)
            repository.selectTheme(BoardTheme.CHESS)
            before.copy(theme = BoardTheme.CHESS)
        }
        withRepository(file) { repository ->
            assertEquals(expected, repository.data.first())
        }
    }

    @Test
    fun usesShapesForTheOldColorPreferenceAndPersistsTheNewColorTheme() = runBlocking {
        val file = File(folder.root, "theme.json")
        file.writeText("""{"formatVersion": 4, "theme": "COLORS"}""")
        withRepository(file) { repository ->
            assertEquals(BoardTheme.SHAPES, repository.data.first().theme)
            repository.selectTheme(BoardTheme.COLORS)
        }
        withRepository(file) { repository ->
            assertEquals(BoardTheme.COLORS, repository.data.first().theme)
        }
    }

    @Test
    fun savesAppearanceIndependentlyOfTheBoardThemeAndTheGame() = runBlocking {
        val file = File(folder.root, "theme.json")
        file.writeText("""{"formatVersion": 5, "theme": "FRUITS"}""")
        val game = gameWithOneEmptyCell()
        withRepository(file) { repository ->
            assertEquals(AppAppearance.SYSTEM, repository.data.first().appearance)
            assertTrue(repository.replaceGame(expectedId = null, game))
            repository.selectAppearance(AppAppearance.DARK)
        }
        withRepository(file) { repository ->
            assertEquals(PlayerData(game = game, theme = BoardTheme.FRUITS, appearance = AppAppearance.DARK), repository.data.first())
        }
    }

    @Test
    fun keepsTheSuggestionAndItsRotationAcrossReloads() = runBlocking {
        val file = File(folder.root, "theme.json")
        file.writeText("""{"formatVersion": 7}""")
        val first = withRepository(file) { repository ->
            repository.refreshAchievementSuggestion(nowMillis = 1_000)
            checkNotNull(repository.data.first().achievementSuggestion)
        }
        assertEquals(Achievement.ThemeWins(BoardTheme.CHESS, 1), first.achievement)

        withRepository(file) { repository ->
            repository.refreshAchievementSuggestion(nowMillis = 300_999)
            assertEquals(first, repository.data.first().achievementSuggestion)
            repository.refreshAchievementSuggestion(nowMillis = 301_000)
            assertEquals(Achievement.Time(Difficulty.EASY, 15), repository.data.first().achievementSuggestion?.achievement)
        }
        withRepository(file) { repository ->
            repository.refreshAchievementSuggestion(nowMillis = 601_000)
            assertEquals(Achievement.ThemeWins(BoardTheme.SPORTS, 1), repository.data.first().achievementSuggestion?.achievement)
        }
    }

    @Test
    fun reopensTheOriginalSaveFormatAndKeepsItsEarnedAchievement() = runBlocking {
        val file = File(folder.root, "game.json")
        val game = gameWithOneEmptyCell()
        file.writeText(
            """
            {
              "formatVersion": 1,
              "game": {
                "id": "${game.id}", "difficulty": "HARD",
                "givens": "${game.puzzle.givens.encoded}", "solution": "${game.puzzle.solution.encoded}",
                "board": "${game.board.withDigit(0, 8).encoded}",
                "moves": [{"cell": 0, "previousDigit": 0}], "elapsedMillis": 3500, "victory": null
              },
              "levels": {
                "EASY": {"completed": 1, "totalMillis": 2000, "bestMillis": 2000},
                "MEDIUM": {"completed": 1, "totalMillis": 3000, "bestMillis": 3000},
                "HARD": {"completed": 1, "totalMillis": 4000, "bestMillis": 4000}
              }
            }
            """.trimIndent(),
        )
        withRepository(file) { repository ->
            val saved = repository.data.first()
            val resumed = checkNotNull(saved.game)
            assertEquals(Difficulty.HARD, resumed.puzzle.difficulty)
            assertEquals(BoardTheme.NUMBERS, saved.theme)
            assertEquals(GameAids(), resumed.aids)
            assertTrue(resumed.aids.highlightRelatedCells)
            assertEquals(8, resumed.board[0])
            assertEquals(0, resumed.undo().board[0])
            repository.checkpoint(resumed.id, 4_000)
        }
        withRepository(file) { repository ->
            val saved = repository.data.first()
            assertEquals(4_000L, saved.game?.elapsedMillis)
            assertEquals(3, saved.progress.completed)
            assertEquals(4_000L, saved.progress[Difficulty.HARD].bestMillis)
            assertTrue(saved.progress.unlocked(Achievement.Milestone.ALL_LEVELS))
            assertTrue(saved.progress.unlocked(Achievement.Time(Difficulty.EASY, 5)))
            assertEquals(0, saved.progress.winsWithAids)
            assertEquals(0, saved.progress.winsWithoutAids)
            assertTrue(saved.progress.winsByTheme.isEmpty())
        }
    }

    @Test
    fun incorrectDigitIsFlaggedEvenWhenItDoesNotDuplicateAGiven() {
        val solution = SudokuGrid.parse("534128796619475382782639154953267418271984635846351927165843279328796541497512863")
        val givens = SudokuGrid.parse("500128090610075000002000000950007008071004600000301900105043070300090501097500803")
        val game = GameSession("test", Puzzle(Difficulty.MEDIUM, givens, solution)).enterDigit(1, 4)
        assertTrue(game.isIncorrect(1))
        assertEquals(4, game.board[1])
    }

    @Test
    fun playsTheEngineWhenACorrectDigitCompletesARowColumnOrBox() = runBlocking {
        val solution = gameWithOneEmptyCell().puzzle.solution
        val otherEmptyCells = mapOf(
            "row" to listOf(9, 10, 40, 50),
            "column" to listOf(1, 2, 40, 50),
            "box" to listOf(3, 27, 40, 50),
        )
        for ((group, emptyCells) in otherEmptyCells) {
            val givens = emptyCells.fold(solution.withDigit(0, 0)) { board, cell -> board.withDigit(cell, 0) }
            val game = GameSession(group, Puzzle(Difficulty.EASY, givens, solution))
            withRepository(File(folder.root, "$group.json")) { repository ->
                repository.replaceGame(expectedId = null, game, theme = BoardTheme.HARLEY)
                assertNull(repository.enterDigit(game.id, 100, cell = 0, digit = 1))
                assertEquals(PlacementAudio(completedGroup = true, music = null), repository.enterDigit(game.id, 200, 0, 5))
                assertNull(repository.enterDigit(game.id, 300, cell = 0, digit = 5))
                assertNull(repository.enterDigit(game.id, 400, cell = 0, digit = 0))
                repository.selectTheme(BoardTheme.NUMBERS)
                assertNull(repository.enterDigit(game.id, 500, cell = 0, digit = 5))
            }
        }
    }

    @Test
    fun announcesTheFinalStretchOnceAndPlaysVictoryAfterReload() = runBlocking {
        val save = File(folder.root, "harley.json")
        val solution = gameWithOneEmptyCell().puzzle.solution
        val givens = listOf(0, 1, 2, 9).fold(solution) { board, cell -> board.withDigit(cell, 0) }
        val game = GameSession("harley", Puzzle(Difficulty.EASY, givens, solution))
        withRepository(save) { repository ->
            repository.replaceGame(expectedId = null, game, theme = BoardTheme.HARLEY)
            assertNull(repository.enterDigit(game.id, 100, cell = 0, digit = 1))
            assertEquals(PlacementAudio(completedGroup = false, music = GameMusic.FINAL_STRETCH), repository.enterDigit(game.id, 200, 0, 5))
        }
        withRepository(save) { repository ->
            repository.play(game.id, 300, GameSession::undo)
            assertNull(repository.enterDigit(game.id, 400, cell = 0, digit = 5))
            repository.enterDigit(game.id, 500, cell = 1, digit = 3)
            repository.enterDigit(game.id, 600, cell = 2, digit = 4)
            val finish = repository.enterDigit(game.id, 700, cell = 9, digit = 6)
            assertEquals(PlacementAudio(completedGroup = true, music = GameMusic.VICTORY), finish)
            assertNull(repository.enterDigit(game.id, 800, cell = 9, digit = 6))
            val saved = repository.data.first()
            assertEquals(1, saved.progress.wins(BoardTheme.HARLEY))
            assertTrue(Achievement.ThemeWins(BoardTheme.HARLEY, 1) in saved.game?.victory?.unlocked.orEmpty())
        }
    }

    private fun gameWithOneEmptyCell(): GameSession {
        val solution = SudokuGrid.parse("534128796619475382782639154953267418271984635846351927165843279328796541497512863")
        return GameSession("test", Puzzle(Difficulty.EASY, solution.withDigit(0, 0), solution))
    }

    private suspend fun <T> withRepository(file: File, block: suspend (GameRepository) -> T): T {
        val job = SupervisorJob()
        val store = DataStoreFactory.create(
            serializer = PlayerDataSerializer,
            scope = CoroutineScope(Dispatchers.IO + job),
            produceFile = { file },
        )
        return try {
            block(GameRepository(store))
        } finally {
            job.cancelAndJoin()
        }
    }
}
