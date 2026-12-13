package com.example.mysudoku.ui.game

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.compositeOver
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.mysudoku.R
import com.example.mysudoku.domain.BOX_SIZE
import com.example.mysudoku.domain.BoardTheme
import com.example.mysudoku.domain.EMPTY_CELL
import com.example.mysudoku.domain.GRID_SIZE
import com.example.mysudoku.domain.GameSession
import com.example.mysudoku.domain.boxOf
import com.example.mysudoku.domain.columnOf
import com.example.mysudoku.domain.digitBit
import com.example.mysudoku.domain.rowOf
import com.example.mysudoku.ui.themes.BoardSymbol
import com.example.mysudoku.ui.themes.boardSwatchColor
import com.example.mysudoku.ui.themes.boardSymbolName
import com.example.mysudoku.ui.themes.boardSymbolNames
import com.example.mysudoku.ui.themes.swatchInk

@Composable
internal fun SudokuBoard(
    game: GameSession,
    theme: BoardTheme,
    selectedCell: Int,
    onSelectCell: (Int) -> Unit,
    modifier: Modifier = Modifier,
    hintSources: Set<Int> = emptySet(),
    hintTargets: Set<Int> = emptySet(),
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(8.dp)
    val selectedRow = rowOf(selectedCell)
    val selectedColumn = columnOf(selectedCell)
    val selectedBox = boxOf(selectedCell)
    val showSelectionAids = hintSources.isEmpty() && hintTargets.isEmpty()
    val matchingDigit = game.board[selectedCell].takeIf { showSelectionAids && game.aids.highlightMatchingDigits && it != EMPTY_CELL }
    BoxWithConstraints(
        modifier.clip(shape).background(colors.surface).border(1.5.dp, colors.outline, shape)
            .testTag("sudoku_board"),
    ) {
        val fontScale = LocalDensity.current.fontScale
        val digitSize = minOf(maxWidth.value / GRID_SIZE * 0.60f / fontScale, 28f).sp
        val symbolSize = minOf(maxWidth / GRID_SIZE * 0.70f, 35.dp)
        Column(Modifier.fillMaxSize().selectableGroup().gridLines(colors.outline.copy(alpha = 0.62f), colors.outline)) {
            repeat(GRID_SIZE) { row ->
                Row(Modifier.fillMaxWidth().weight(1f)) {
                    repeat(GRID_SIZE) { column ->
                        val cell = row * GRID_SIZE + column
                        val digit = game.board[cell]
                        val related = showSelectionAids && game.aids.highlightRelatedCells &&
                            (row == selectedRow || column == selectedColumn || boxOf(cell) == selectedBox)
                        SudokuCell(
                            cell = cell,
                            digit = digit,
                            notes = game.notesAt(cell),
                            theme = theme,
                            given = game.puzzle.givens[cell] != EMPTY_CELL,
                            incorrect = game.isIncorrect(cell),
                            selected = cell == selectedCell,
                            matchesSelection = digit == matchingDigit && cell != selectedCell,
                            related = related,
                            hintSource = cell in hintSources,
                            hintTarget = cell in hintTargets,
                            digitSize = digitSize,
                            symbolSize = symbolSize,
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
    notes: Int,
    theme: BoardTheme,
    given: Boolean,
    incorrect: Boolean,
    selected: Boolean,
    matchesSelection: Boolean,
    related: Boolean,
    hintSource: Boolean,
    hintTarget: Boolean,
    digitSize: TextUnit,
    symbolSize: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val row = rowOf(cell) + 1
    val column = columnOf(cell) + 1
    val label = when {
        notes != 0 -> stringResource(R.string.cell_notes, row, column, boardSymbolNames(theme, notes))
        digit == EMPTY_CELL -> stringResource(R.string.cell_position, row, column)
        theme == BoardTheme.NUMBERS -> stringResource(R.string.cell_value, row, column, digit)
        else -> stringResource(R.string.cell_symbol, row, column, boardSymbolName(theme, digit))
    }
    val cellState = when {
        given -> stringResource(R.string.cell_given)
        incorrect -> stringResource(R.string.cell_incorrect)
        digit == EMPTY_CELL -> stringResource(R.string.cell_empty)
        else -> null
    }
    val aidState = when {
        hintTarget -> stringResource(R.string.hint_target_cell)
        hintSource -> stringResource(R.string.hint_source_cell)
        matchesSelection -> stringResource(R.string.matching_cell_state)
        else -> null
    }
    val description = listOfNotNull(cellState, aidState).joinToString(". ")
    val swatch = if (theme == BoardTheme.COLORS && digit != EMPTY_CELL) boardSwatchColor(digit) else null
    val fill = when {
        incorrect -> colors.errorContainer
        hintTarget -> colors.tertiaryContainer
        hintSource -> colors.tertiary.copy(alpha = 0.20f).compositeOver(colors.surface)
        selected -> colors.primaryContainer
        matchesSelection -> colors.primary.copy(alpha = 0.24f).compositeOver(colors.primaryContainer)
        related -> colors.primary.copy(alpha = 0.21f).compositeOver(colors.surface)
        else -> colors.surface
    }
    val ink = swatch?.let(::swatchInk) ?: when {
        incorrect -> colors.onErrorContainer
        hintTarget -> colors.onTertiaryContainer
        selected || matchesSelection -> colors.onPrimaryContainer
        else -> colors.onSurface
    }
    val border = when {
        hintTarget -> colors.tertiary
        incorrect -> colors.error
        selected -> colors.primary
        else -> null
    }

    Box(
        modifier = modifier.background(fill).testTag("cell_$cell")
            .selectable(selected = selected, onClick = onClick, role = Role.Button)
            .semantics {
                contentDescription = label
                if (description.isNotEmpty()) stateDescription = description
                if (selected && incorrect) liveRegion = LiveRegionMode.Polite
            },
        contentAlignment = Alignment.Center,
    ) {
        if (swatch != null) {
            // Leave room for the highlight around a colored tile while keeping its value visible.
            val inset = when {
                border != null || matchesSelection -> 4.dp
                related || hintSource -> 3.dp
                else -> 0.dp
            }
            Box(Modifier.matchParentSize().padding(inset).background(swatch))
        }
        if (border != null) {
            val thickness = if (selected || hintTarget) 2.dp else 1.5.dp
            Box(Modifier.matchParentSize().padding(1.dp).border(thickness, border, RoundedCornerShape(4.dp)))
        }
        if (notes != 0) {
            val noteInk = if (hintTarget) colors.onTertiaryContainer else colors.onSurface
            CellNotes(theme, notes, symbolSize * 0.4f, noteInk, Modifier.clearAndSetSemantics {})
        } else if (digit != EMPTY_CELL) {
            if (swatch == null) {
                BoardSymbol(
                    theme = theme,
                    digit = digit,
                    size = symbolSize,
                    modifier = Modifier.clearAndSetSemantics {},
                    tint = ink,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = digitSize,
                        lineHeight = digitSize,
                        fontWeight = if (given) FontWeight.Bold else FontWeight.Medium,
                    ),
                )
            }
            if (theme != BoardTheme.NUMBERS && given) {
                val marker = if (swatch == null) colors.onSurfaceVariant else ink
                Box(Modifier.align(Alignment.BottomStart).padding(4.dp).size(3.dp).background(marker, CircleShape))
            }
        }
        if (matchesSelection) {
            Box(Modifier.align(Alignment.TopStart).padding(4.dp).size(width = 8.dp, height = 3.dp).background(ink, CircleShape))
        }
        if (incorrect) {
            CellErrorBadge(Modifier.align(Alignment.TopEnd).padding(3.dp).size(minOf(symbolSize * 0.48f, 13.dp)))
        }
    }
}

@Composable
private fun CellErrorBadge(modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Canvas(modifier.background(colors.error, CircleShape)) {
        val inset = size.width * 0.31f
        val end = size.width - inset
        val stroke = size.width * 0.12f
        drawLine(colors.onError, Offset(inset, inset), Offset(end, end), stroke, StrokeCap.Round)
        drawLine(colors.onError, Offset(inset, end), Offset(end, inset), stroke, StrokeCap.Round)
    }
}

@Composable
private fun CellNotes(theme: BoardTheme, notes: Int, size: Dp, ink: Color, modifier: Modifier = Modifier) {
    val fontSize = with(LocalDensity.current) { size.toSp() }
    val style = MaterialTheme.typography.labelSmall.copy(fontSize = fontSize, lineHeight = fontSize)
    Column(modifier.fillMaxSize().padding(2.dp)) {
        repeat(BOX_SIZE) { row ->
            Row(Modifier.fillMaxWidth().weight(1f)) {
                repeat(BOX_SIZE) { column ->
                    val digit = row * BOX_SIZE + column + 1
                    Box(Modifier.weight(1f).fillMaxSize(), contentAlignment = Alignment.Center) {
                        if (notes and digitBit(digit) != 0) {
                            BoardSymbol(theme, digit, size, textStyle = style, tint = ink)
                        }
                    }
                }
            }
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
