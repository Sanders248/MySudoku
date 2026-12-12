package com.example.mysudoku

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.datastore.core.DataStoreFactory
import androidx.lifecycle.viewModelScope
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.mysudoku.data.GameRepository
import com.example.mysudoku.data.PlayerDataSerializer
import com.example.mysudoku.domain.Puzzle
import com.example.mysudoku.domain.PuzzleGenerator
import com.example.mysudoku.domain.SudokuGrid
import com.example.mysudoku.ui.SudokuApp
import com.example.mysudoku.ui.SudokuViewModel
import com.example.mysudoku.ui.theme.MySudokuTheme
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SudokuFlowTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val persistenceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var model: SudokuViewModel

    @Test
    fun signalsErrorsThenFinishesAndOpensAnotherGrid() {
        launchGame()
        tap(R.string.new_grid)
        tap(R.string.difficulty_easy)
        waitForBoard()

        compose.onNodeWithTag("cell_2").performClick()
        compose.onNodeWithTag("digit_8").assertIsNotEnabled()
        compose.onNodeWithTag("cell_0").performClick()
        compose.onNodeWithTag("digit_8").assertIsEnabled().performClick()
        assertCellState(0, R.string.cell_incorrect)
        tap(R.string.erase)
        assertCellState(0, R.string.cell_empty)
        tap(R.string.undo)
        assertCellState(0, R.string.cell_incorrect)

        compose.onNodeWithTag("digit_5").performClick()
        compose.onNodeWithTag("cell_1").performClick()
        compose.onNodeWithTag("digit_3").performClick()
        compose.onNodeWithText(string(R.string.victory_title)).assertIsDisplayed()
        compose.onNodeWithText(string(R.string.first_grid)).assertIsDisplayed()

        tap(R.string.new_grid)
        tap(R.string.difficulty_medium)
        waitForBoard()
        assertCellState(0, R.string.cell_empty)
        compose.onNodeWithText(string(R.string.difficulty_medium)).assertIsDisplayed()

        compose.onNodeWithContentDescription(string(R.string.back)).performClick()
        tap(R.string.progress)
        compose.onNodeWithTag("total_wins").assertTextEquals("1")
    }

    @Test
    fun cancellingReplacementKeepsTheCurrentGrid() {
        launchGame()
        tap(R.string.new_grid)
        tap(R.string.difficulty_easy)
        waitForBoard()
        compose.onNodeWithTag("digit_5").performClick()
        compose.onNodeWithContentDescription(string(R.string.back)).performClick()

        tap(R.string.new_grid)
        tap(R.string.difficulty_hard)
        compose.onNodeWithText(string(R.string.replace_game_title)).assertIsDisplayed()
        tap(R.string.back_to_difficulties)
        tap(R.string.cancel)

        tap(R.string.resume_game)
        waitForBoard()
        assertCellState(0, R.string.cell_correct)
        compose.onNodeWithText(string(R.string.difficulty_easy)).assertIsDisplayed()
    }

    @After
    fun closeStore() {
        if (::model.isInitialized) model.viewModelScope.cancel()
        persistenceScope.cancel()
    }

    private fun launchGame() {
        val save = File(compose.activity.cacheDir, "test-${UUID.randomUUID()}.json")
        val repository = GameRepository(DataStoreFactory.create(PlayerDataSerializer, scope = persistenceScope) { save })
        val solution = SudokuGrid.parse("534128796619475382782639154953267418271984635846351927165843279328796541497512863")
        val knownGrid = solution.withDigit(0, 0).withDigit(1, 0)
        compose.runOnUiThread {
            model = SudokuViewModel(repository, generator = PuzzleGenerator { difficulty, _ ->
                Puzzle(difficulty, knownGrid, solution)
            })
        }
        compose.setContent { MySudokuTheme { SudokuApp(model) } }
    }

    private fun tap(id: Int) {
        val text = string(id)
        compose.waitUntil(5_000) { compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(text).performClick()
    }

    private fun string(id: Int): String = compose.activity.getString(id)

    private fun waitForBoard() = compose.waitUntil(5_000) {
        compose.onAllNodesWithTag("sudoku_board").fetchSemanticsNodes().size == 1
    }

    private fun assertCellState(cell: Int, id: Int) {
        val tag = "cell_$cell"
        val state = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, string(id))
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasTestTag(tag) and state).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag(tag).assert(state)
    }
}
