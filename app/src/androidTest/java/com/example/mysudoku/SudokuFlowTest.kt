package com.example.mysudoku

import android.content.res.AssetFileDescriptor
import android.media.AudioManager
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import androidx.activity.BackEventCompat
import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.core.view.allViews
import androidx.datastore.core.DataStoreFactory
import androidx.lifecycle.viewModelScope
import androidx.test.espresso.Espresso.pressBack
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.mysudoku.data.GameRepository
import com.example.mysudoku.data.PlayerDataSerializer
import com.example.mysudoku.domain.Achievement
import com.example.mysudoku.domain.BoardTheme
import com.example.mysudoku.domain.Difficulty
import com.example.mysudoku.domain.GameSession
import com.example.mysudoku.domain.Puzzle
import com.example.mysudoku.domain.PuzzleGenerator
import com.example.mysudoku.domain.SudokuGrid
import com.example.mysudoku.ui.NewGameState
import com.example.mysudoku.ui.SudokuApp
import com.example.mysudoku.ui.SudokuViewModel
import com.example.mysudoku.ui.game.HarleyAudioPlayer
import com.example.mysudoku.ui.theme.DarkColors
import com.example.mysudoku.ui.theme.LightColors
import com.example.mysudoku.ui.themes.boardSwatchColor
import java.io.File
import java.io.FileNotFoundException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SudokuFlowTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val persistenceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val solution = SudokuGrid.parse("534128796619475382782639154953267418271984635846351927165843279328796541497512863")
    private val audioFiles by lazy { File(compose.activity.cacheDir, "audio-${UUID.randomUUID()}") }
    private lateinit var model: SudokuViewModel

    @Test
    fun signalsErrorsThenFinishesAndOpensAnotherGrid() {
        launchGame()
        tap(R.string.new_grid)
        tap(R.string.difficulty_easy)
        tap(R.string.play)
        waitForBoard()
        assertScreenKeptOn(true)

        compose.onNodeWithTag("cell_2").performClick()
        compose.onNodeWithTag("digit_3").assertIsNotEnabled()
        compose.onNodeWithTag("cell_0").performClick()
        compose.onNodeWithTag("digit_3").assertIsEnabled().performClick()
        assertCellState(0, R.string.cell_incorrect)
        tap(R.string.erase)
        assertCellState(0, R.string.cell_empty)
        tap(R.string.undo)
        assertCellState(0, R.string.cell_incorrect)

        compose.onNodeWithTag("digit_5").performClick()
        compose.onNodeWithTag("cell_1").performClick()
        compose.onNodeWithTag("digit_3").performClick()
        compose.onNodeWithText(string(R.string.victory_title)).assertIsDisplayed()
        assertScreenKeptOn(false)
        compose.onNodeWithText(string(R.string.new_record)).assertIsDisplayed()
        val result = model.uiState.value
        assertEquals(checkNotNull(result.player?.game).id, result.celebrationGameId)
        compose.onNodeWithText(string(R.string.first_grid)).assertIsDisplayed()
        val fastWin = compose.activity.getString(R.string.timed_achievement_title, string(R.string.difficulty_easy), 5)
        compose.onNodeWithText(fastWin).assertIsDisplayed()
        val assistedWin = compose.activity.resources.getQuantityString(R.plurals.wins_with_aids, 1, 1)
        compose.onNodeWithText(assistedWin).assertIsDisplayed()

        tap(R.string.new_grid)
        tap(R.string.difficulty_medium)
        tap(R.string.play)
        waitForBoard()
        assertCellState(0, R.string.cell_empty)
        compose.onNodeWithText(string(R.string.difficulty_medium)).assertIsDisplayed()

        compose.onNodeWithContentDescription(string(R.string.back)).performClick()
        compose.onNodeWithText(achievementCount(6)).assertIsDisplayed()
        tap(R.string.progress)
        compose.onNodeWithTag("total_wins").assertTextEquals("1")
        tap(R.string.achievements)
        compose.onNodeWithText(achievementCount(6)).assertIsDisplayed()
        compose.onNodeWithText(string(R.string.timed_achievements)).assertIsDisplayed()
    }

    @Test
    fun restoresTheRecordAndAchievementsWithoutStartingACelebration() {
        launchGame(restoreVictory = true)
        val title = string(R.string.victory_title)
        compose.waitUntil(5_000) { compose.onAllNodes(hasText(title)).fetchSemanticsNodes().isNotEmpty() }

        compose.onNodeWithText(string(R.string.new_record)).assertIsDisplayed()
        compose.onNodeWithText("01:12").assertIsDisplayed()
        compose.onNodeWithText(string(R.string.first_grid)).assertIsDisplayed()
        assertEquals(null, model.uiState.value.celebrationGameId)

        tap(R.string.new_grid)
        val cancel = hasText(string(R.string.cancel)) and isEnabled()
        compose.waitUntil(5_000) { compose.onAllNodes(cancel).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(cancel).performClick()
        compose.onNodeWithText(string(R.string.new_record)).assertIsDisplayed()
        assertEquals(null, model.uiState.value.celebrationGameId)

        pressBack()
        compose.waitUntil(5_000) { model.uiState.value.player?.game == null }
        compose.onNodeWithText(string(R.string.app_name)).assertIsDisplayed()
    }

    @Test
    fun usesSystemAndOnScreenBackToReturnToTheSameHome() {
        launchGame()
        tap(R.string.themes)
        val appearance = compose.onNodeWithText(string(R.string.appearance))
        val bounds = appearance.fetchSemanticsNode().boundsInRoot
        compose.runOnUiThread {
            val dispatcher = compose.activity.onBackPressedDispatcher
            dispatcher.dispatchOnBackStarted(BackEventCompat(0f, 550f, 0f, BackEventCompat.EDGE_LEFT))
            dispatcher.dispatchOnBackProgressed(BackEventCompat(280f, 550f, 0.6f, BackEventCompat.EDGE_LEFT))
        }
        val appName = string(R.string.app_name)
        compose.waitUntil(5_000) { compose.onAllNodes(hasText(appName)).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(bounds, appearance.fetchSemanticsNode().boundsInRoot)
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.dispatchOnBackCancelled() }
        appearance.assertIsDisplayed()

        pressBack()
        compose.onNodeWithText(appName).assertIsDisplayed()

        tap(R.string.themes)
        compose.onNodeWithContentDescription(string(R.string.back)).performClick()
        compose.onNodeWithText(appName).assertIsDisplayed()

        tap(R.string.new_grid)
        compose.onNodeWithText(string(R.string.choose_difficulty)).assertIsDisplayed()
        pressBack()
        compose.waitUntil(5_000) { model.uiState.value.newGame == NewGameState.Closed }
        compose.onNodeWithText(appName).assertIsDisplayed()

        tap(R.string.new_grid)
        tap(R.string.cancel)
        compose.waitUntil(5_000) { model.uiState.value.newGame == NewGameState.Closed }
        compose.onNodeWithText(appName).assertIsDisplayed()
    }

    @Test
    fun cancellingReplacementKeepsTheCurrentGrid() {
        launchGame()
        tap(R.string.new_grid)
        tap(R.string.difficulty_easy)
        tap(R.string.play)
        waitForBoard()
        compose.onNodeWithTag("digit_5").performClick()
        compose.onNodeWithContentDescription(string(R.string.back)).performClick()
        assertScreenKeptOn(false)

        tap(R.string.new_grid)
        tap(R.string.difficulty_hard)
        tap(R.string.play)
        compose.onNodeWithText(string(R.string.replace_game_title)).assertIsDisplayed()
        tap(R.string.back_to_difficulties)
        tap(R.string.cancel)

        tap(R.string.resume_game)
        waitForBoard()
        assertScreenKeptOn(true)
        assertEnteredValue(0, cellValue(1, 1, 5))
        compose.onNodeWithText(string(R.string.difficulty_easy)).assertIsDisplayed()
    }

    @Test
    fun editsNotesAndRevealsAnExplanationWithoutFillingTheCell() {
        launchGame()
        tap(R.string.new_grid)
        tap(R.string.play)
        waitForBoard()
        val notes = compose.activity.getString(R.string.cell_notes, 1, 1, "3, 5")
        val cell = compose.onNodeWithTag("cell_0")

        tap(R.string.notes_mode)
        compose.onNodeWithText(string(R.string.notes_mode)).assertIsSelected()
        compose.onNodeWithTag("digit_3").performClick().assertIsSelected()
        compose.onNodeWithTag("digit_5").performClick().assertIsSelected()
        cell.assertContentDescriptionEquals(notes)

        tap(R.string.erase)
        cell.assertContentDescriptionEquals(compose.activity.getString(R.string.cell_position, 1, 1))
        tap(R.string.undo)
        cell.assertContentDescriptionEquals(notes)

        tap(R.string.notes_mode)
        compose.onNodeWithTag("digit_5").performClick()
        assertEnteredValue(0, cellValue(1, 1, 5))
        tap(R.string.undo)
        cell.assertContentDescriptionEquals(notes)

        tap(R.string.game_hint)
        val targetState = "${string(R.string.cell_empty)}. ${string(R.string.hint_target_cell)}"
        assertCellState(0, targetState)
        compose.onNodeWithText(string(R.string.hint_observe)).assertIsDisplayed()
        tap(R.string.hint_explain)
        val coordinates = compose.activity.getString(R.string.hint_coordinates, 1, 1)
        val explanation = compose.activity.getString(R.string.hint_single_candidate_message, coordinates, "5")
        compose.onNodeWithText(explanation).assertIsDisplayed()
        cell.assertContentDescriptionEquals(notes)
    }

    @Test
    fun selectsTheNewLevelsWithIndependentAids() {
        launchGame()
        tap(R.string.new_grid)
        tap(R.string.difficulty_advanced)
        tap(R.string.play)
        waitForBoard()
        compose.onNodeWithText(string(R.string.difficulty_advanced)).assertIsDisplayed()
        compose.onNodeWithTag("digit_8").assertIsNotEnabled()

        val highlightedFill = cellFill(1)
        compose.onNodeWithTag("cell_40").performClick()
        val regularFill = cellFill(1)
        assertNotEquals(regularFill, highlightedFill)

        val givenFives = solution.encoded.indices.filter { it > 1 && solution[it] == 5 }
        compose.onNodeWithTag("cell_${givenFives.first()}").performClick()
        val matching = "${string(R.string.cell_given)}. ${string(R.string.matching_cell_state)}"
        for (cell in givenFives.drop(1)) assertCellState(cell, matching)

        compose.onNodeWithTag("cell_0").performClick()
        assertCellState(givenFives.last(), R.string.cell_given)
        compose.onNodeWithTag("digit_5").performClick()
        assertEnteredValue(0, cellValue(1, 1, 5))
        compose.onNodeWithTag("digit_5").assertIsNotEnabled()
        tap(R.string.undo)
        assertCellState(0, R.string.cell_empty)
        compose.onNodeWithTag("digit_5").assertIsEnabled()

        compose.onNodeWithContentDescription(string(R.string.back)).performClick()
        tap(R.string.new_grid)
        tap(R.string.difficulty_expert)
        tap(R.string.highlight_related_cells)
        compose.onNodeWithText(string(R.string.highlight_related_cells)).assertIsOff()
        tap(R.string.highlight_matching_digits)
        compose.onNodeWithText(string(R.string.highlight_matching_digits)).assertIsOff()
        tap(R.string.disable_completed_digits)
        compose.onNodeWithText(string(R.string.disable_completed_digits)).assertIsOff()
        tap(R.string.play)
        tap(R.string.replace_game)
        waitForBoard()
        compose.onNodeWithText(string(R.string.difficulty_expert)).assertIsDisplayed()
        compose.onNodeWithTag("digit_8").assertIsEnabled()
        assertEquals(regularFill, cellFill(1))
        compose.onNodeWithTag("cell_${givenFives.first()}").performClick()
        assertCellState(givenFives.last(), R.string.cell_given)
    }

    @Test
    fun playsWithChessPiecesAndCreditsTheThemeUsedAtVictory() {
        launchGame()
        tap(R.string.try_suggested_theme)
        val chessTheme = compose.activity.getString(R.string.new_game_suggested_theme, string(R.string.board_theme_chess))
        compose.onNodeWithText(chessTheme).assertIsDisplayed()
        tap(R.string.play)
        waitForBoard()
        val chessNames = listOf(
            R.string.symbol_pawn, R.string.symbol_knight, R.string.symbol_bishop,
            R.string.symbol_archer, R.string.symbol_rook, R.string.symbol_catapult,
            R.string.symbol_campfire, R.string.symbol_king, R.string.symbol_queen,
        )
        chessNames.forEachIndexed { index, name ->
            compose.onNodeWithTag("digit_${index + 1}").assertContentDescriptionEquals(string(name))
        }
        compose.onNodeWithTag("digit_5").performClick()
        assertEnteredValue(0, cellSymbol(1, 1, R.string.symbol_rook))

        resumeWithThemeOption(R.string.board_theme_shapes)
        compose.onNodeWithTag("cell_0").assertContentDescriptionEquals(cellSymbol(1, 1, R.string.symbol_diamond))

        resumeWithThemeOption(R.string.board_theme_colors)
        compose.onNodeWithTag("cell_0").assertContentDescriptionEquals(cellSymbol(1, 1, R.string.symbol_purple))
        compose.onNodeWithTag("digit_5").assertIsNotEnabled()
        assertSolidSwatch("cell_0", 5)
        assertSolidSwatch("digit_3", 3)

        compose.onNodeWithTag("cell_1").performClick()
        compose.onNodeWithTag("digit_3").performClick()
        val firstWin = compose.activity.resources.getQuantityString(R.plurals.win_goal, 1, 1)
        val victoryGoal = compose.activity.getString(R.string.themed_achievement_title, string(R.string.board_theme_colors), firstWin)
        compose.onNodeWithText(victoryGoal).assertIsDisplayed()

        tap(R.string.home)
        tap(R.string.progress)
        tap(R.string.achievements)
        val firstGrid = compose.activity.resources.getQuantityString(R.plurals.grid_goal, 1, 1)
        val colorBadge = hasText(firstGrid) and hasAnyAncestor(hasTestTag("theme_wins_${BoardTheme.COLORS.name}"))
        val unlocked = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, string(R.string.achievement_unlocked))
        compose.onNode(colorBadge).performScrollTo().assertIsDisplayed().assert(unlocked)
    }

    @Test
    fun playsPackagedHarleyTracksAtTheStartFinalStretchAndVictory() {
        audioFiles.mkdirs()
        val audio = createTestAudioFile()
        val requestedFiles = mutableListOf<String>()
        val givens = listOf(0, 1, 2, 9).fold(solution) { board, cell -> board.withDigit(cell, 0) }
        launchGame(knownGrid = givens, openHarleyAsset = { path ->
            requestedFiles.add(path)
            if (path == "harley_audio/harley_rev.wav") throw FileNotFoundException(path)
            val descriptor = ParcelFileDescriptor.open(audio, ParcelFileDescriptor.MODE_READ_ONLY)
            AssetFileDescriptor(descriptor, 0, audio.length())
        })
        tap(R.string.themes)
        compose.onNodeWithText(string(R.string.board_theme_harley)).performScrollTo().performClick().assertIsSelected()
        compose.onNodeWithContentDescription(string(R.string.back)).performClick()

        tap(R.string.new_grid)
        tap(R.string.play)
        waitForBoard()
        compose.onNodeWithTag("digit_4").assertContentDescriptionEquals(string(R.string.symbol_harley_mountain_road))
        compose.onNodeWithTag("digit_8").assertContentDescriptionEquals(string(R.string.symbol_harley_gloves))
        stopHarleySound()

        compose.onNodeWithTag("digit_5").performClick()
        assertEnteredValue(0, cellSymbol(1, 1, R.string.symbol_harley_handlebar))
        stopHarleySound()

        val entries = listOf(
            Triple(1, 3, R.string.symbol_harley_exhaust),
            Triple(2, 4, R.string.symbol_harley_mountain_road),
            Triple(9, 6, R.string.symbol_harley_traffic_light),
        )
        for ((cell, digit, symbol) in entries) {
            compose.onNodeWithTag("cell_$cell").performClick()
            compose.onNodeWithTag("digit_$digit").performClick()
            assertEnteredValue(cell, cellSymbol(cell / 9 + 1, cell % 9 + 1, symbol))
        }
        compose.onNodeWithText(string(R.string.victory_title)).assertIsDisplayed()
        stopHarleySound()
        compose.runOnIdle {
            assertTrue("harley_audio/harley_rev.wav" in requestedFiles)
            assertEquals(
                listOf("harley_audio/cocaine.mp3", "harley_audio/allumer_le_feu.mp3", "harley_audio/we_are_the_champions.mp3"),
                requestedFiles.filter { it.endsWith(".mp3") },
            )
        }
    }

    @Test
    fun playsTheEngineTwiceWhenAGroupIsCompleted() {
        audioFiles.mkdirs()
        val clipDuration = 1_600L
        val audio = createTestAudioFile(clipDuration)
        val requestedAt = AtomicLong()
        launchGame(openHarleyAsset = { path ->
            if (path != "harley_audio/harley_rev.wav") throw FileNotFoundException(path)
            requestedAt.set(SystemClock.elapsedRealtime())
            val descriptor = ParcelFileDescriptor.open(audio, ParcelFileDescriptor.MODE_READ_ONLY)
            AssetFileDescriptor(descriptor, 0, audio.length())
        })
        tap(R.string.themes)
        compose.onNodeWithText(string(R.string.board_theme_harley)).performScrollTo().performClick()
        compose.onNodeWithContentDescription(string(R.string.back)).performClick()
        tap(R.string.new_grid)
        tap(R.string.play)
        waitForBoard()

        compose.onNodeWithTag("digit_5").performClick()
        val stopSound = hasContentDescription(string(R.string.harley_audio_stop))
        compose.waitUntil(5_000) { compose.onAllNodes(stopSound).fetchSemanticsNodes().isNotEmpty() }
        compose.waitUntil(7_000) { compose.onAllNodes(stopSound).fetchSemanticsNodes().isEmpty() }
        val elapsed = SystemClock.elapsedRealtime() - requestedAt.get()
        assertTrue("Engine sound took ${elapsed} ms", elapsed in (2 * clipDuration - 400)..(2 * clipDuration + 1_000))
    }

    @Test
    fun switchesAppearanceAndResumesTheSameGrid() {
        launchGame()
        tap(R.string.themes)
        compose.onNodeWithText(string(R.string.appearance_system)).assertIsSelected()
        tap(R.string.appearance_light)
        compose.onNodeWithText(string(R.string.appearance_light)).assertIsSelected()
        compose.onNodeWithContentDescription(string(R.string.back)).performClick()

        tap(R.string.new_grid)
        tap(R.string.play)
        waitForBoard()
        assertEquals(LightColors.surface.toArgb(), cellFill(80).toArgb())
        compose.onNodeWithTag("digit_5").performClick()
        assertEnteredValue(0, cellValue(1, 1, 5))

        resumeWithThemeOption(R.string.appearance_dark)
        assertEquals(DarkColors.surface.toArgb(), cellFill(80).toArgb())
        assertEnteredValue(0, cellValue(1, 1, 5))
    }

    @Test
    fun rotatesTheHomeSuggestionOnReturnAndOpensTheSuggestedLevel() {
        val clock = AtomicLong(0)
        launchGame(nowEpochMillis = clock::get)
        val firstWin = compose.activity.resources.getQuantityString(R.plurals.win_goal, 1, 1)
        val chessGoal = compose.activity.getString(R.string.themed_achievement_title, string(R.string.board_theme_chess), firstWin)
        compose.waitUntil(5_000) { compose.onAllNodes(hasText(chessGoal)).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(chessGoal).assertIsDisplayed()

        tap(R.string.new_grid)
        tap(R.string.difficulty_expert)
        tap(R.string.cancel)

        compose.onNodeWithText(achievementCount(0)).performClick()
        compose.onNodeWithText(string(R.string.achievements)).assertIsSelected()
        compose.onNodeWithText(achievementCount(0)).assertIsDisplayed()

        clock.set(299_999)
        compose.onNodeWithContentDescription(string(R.string.back)).performClick()
        compose.onNodeWithText(chessGoal).assertIsDisplayed()

        clock.set(300_000)
        compose.onNodeWithText(chessGoal).assertIsDisplayed()
        tap(R.string.themes)
        compose.onNodeWithContentDescription(string(R.string.back)).performClick()
        val timedGoal = compose.activity.getString(R.string.timed_achievement_title, string(R.string.difficulty_easy), 15)
        compose.waitUntil(5_000) { compose.onAllNodes(hasText(timedGoal)).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(timedGoal).assertIsDisplayed()

        tap(R.string.try_suggested_difficulty)
        compose.onNodeWithText(string(R.string.difficulty_easy)).assertIsSelected()
    }

    @After
    fun closeStore() {
        if (::model.isInitialized) model.viewModelScope.cancel()
        persistenceScope.cancel()
        audioFiles.deleteRecursively()
    }

    private fun launchGame(
        nowEpochMillis: () -> Long = System::currentTimeMillis,
        restoreVictory: Boolean = false,
        knownGrid: SudokuGrid = solution.withDigit(0, 0).withDigit(1, 0),
        openHarleyAsset: ((String) -> AssetFileDescriptor)? = null,
    ) {
        val save = File(compose.activity.cacheDir, "test-${UUID.randomUUID()}.json")
        val repository = GameRepository(DataStoreFactory.create(PlayerDataSerializer, scope = persistenceScope) { save })
        if (restoreVictory) {
            runBlocking {
                val game = GameSession("restored", Puzzle(Difficulty.EASY, knownGrid, solution))
                repository.replaceGame(expectedId = null, game)
                repository.play(game.id, 72_000L) { it.enterDigit(0, 5).enterDigit(1, 3) }
            }
        }
        compose.runOnUiThread {
            model = SudokuViewModel(
                repository,
                generator = PuzzleGenerator { difficulty, _ -> Puzzle(difficulty, knownGrid, solution) },
                nowEpochMillis = nowEpochMillis,
            )
        }
        val context = compose.activity.applicationContext
        val audioPlayer = openHarleyAsset?.let { open -> compose.runOnUiThread { HarleyAudioPlayer(context, open) } }
        compose.setContent { SudokuApp(model, harleyAudioPlayer = audioPlayer) }
    }

    private fun stopHarleySound() {
        val audioManager = compose.activity.getSystemService(AudioManager::class.java)
        compose.waitUntil(5_000) { audioManager.isMusicActive }
        val button = compose.onNodeWithContentDescription(string(R.string.harley_audio_stop))
        button.assertIsDisplayed().performClick()
        compose.waitUntil(5_000) { !audioManager.isMusicActive }
        button.assertDoesNotExist()
    }

    private fun createTestAudioFile(durationMillis: Long = 20_000L): File {
        val sampleRate = 8_000
        val bytesPerSample = Short.SIZE_BYTES
        val dataSize = (durationMillis * sampleRate / 1_000L).toInt() * bytesPerSample
        val wav = ByteBuffer.allocate(44 + dataSize).order(ByteOrder.LITTLE_ENDIAN)
        wav.put("RIFF".toByteArray()).putInt(36 + dataSize).put("WAVEfmt ".toByteArray())
        wav.putInt(16).putShort(1).putShort(1).putInt(sampleRate).putInt(sampleRate * bytesPerSample)
        wav.putShort(bytesPerSample.toShort()).putShort(16).put("data".toByteArray()).putInt(dataSize)
        return File(audioFiles, "test-track.wav").apply { writeBytes(wav.array()) }
    }

    private fun tap(id: Int) {
        val text = string(id)
        compose.waitUntil(5_000) { compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(text).performClick()
    }

    private fun string(id: Int): String = compose.activity.getString(id)

    private fun achievementCount(unlocked: Int): String =
        compose.activity.getString(R.string.achievement_amount, unlocked, Achievement.entries.size)

    private fun cellSymbol(row: Int, column: Int, name: Int): String =
        compose.activity.getString(R.string.cell_symbol, row, column, string(name))

    private fun cellValue(row: Int, column: Int, digit: Int): String =
        compose.activity.getString(R.string.cell_value, row, column, digit)

    private fun resumeWithThemeOption(option: Int) {
        compose.onNodeWithContentDescription(string(R.string.back)).performClick()
        tap(R.string.themes)
        compose.onNodeWithText(string(option)).performScrollTo().performClick().assertIsSelected()
        compose.onNodeWithContentDescription(string(R.string.back)).performClick()
        tap(R.string.resume_game)
        waitForBoard()
    }

    private fun assertSolidSwatch(tag: String, digit: Int) {
        val pixels = compose.onNodeWithTag(tag).captureToImage().toPixelMap()
        val expected = boardSwatchColor(digit).toArgb()
        assertEquals(expected, pixels[pixels.width / 2, pixels.height / 2].toArgb())
        assertEquals(expected, pixels[pixels.width / 5, pixels.height / 5].toArgb())
    }

    private fun waitForBoard() = compose.waitUntil(5_000) {
        compose.onAllNodesWithTag("sudoku_board").fetchSemanticsNodes().size == 1
    }

    private fun assertScreenKeptOn(expected: Boolean) {
        val window = compose.activity.window
        compose.runOnIdle {
            assertEquals(expected, window.decorView.allViews.any { it.keepScreenOn })
        }
    }

    private fun cellFill(cell: Int): Color {
        val pixels = compose.onNodeWithTag("cell_$cell").captureToImage().toPixelMap()
        return pixels[pixels.width / 4, pixels.height / 4]
    }

    private fun assertCellState(cell: Int, id: Int) = assertCellState(cell, string(id))

    private fun assertEnteredValue(cell: Int, description: String) {
        val value = hasContentDescription(description) and SemanticsMatcher.keyNotDefined(SemanticsProperties.StateDescription)
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasTestTag("cell_$cell") and value).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("cell_$cell").assert(value)
    }

    private fun assertCellState(cell: Int, description: String) {
        val tag = "cell_$cell"
        val state = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, description)
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasTestTag(tag) and state).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag(tag).assert(state)
    }
}
