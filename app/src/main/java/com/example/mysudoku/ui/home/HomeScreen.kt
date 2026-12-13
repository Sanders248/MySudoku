package com.example.mysudoku.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.mysudoku.R
import com.example.mysudoku.domain.Achievement
import com.example.mysudoku.domain.GameSession
import com.example.mysudoku.domain.PlayerProgress
import com.example.mysudoku.ui.components.AchievementCounter
import com.example.mysudoku.ui.components.descriptionResource
import com.example.mysudoku.ui.components.durationLabel
import com.example.mysudoku.ui.components.title
import com.example.mysudoku.ui.components.titleResource

@Composable
internal fun HomeScreen(
    game: GameSession?,
    progress: PlayerProgress,
    suggestion: Achievement?,
    onResumeGame: () -> Unit,
    onNewGame: () -> Unit,
    onTrySuggestion: (Achievement) -> Unit,
    onProgress: () -> Unit,
    onAchievements: () -> Unit,
    onThemes: () -> Unit,
) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier.widthIn(max = 450.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    GridEmblem(Modifier.size(56.dp))
                    Text(
                        text = stringResource(R.string.app_name),
                        modifier = Modifier.semantics { heading() },
                        style = MaterialTheme.typography.headlineSmall,
                    )
                }
            }
            if (game != null && game.victory == null) {
                ResumeCard(game, onResumeGame)
                OutlinedButton(onClick = onNewGame, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                    Text(stringResource(R.string.new_grid))
                }
            } else {
                Button(onClick = onNewGame, modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp)) {
                    Text(stringResource(R.string.new_grid))
                }
            }
            HomeAchievements(progress, suggestion, onAchievements, onTrySuggestion)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onProgress, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.progress))
                }
                TextButton(onClick = onThemes, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.themes))
                }
            }
        }
    }
}

@Composable
private fun HomeAchievements(
    progress: PlayerProgress,
    suggestion: Achievement?,
    onAchievements: () -> Unit,
    onTrySuggestion: (Achievement) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val viewAchievements = stringResource(R.string.view_achievements)
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge, color = colors.surface) {
        Column(Modifier.padding(4.dp)) {
            AchievementCounter(
                progress = progress,
                modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large)
                    .clickable(onClickLabel = viewAchievements, role = Role.Button, onClick = onAchievements)
                    .heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 10.dp),
            )
            if (suggestion != null) {
                HorizontalDivider(Modifier.padding(horizontal = 12.dp), color = colors.outlineVariant)
                Column(
                    modifier = Modifier.padding(start = 12.dp, top = 10.dp, end = 12.dp, bottom = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.suggested_achievement),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.onSurfaceVariant,
                    )
                    Text(suggestion.title(), style = MaterialTheme.typography.titleMedium)
                    if (suggestion is Achievement.Milestone) {
                        Text(
                            text = stringResource(suggestion.descriptionResource),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                        )
                    }
                    val action = when (suggestion) {
                        is Achievement.ThemeWins -> R.string.try_suggested_theme
                        is Achievement.Time -> R.string.try_suggested_difficulty
                        else -> null
                    }
                    if (action != null) {
                        TextButton(
                            onClick = { onTrySuggestion(suggestion) },
                            modifier = Modifier.heightIn(min = 48.dp),
                            contentPadding = PaddingValues(horizontal = 0.dp),
                        ) { Text(stringResource(action)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ResumeCard(game: GameSession, onResumeGame: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.current_game), style = MaterialTheme.typography.titleMedium)
                Text(durationLabel(game.elapsedMillis), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                text = stringResource(game.puzzle.difficulty.titleResource),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FilledTonalButton(onClick = onResumeGame, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(stringResource(R.string.resume_game))
            }
        }
    }
}

@Composable
private fun GridEmblem(modifier: Modifier = Modifier) {
    val line = MaterialTheme.colorScheme.onPrimaryContainer
    val fill = MaterialTheme.colorScheme.primary
    Canvas(modifier) {
        val step = size.width / 3
        val inset = size.width * 0.049f
        val stroke = size.width * 0.016f
        val filledCells = setOf(0, 4, 5, 7)
        for (index in 0..8) {
            val topLeft = Offset(step * (index % 3) + inset, step * (index / 3) + inset)
            val cellSize = Size(step - inset * 2, step - inset * 2)
            val corners = CornerRadius(inset * 0.75f)
            if (index in filledCells) drawRoundRect(fill, topLeft, cellSize, corners)
            else drawRoundRect(line.copy(alpha = 0.48f), topLeft, cellSize, corners, style = Stroke(stroke))
        }
    }
}
