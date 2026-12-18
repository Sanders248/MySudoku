package com.example.mysudoku.ui.game

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.mysudoku.R
import com.example.mysudoku.domain.BoardTheme
import com.example.mysudoku.domain.EMPTY_CELL
import com.example.mysudoku.domain.digitBit
import com.example.mysudoku.ui.themes.BoardSymbol
import com.example.mysudoku.ui.themes.boardSwatchColor
import com.example.mysudoku.ui.themes.boardSymbolName
import com.example.mysudoku.ui.themes.swatchInk

@Composable
internal fun GameKeypad(
    theme: BoardTheme,
    canEnter: Boolean,
    canErase: Boolean,
    canUndo: Boolean,
    completedDigits: Set<Int>,
    notesMode: Boolean,
    notes: Int,
    onDigit: (Int) -> Unit,
    onUndo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val completedDescription = stringResource(R.string.digit_completed)
    val colors = MaterialTheme.colorScheme
    BoxWithConstraints(modifier.widthIn(max = 496.dp).fillMaxWidth()) {
        val numbers = when {
            maxWidth >= 480.dp -> listOf(1..9)
            maxWidth >= 270.dp -> listOf(1..5, 6..9)
            else -> listOf(1..3, 4..6, 7..9)
        }
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            for (row in numbers) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (row.count() == 4) Box(Modifier.weight(0.5f))
                    for (digit in row) {
                        val marked = notesMode && notes and digitBit(digit) != 0
                        val showCompleted = digit in completedDigits && !marked
                        val enabled = canEnter && !showCompleted
                        val label = if (theme == BoardTheme.NUMBERS) null else boardSymbolName(theme, digit)
                        val swatch = if (theme == BoardTheme.COLORS) boardSwatchColor(digit) else null
                        val completionBadge = if (showCompleted) {
                            Modifier.completedDigitBadge(colors.onSurfaceVariant, colors.surface)
                        } else Modifier
                        FilledTonalButton(
                            onClick = { onDigit(digit) },
                            enabled = enabled,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).then(completionBadge)
                                .testTag("digit_$digit")
                                .semantics {
                                    if (showCompleted) stateDescription = completedDescription
                                    if (notesMode) selected = marked
                                    if (label != null) contentDescription = label
                                },
                            shape = RoundedCornerShape(12.dp),
                            border = when {
                                marked -> BorderStroke(2.dp, swatch?.let(::swatchInk) ?: colors.primary)
                                showCompleted -> BorderStroke(1.dp, colors.outlineVariant)
                                else -> null
                            },
                            contentPadding = PaddingValues(horizontal = 0.dp),
                            colors = when {
                                showCompleted -> ButtonDefaults.filledTonalButtonColors(
                                    disabledContainerColor = swatch?.let { lerp(it, colors.surfaceContainerLow, 0.7f) }
                                        ?: colors.surfaceContainerLow,
                                    disabledContentColor = colors.onSurfaceVariant.copy(alpha = 0.52f),
                                )
                                swatch != null -> ButtonDefaults.filledTonalButtonColors(
                                    containerColor = swatch,
                                    disabledContainerColor = lerp(swatch, colors.surfaceContainerHigh, 0.8f),
                                )
                                marked -> ButtonDefaults.filledTonalButtonColors(
                                    containerColor = colors.primaryContainer,
                                    contentColor = colors.onPrimaryContainer,
                                )
                                else -> ButtonDefaults.filledTonalButtonColors()
                            },
                        ) {
                            if (swatch == null) {
                                val symbolModifier = if (label == null) Modifier else Modifier.clearAndSetSemantics {}
                                val dimmed = !enabled && theme != BoardTheme.NUMBERS && theme != BoardTheme.CHESS
                                val alpha = if (showCompleted) 0.48f else 0.38f
                                BoardSymbol(theme, digit, 26.dp, if (dimmed) symbolModifier.alpha(alpha) else symbolModifier)
                            }
                        }
                    }
                    if (row.count() == 4) Box(Modifier.weight(0.5f))
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { onDigit(EMPTY_CELL) },
                    enabled = canErase,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) { Text(stringResource(R.string.erase)) }
                OutlinedButton(
                    onClick = onUndo,
                    enabled = canUndo,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) { Text(stringResource(R.string.undo)) }
            }
        }
    }
}

private fun Modifier.completedDigitBadge(container: Color, ink: Color): Modifier = drawWithContent {
    drawContent()
    val radius = 9.dp.toPx()
    val inset = radius + 3.dp.toPx()
    val x = if (layoutDirection == LayoutDirection.Ltr) size.width - inset else inset
    val position = Offset(x, inset)
    val reach = 3.5.dp.toPx()
    val stroke = 2.dp.toPx()
    val descending = Offset(reach, reach)
    val ascending = Offset(reach, -reach)

    drawCircle(container, radius, position)
    drawLine(ink, position - descending, position + descending, stroke, StrokeCap.Round)
    drawLine(ink, position - ascending, position + ascending, stroke, StrokeCap.Round)
}
