package com.example.mysudoku.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.mysudoku.R
import com.example.mysudoku.domain.Difficulty
import com.example.mysudoku.ui.NewGameState
import com.example.mysudoku.ui.SudokuViewModel
import com.example.mysudoku.ui.components.descriptionResource
import com.example.mysudoku.ui.components.titleResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NewGameSheet(state: NewGameState, viewModel: SudokuViewModel) {
    val canDismiss by rememberUpdatedState(state !is NewGameState.Saving && state !is NewGameState.Ready)
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true) { target ->
        target != SheetValue.Hidden || canDismiss
    }
    ModalBottomSheet(onDismissRequest = viewModel::closeNewGame, sheetState = sheet) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (state) {
                NewGameState.Choosing -> {
                    SheetTitle(stringResource(R.string.choose_difficulty))
                    Difficulty.entries.forEach { difficulty ->
                        DifficultyOption(difficulty) { viewModel.chooseDifficulty(difficulty) }
                    }
                    TextButton(onClick = viewModel::closeNewGame, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.cancel))
                    }
                }
                is NewGameState.Confirm -> {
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
                    GenerationStatus(state.difficulty)
                    TextButton(onClick = viewModel::closeNewGame, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.cancel))
                    }
                }
                is NewGameState.Saving -> GenerationStatus(state.difficulty)
                is NewGameState.Ready -> GenerationStatus()
                is NewGameState.Failed -> {
                    SheetTitle(stringResource(R.string.generation_failed))
                    Button(onClick = viewModel::retryGeneration, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.retry))
                    }
                    TextButton(onClick = viewModel::returnToDifficulties, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.back_to_difficulties))
                    }
                }
                NewGameState.Closed -> Unit
            }
        }
    }
}

@Composable
private fun DifficultyOption(difficulty: Difficulty, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.large,
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 13.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(stringResource(difficulty.titleResource), style = MaterialTheme.typography.titleMedium)
            Text(
                text = stringResource(difficulty.descriptionResource),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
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
