package com.example.mysudoku.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.mysudoku.R
import com.example.mysudoku.domain.Difficulty
import com.example.mysudoku.ui.NewGameOptions
import com.example.mysudoku.ui.NewGameState
import com.example.mysudoku.ui.SudokuViewModel
import com.example.mysudoku.ui.components.descriptionResource
import com.example.mysudoku.ui.components.titleResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NewGameSheet(state: NewGameState, options: NewGameOptions, viewModel: SudokuViewModel) {
    val closing = state is NewGameState.Closing
    val visibleState = (state as? NewGameState.Closing)?.previous ?: state
    val canDismiss by rememberUpdatedState(state !is NewGameState.Saving && state !is NewGameState.Ready)
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true) { target ->
        target != SheetValue.Hidden || canDismiss
    }
    val requestDismissal = { viewModel.closeNewGame(animate = true) }
    LaunchedEffect(closing, sheet) {
        if (closing) {
            sheet.hide()
            if (!sheet.isVisible) viewModel.closeNewGame()
        }
    }

    ModalBottomSheet(
        onDismissRequest = { viewModel.closeNewGame() },
        sheetState = sheet,
        sheetGesturesEnabled = !closing,
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = false, shouldDismissOnClickOutside = !closing),
    ) {
        BackHandler(onBack = requestDismissal)
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (visibleState) {
                NewGameState.Choosing -> {
                    DifficultyPicker(options.difficulty, viewModel::chooseDifficulty)
                    if (options.theme != null) {
                        Text(
                            text = stringResource(R.string.new_game_suggested_theme, stringResource(options.theme.titleResource)),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    HorizontalDivider()
                    Text(
                        text = stringResource(R.string.game_aids),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.semantics { heading() },
                    )
                    AidOption(
                        title = stringResource(R.string.highlight_related_cells),
                        details = stringResource(R.string.highlight_related_cells_details),
                        enabled = options.aids.highlightRelatedCells,
                        onChange = viewModel::setHighlightRelatedCells,
                    )
                    AidOption(
                        title = stringResource(R.string.highlight_matching_digits),
                        details = stringResource(R.string.highlight_matching_digits_details),
                        enabled = options.aids.highlightMatchingDigits,
                        onChange = viewModel::setHighlightMatchingDigits,
                    )
                    AidOption(
                        title = stringResource(R.string.disable_completed_digits),
                        details = stringResource(R.string.disable_completed_digits_details),
                        enabled = options.aids.disableCompletedDigits,
                        onChange = viewModel::setDisableCompletedDigits,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = requestDismissal, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(stringResource(R.string.cancel))
                        }
                        Button(onClick = viewModel::startNewGame, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                            Text(stringResource(R.string.play))
                        }
                    }
                }
                NewGameState.Confirm -> {
                    SheetTitle(stringResource(R.string.replace_game_title))
                    Text(stringResource(R.string.replace_game_details))
                    Button(onClick = viewModel::confirmReplacement, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.replace_game))
                    }
                    TextButton(onClick = viewModel::returnToDifficulties, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.back_to_difficulties))
                    }
                }
                is NewGameState.Generating -> {
                    GenerationStatus(visibleState.difficulty)
                    TextButton(onClick = requestDismissal, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.cancel))
                    }
                }
                is NewGameState.Saving -> GenerationStatus(visibleState.difficulty)
                is NewGameState.Ready -> GenerationStatus()
                NewGameState.Failed -> {
                    SheetTitle(stringResource(R.string.generation_failed))
                    Button(onClick = viewModel::retryGeneration, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.retry))
                    }
                    TextButton(onClick = viewModel::returnToDifficulties, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.back_to_difficulties))
                    }
                }
                NewGameState.Closed, is NewGameState.Closing -> Unit
            }
        }
    }
}

@Composable
private fun DifficultyPicker(selected: Difficulty, onSelect: (Difficulty) -> Unit) {
    Column {
        SheetTitle(stringResource(R.string.choose_difficulty))
        FlowRow(
            modifier = Modifier.fillMaxWidth().selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Difficulty.entries.forEach { difficulty ->
                FilterChip(
                    selected = selected == difficulty,
                    onClick = { onSelect(difficulty) },
                    label = { Text(stringResource(difficulty.titleResource)) },
                )
            }
        }
        Text(
            text = stringResource(selected.descriptionResource),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun AidOption(title: String, details: String, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .toggleable(value = enabled, role = Role.Switch, onValueChange = onChange),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = details,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = enabled, onCheckedChange = null)
    }
}

@Composable
private fun SheetTitle(text: String) {
    Text(text, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
}

@Composable
private fun GenerationStatus(difficulty: Difficulty? = null) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            SheetTitle(stringResource(R.string.generating_grid))
            if (difficulty != null) Text(stringResource(difficulty.titleResource))
        }
    }
}
