package com.example.mysudoku.ui.game

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.mysudoku.R
import com.example.mysudoku.domain.BoardTheme
import com.example.mysudoku.domain.SudokuDeduction
import com.example.mysudoku.domain.SudokuHint
import com.example.mysudoku.domain.SudokuTechnique
import com.example.mysudoku.domain.UnitKind
import com.example.mysudoku.domain.boxOf
import com.example.mysudoku.domain.columnOf
import com.example.mysudoku.domain.rowOf
import com.example.mysudoku.ui.themes.boardSymbolNames

@Composable
internal fun GameHintCard(hint: SudokuHint, stepIndex: Int, theme: BoardTheme, onNext: () -> Unit, onClose: () -> Unit) {
    val steps = (hint as? SudokuHint.Steps)?.deductions.orEmpty()
    val step = steps.getOrNull(stepIndex)
    var explained by remember(hint, stepIndex) { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val title = when (hint) {
        is SudokuHint.Steps -> checkNotNull(step).technique.titleResource
        is SudokuHint.IncorrectEntry -> R.string.hint_incorrect_title
        SudokuHint.Unavailable -> R.string.hint_unavailable_title
    }
    val message = when (hint) {
        is SudokuHint.Steps -> if (explained) {
            hintExplanation(checkNotNull(step), theme, afterElimination = stepIndex > 0)
        } else {
            stringResource(R.string.hint_observe)
        }
        is SudokuHint.IncorrectEntry -> stringResource(R.string.hint_incorrect_message, coordinates(hint.cell))
        SudokuHint.Unavailable -> stringResource(R.string.hint_unavailable_message)
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = colors.surfaceContainerLow,
        border = BorderStroke(1.dp, colors.outlineVariant),
    ) {
        Column(Modifier.padding(start = 14.dp, top = 12.dp, end = 14.dp, bottom = 4.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(title), Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                if (steps.size > 1) {
                    Text(stringResource(R.string.hint_step_count, stepIndex + 1, steps.size), style = MaterialTheme.typography.labelMedium)
                }
            }
            Text(
                text = message,
                modifier = Modifier.padding(top = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (step != null) {
                    if (!explained) {
                        TextButton(onClick = { explained = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(stringResource(R.string.hint_explain))
                        }
                    } else if (stepIndex < steps.lastIndex) {
                        TextButton(onClick = onNext, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(stringResource(R.string.hint_next))
                        }
                    }
                }
                TextButton(onClick = onClose, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.hint_close))
                }
            }
        }
    }
}

@get:StringRes
private val SudokuTechnique.titleResource: Int get() = when (this) {
    SudokuTechnique.SINGLE_CANDIDATE -> R.string.hint_single_candidate
    SudokuTechnique.SINGLE_POSITION -> R.string.hint_single_position
    SudokuTechnique.POINTING_CANDIDATES -> R.string.hint_pointing
    SudokuTechnique.NAKED_PAIR -> R.string.hint_naked_pair
    SudokuTechnique.HIDDEN_PAIR -> R.string.hint_hidden_pair
    SudokuTechnique.X_WING -> R.string.hint_x_wing
}

@Composable
private fun hintExplanation(deduction: SudokuDeduction, theme: BoardTheme, afterElimination: Boolean): String {
    val values = boardSymbolNames(theme, deduction.digitMask)
    val unit = deduction.unit
    val unitName = unit?.let {
        val name = when (it.kind) {
            UnitKind.ROW -> R.string.hint_row
            UnitKind.COLUMN -> R.string.hint_column
            UnitKind.BOX -> R.string.hint_box
        }
        stringResource(name, it.index + 1)
    }.orEmpty()

    return when (deduction.technique) {
        SudokuTechnique.SINGLE_CANDIDATE -> stringResource(
            if (afterElimination) R.string.hint_single_candidate_after else R.string.hint_single_candidate_message,
            coordinates(deduction.targets.single()), values,
        )
        SudokuTechnique.SINGLE_POSITION -> stringResource(
            R.string.hint_single_position_message, unitName, values, coordinates(deduction.targets.single()),
        )
        SudokuTechnique.POINTING_CANDIDATES -> stringResource(
            R.string.hint_pointing_message, boxOf(deduction.sources.first()) + 1, values, unitName,
        )
        SudokuTechnique.NAKED_PAIR -> stringResource(R.string.hint_naked_pair_message, values, unitName)
        SudokuTechnique.HIDDEN_PAIR -> stringResource(R.string.hint_hidden_pair_message, unitName, values)
        SudokuTechnique.X_WING -> {
            val (firstRow, secondRow) = deduction.sources.map(::rowOf).distinct().sorted()
            val (firstColumn, secondColumn) = deduction.sources.map(::columnOf).distinct().sorted()
            stringResource(
                if (unit?.kind == UnitKind.ROW) R.string.hint_x_wing_rows else R.string.hint_x_wing_columns,
                values, firstRow + 1, secondRow + 1, firstColumn + 1, secondColumn + 1,
            )
        }
    }
}

@Composable
private fun coordinates(cell: Int): String = stringResource(R.string.hint_coordinates, rowOf(cell) + 1, columnOf(cell) + 1)
