package com.example.mysudoku.ui.game

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.mysudoku.R
import com.example.mysudoku.domain.BOX_SIZE
import com.example.mysudoku.domain.EMPTY_CELL
import com.example.mysudoku.domain.GRID_SIZE
import com.example.mysudoku.domain.GameSession
import com.example.mysudoku.domain.boxOf
import com.example.mysudoku.domain.columnOf
import com.example.mysudoku.domain.rowOf

@Composable
internal fun SudokuBoard(
    game: GameSession,
    selectedCell: Int,
    onSelectCell: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(8.dp)
    val selectedRow = rowOf(selectedCell)
    val selectedColumn = columnOf(selectedCell)
    val selectedBox = boxOf(selectedCell)
    val matchingDigit = game.board[selectedCell].takeIf { game.aids.highlightMatchingDigits && it != EMPTY_CELL }
    BoxWithConstraints(
        modifier.clip(shape).background(colors.surface).border(1.5.dp, colors.outline, shape)
            .testTag("sudoku_board"),
    ) {
        val fontScale = LocalDensity.current.fontScale
        val digitSize = minOf(maxWidth.value / GRID_SIZE * 0.60f / fontScale, 28f).sp
        Column(Modifier.fillMaxSize().selectableGroup().gridLines(colors.outlineVariant, colors.outline)) {
            repeat(GRID_SIZE) { row ->
                Row(Modifier.fillMaxWidth().weight(1f)) {
                    repeat(GRID_SIZE) { column ->
                        val cell = row * GRID_SIZE + column
                        val digit = game.board[cell]
                        val related = game.aids.highlightRelatedCells &&
                            (row == selectedRow || column == selectedColumn || boxOf(cell) == selectedBox)
                        SudokuCell(
                            cell = cell,
                            digit = digit,
                            given = game.puzzle.givens[cell] != EMPTY_CELL,
                            incorrect = game.isIncorrect(cell),
                            selected = cell == selectedCell,
                            matchesSelection = digit == matchingDigit && cell != selectedCell,
                            related = related,
                            digitSize = digitSize,
                            onClick = { onSelectCell(cell) },
                            modifier = Modifier.weight(1f).fillMaxSize(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SudokuCell(
    cell: Int,
    digit: Int,
    given: Boolean,
    incorrect: Boolean,
    selected: Boolean,
    matchesSelection: Boolean,
    related: Boolean,
    digitSize: TextUnit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val label = if (digit == EMPTY_CELL) stringResource(R.string.cell_position, rowOf(cell) + 1, columnOf(cell) + 1)
    else stringResource(R.string.cell_value, rowOf(cell) + 1, columnOf(cell) + 1, digit)
    val cellState = stringResource(when {
        given -> R.string.cell_given
        incorrect -> R.string.cell_incorrect
        digit == EMPTY_CELL -> R.string.cell_empty
        else -> R.string.cell_correct
    })
    val description = if (matchesSelection) stringResource(R.string.matching_cell_state, cellState) else cellState
    val fill = when {
        incorrect -> colors.errorContainer
        selected || matchesSelection -> colors.primaryContainer
        related -> colors.surfaceContainer
        else -> colors.surface
    }
    val ink = when {
        incorrect -> colors.onErrorContainer
        given -> colors.onSurface
        else -> colors.primary
    }

    Box(
        modifier = modifier.background(fill).testTag("cell_$cell")
            .selectable(selected = selected, onClick = onClick, role = Role.Button)
            .semantics {
                contentDescription = label
                stateDescription = description
                if (selected) liveRegion = LiveRegionMode.Polite
            },
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            val border = if (incorrect) colors.error else colors.primary
            Box(Modifier.fillMaxSize().padding(2.dp).border(1.5.dp, border, RoundedCornerShape(3.dp)))
        }
        if (matchesSelection) {
            val marker = if (incorrect) colors.onErrorContainer else colors.primary
            Box(Modifier.align(Alignment.TopEnd).padding(4.dp).size(5.dp).background(marker, CircleShape))
        }
        if (digit != EMPTY_CELL) {
            Text(
                text = digit.toString(),
                modifier = Modifier.clearAndSetSemantics {},
                color = ink,
                fontSize = digitSize,
                lineHeight = digitSize,
                fontWeight = if (given) FontWeight.Bold else FontWeight.Medium,
                textDecoration = if (incorrect) TextDecoration.Underline else TextDecoration.None,
                maxLines = 1,
            )
        }
    }
}

private fun Modifier.gridLines(thin: Color, thick: Color): Modifier = drawWithContent {
    drawContent()
    for (line in 1 until GRID_SIZE) {
        val blockBoundary = line % BOX_SIZE == 0
        val color = if (blockBoundary) thick else thin
        val width = if (blockBoundary) 1.7.dp.toPx() else 0.75.dp.toPx()
        val x = size.width * line / GRID_SIZE
        val y = size.height * line / GRID_SIZE
        drawLine(color, Offset(x, 0f), Offset(x, size.height), width)
        drawLine(color, Offset(0f, y), Offset(size.width, y), width)
    }
}
