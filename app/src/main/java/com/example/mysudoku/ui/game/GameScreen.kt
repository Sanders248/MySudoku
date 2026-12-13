package com.example.mysudoku.ui.game

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.mysudoku.R
import com.example.mysudoku.domain.BoardTheme
import com.example.mysudoku.domain.CELL_COUNT
import com.example.mysudoku.domain.EMPTY_CELL
import com.example.mysudoku.domain.GRID_SIZE
import com.example.mysudoku.domain.GameSession
import com.example.mysudoku.ui.SudokuViewModel
import com.example.mysudoku.ui.components.ScreenHeader
import com.example.mysudoku.ui.components.durationLabel
import com.example.mysudoku.ui.components.titleResource

@Composable
internal fun GameRoute(game: GameSession, theme: BoardTheme, viewModel: SudokuViewModel, onBack: () -> Unit) {
    if (game.victory == null) {
        LifecycleResumeEffect(game.id) {
            viewModel.resumeClock(game.id)
            onPauseOrDispose { viewModel.pauseClock(game.id) }
        }
    }
    val clock by viewModel.clock.collectAsStateWithLifecycle()
    val liveMillis = clock?.takeIf { it.gameId == game.id && game.victory == null }?.elapsedMillis
    var selectedCell by rememberSaveable(game.id) {
        val firstEmpty = (0 until CELL_COUNT).firstOrNull { game.board[it] == EMPTY_CELL }
        val firstIncorrect = (0 until CELL_COUNT).firstOrNull { game.isIncorrect(it) }
        mutableIntStateOf(firstEmpty ?: firstIncorrect ?: 0)
    }

    GameScreen(
        game = game,
        theme = theme,
        elapsedMillis = maxOf(game.elapsedMillis, liveMillis ?: 0),
        selectedCell = selectedCell,
        onSelectCell = { selectedCell = it },
        onDigit = { viewModel.enterDigit(game.id, selectedCell, it) },
        onUndo = { viewModel.undo(game.id) },
        onBack = onBack,
    )
}

@Composable
private fun GameScreen(
    game: GameSession,
    theme: BoardTheme,
    elapsedMillis: Long,
    selectedCell: Int,
    onSelectCell: (Int) -> Unit,
    onDigit: (Int) -> Unit,
    onUndo: () -> Unit,
    onBack: () -> Unit,
) {
    val completedDigits = remember(game.board, game.puzzle.solution, game.aids) {
        (1..GRID_SIZE).filter(game::isDigitDisabled).toSet()
    }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(stringResource(game.puzzle.difficulty.titleResource), onBack) { GameTime(elapsedMillis) }

        BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
            val wide = maxWidth >= 580.dp && maxWidth > maxHeight
            val editable = game.canEdit(selectedCell)
            val keypad: @Composable (Modifier) -> Unit = { modifier ->
                GameKeypad(
                    theme = theme,
                    canEnter = editable,
                    canErase = editable && game.board[selectedCell] != EMPTY_CELL,
                    canUndo = game.victory == null && game.moves.isNotEmpty(),
                    completedDigits = completedDigits,
                    onDigit = onDigit,
                    onUndo = onUndo,
                    modifier = modifier,
                )
            }
            if (wide) {
                val side = minOf((maxHeight - 12.dp).coerceAtLeast(0.dp), maxWidth - 274.dp, 496.dp)
                Row(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SudokuBoard(game, theme, selectedCell, onSelectCell, Modifier.size(side))
                    keypad(Modifier.weight(1f, fill = false))
                }
            } else {
                val widthLimit = minOf(maxWidth, 496.dp)
                val controlsHeight = if (widthLimit < 270.dp) 234.dp else 180.dp
                val side = minOf(widthLimit, (maxHeight - controlsHeight).coerceAtLeast(minOf(272.dp, widthLimit)))
                Column(
                    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    SudokuBoard(game, theme, selectedCell, onSelectCell, Modifier.size(side))
                    keypad(Modifier.widthIn(max = widthLimit).fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun GameTime(elapsedMillis: Long) {
    val description = stringResource(R.string.game_time, durationLabel(elapsedMillis, spoken = true))
    Surface(
        modifier = Modifier.padding(end = 14.dp),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Box(Modifier.padding(horizontal = 12.dp, vertical = 7.dp)) {
            Text(
                text = durationLabel(elapsedMillis),
                modifier = Modifier.testTag("game_time").clearAndSetSemantics { contentDescription = description },
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
            )
        }
    }
}
