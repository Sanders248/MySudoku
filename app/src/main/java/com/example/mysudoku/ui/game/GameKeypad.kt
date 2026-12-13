package com.example.mysudoku.ui.game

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
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.example.mysudoku.R
import com.example.mysudoku.domain.EMPTY_CELL

@Composable
internal fun GameKeypad(
    canEnter: Boolean,
    canErase: Boolean,
    canUndo: Boolean,
    completedDigits: Set<Int>,
    onDigit: (Int) -> Unit,
    onUndo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val completedDescription = stringResource(R.string.digit_completed)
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
                        val completed = digit in completedDigits
                        FilledTonalButton(
                            onClick = { onDigit(digit) },
                            enabled = canEnter && !completed,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("digit_$digit")
                                .semantics { if (completed) stateDescription = completedDescription },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 0.dp),
                        ) {
                            Text(digit.toString(), style = MaterialTheme.typography.titleLarge)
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
