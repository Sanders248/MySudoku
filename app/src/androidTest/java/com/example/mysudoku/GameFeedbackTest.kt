package com.example.mysudoku

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.datastore.core.DataStoreFactory
import androidx.lifecycle.viewModelScope
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.mysudoku.data.GameRepository
import com.example.mysudoku.data.PlayerDataSerializer
import com.example.mysudoku.domain.AppAppearance
import com.example.mysudoku.domain.BoardTheme
import com.example.mysudoku.domain.Difficulty
import com.example.mysudoku.domain.GameAids
import com.example.mysudoku.domain.GameSession
import com.example.mysudoku.domain.Puzzle
import com.example.mysudoku.domain.SudokuGrid
import com.example.mysudoku.domain.digitBit
import com.example.mysudoku.ui.SudokuApp
import com.example.mysudoku.ui.SudokuViewModel
import com.example.mysudoku.ui.game.GameKeypad
import com.example.mysudoku.ui.theme.DarkColors
import com.example.mysudoku.ui.theme.LightColors
import com.example.mysudoku.ui.theme.MySudokuTheme
import com.example.mysudoku.ui.themes.boardSwatchColor
import java.io.File
import java.util.UUID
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
class GameFeedbackTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val persistenceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var model: SudokuViewModel

    @Test
    fun showsACompletionCrossForEveryBoardThemeAndAppearance() {
        val selectedTheme = mutableStateOf(BoardTheme.NUMBERS)
        val darkTheme = mutableStateOf(false)
        val canEnter = mutableStateOf(true)
        val notes = mutableStateOf(0)
        compose.setContent {
            MySudokuTheme(darkTheme = darkTheme.value) {
                GameKeypad(
                    theme = selectedTheme.value,
                    canEnter = canEnter.value,
                    canErase = false,
                    canUndo = false,
                    completedDigits = setOf(8),
                    notesMode = notes.value != 0,
                    notes = notes.value,
                    onDigit = {},
                    onUndo = {},
                )
            }
        }
        val completed = compose.onNodeWithTag("digit_8")
        val available = compose.onNodeWithTag("digit_9")
        val completionState = SemanticsMatcher.expectValue(
            SemanticsProperties.StateDescription,
            compose.activity.getString(R.string.digit_completed),
        )
        val noCompletionState = SemanticsMatcher.keyNotDefined(SemanticsProperties.StateDescription)
        val inset = with(compose.density) { 12.dp.roundToPx() }
        val belowCross = with(compose.density) { 6.dp.roundToPx() }

        for (dark in listOf(false, true)) {
            val colors = if (dark) DarkColors else LightColors
            for (theme in BoardTheme.entries) {
                compose.runOnIdle {
                    selectedTheme.value = theme
                    darkTheme.value = dark
                }
                completed.assertIsNotEnabled().assert(completionState)
                available.assertIsEnabled().assert(noCompletionState)

                val pixels = completed.captureToImage().toPixelMap()
                val x = pixels.width - inset
                assertEquals("$theme, dark=$dark", colors.surface.toArgb(), pixels[x, inset].toArgb())
                assertEquals(colors.onSurfaceVariant.toArgb(), pixels[x, inset + belowCross].toArgb())
            }
        }

        compose.runOnIdle { canEnter.value = false }
        available.assertIsNotEnabled().assert(noCompletionState)
        val unavailable = available.captureToImage().toPixelMap()
        assertNotEquals(DarkColors.onSurfaceVariant.toArgb(), unavailable[unavailable.width - inset, inset + belowCross].toArgb())

        compose.runOnIdle {
            canEnter.value = true
            notes.value = digitBit(8)
        }
        completed.assertIsEnabled().assertIsSelected().assert(noCompletionState)
    }

    @Test
    fun showsErrorsOnColoredTilesAndVibratesForNewIncorrectEntries() {
        val effects = mutableListOf<HapticFeedbackType>()
        val haptics = object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                effects.add(hapticFeedbackType)
            }
        }
        val solution = SudokuGrid.parse("534128796619475382782639154953267418271984635846351927165843279328796541497512863")
        val puzzle = Puzzle(Difficulty.EASY, solution.withDigit(0, 0).withDigit(1, 0), solution)
        val aids = GameAids(highlightMatchingDigits = true, disableCompletedDigits = true)
        val file = File(compose.activity.cacheDir, "feedback-${UUID.randomUUID()}.json")
        val repository = GameRepository(DataStoreFactory.create(PlayerDataSerializer, scope = persistenceScope) { file })
        runBlocking {
            repository.replaceGame(null, GameSession("feedback", puzzle, aids = aids), theme = BoardTheme.COLORS)
            repository.selectAppearance(AppAppearance.DARK)
        }
        compose.runOnUiThread { model = SudokuViewModel(repository) }
        compose.setContent {
            CompositionLocalProvider(LocalHapticFeedback provides haptics) { SudokuApp(model) }
        }
        val resume = compose.activity.getString(R.string.resume_game)
        compose.waitUntil(5_000) { compose.onAllNodes(hasText(resume)).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(resume).performClick()

        val linkedTile = compose.onNodeWithTag("cell_2").captureToImage().toPixelMap()
        val swatch = boardSwatchColor(4).toArgb()
        assertEquals(swatch, linkedTile[linkedTile.width / 2, linkedTile.height / 2].toArgb())
        assertNotEquals(swatch, linkedTile[linkedTile.width / 20, linkedTile.height / 2].toArgb())

        val wrongKey = compose.onNodeWithTag("digit_3")
        tap(R.string.notes_mode)
        wrongKey.performClick()
        tap(R.string.notes_mode)
        compose.runOnIdle { assertTrue(effects.isEmpty()) }

        wrongKey.performClick()
        waitForState("cell_0", R.string.cell_incorrect)
        val cell = compose.onNodeWithTag("cell_0")
        wrongKey.performClick()
        tap(R.string.erase)
        waitForState("cell_0", R.string.cell_empty)
        tap(R.string.undo)
        waitForState("cell_0", R.string.cell_incorrect)
        compose.onNodeWithTag("cell_1").performClick()
        val error = cell.captureToImage().toPixelMap()
        assertEquals(boardSwatchColor(3).toArgb(), error[error.width / 2, error.height / 2].toArgb())
        assertTrue((0 until error.width / 6).any { error[it, error.height / 2].toArgb() == DarkColors.error.toArgb() })

        cell.performClick()
        compose.onNodeWithTag("digit_5").performClick()
        waitForState("digit_5", R.string.digit_completed)
        compose.onNodeWithTag("digit_5").assertIsNotEnabled()
        cell.assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.StateDescription))
        compose.runOnIdle { assertEquals(listOf(HapticFeedbackType.Reject), effects) }
    }

    @After
    fun cancelScopes() {
        if (::model.isInitialized) model.viewModelScope.cancel()
        persistenceScope.cancel()
    }

    private fun tap(id: Int) {
        compose.onNodeWithText(compose.activity.getString(id)).performClick()
    }

    private fun waitForState(tag: String, state: Int) {
        val description = compose.activity.getString(state)
        val matcher = hasTestTag(tag) and SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, description)
        compose.waitUntil(5_000) { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
    }
}
