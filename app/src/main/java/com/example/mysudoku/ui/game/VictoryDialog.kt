package com.example.mysudoku.ui.game

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.mysudoku.R
import com.example.mysudoku.domain.Achievement
import com.example.mysudoku.domain.GameSession
import com.example.mysudoku.ui.components.durationLabel
import com.example.mysudoku.ui.components.title
import com.example.mysudoku.ui.components.titleResource

@Composable
internal fun VictoryDialog(
    game: GameSession,
    visible: Boolean,
    playCelebration: Boolean,
    onNewGame: () -> Unit,
    onHome: () -> Unit,
    onStopSound: (() -> Unit)?,
) {
    val victory = checkNotNull(game.victory)
    val hasAchievements = victory.unlocked.isNotEmpty()
    val duration = when {
        victory.newRecord && hasAchievements -> 1_460
        hasAchievements -> 1_260
        victory.newRecord -> 1_140
        else -> 550
    }
    var started by rememberSaveable(game.id) { mutableStateOf(false) }
    val animation = remember(game.id) { Animatable(if (playCelebration && !started) 0f else 1f) }
    LaunchedEffect(game.id) {
        if (playCelebration && !started) {
            started = true
            animation.animateTo(1f, tween(durationMillis = duration, easing = LinearEasing))
        }
    }

    if (!visible) return

    val recordColors = victoryRecordColors()
    val progress = { animation.value }
    Dialog(onDismissRequest = onHome) {
        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.weight(1f, fill = false).fillMaxWidth().verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp).padding(top = 12.dp, bottom = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(Modifier.fillMaxWidth()) {
                        VictoryHero(game.id, victory.newRecord, hasAchievements, recordColors, progress)
                        if (onStopSound != null) StopSoundButton(onStopSound, Modifier.align(Alignment.TopEnd))
                    }
                    Text(
                        text = stringResource(R.string.victory_title),
                        modifier = Modifier.semantics { heading() },
                        style = MaterialTheme.typography.headlineSmall,
                        textAlign = TextAlign.Center,
                    )
                    val difficulty = stringResource(game.puzzle.difficulty.titleResource)
                    val time = durationLabel(game.elapsedMillis)
                    if (victory.newRecord) {
                        RecordCard(difficulty, time, recordColors, progress)
                    } else {
                        Text(
                            text = stringResource(R.string.victory_summary, difficulty, time),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyLarge,
                            textAlign = TextAlign.Center,
                        )
                    }
                    if (hasAchievements) {
                        UnlockedAchievements(victory.unlocked, progress)
                    }
                }
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Button(onClick = onNewGame, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.new_grid))
                    }
                    TextButton(onClick = onHome, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.home))
                    }
                }
            }
        }
    }
}

@Composable
private fun RecordCard(difficulty: String, time: String, colors: RecordColors, progress: () -> Float) {
    Surface(
        modifier = Modifier.fillMaxWidth().reveal(progress, 0.13f, 0.46f),
        shape = MaterialTheme.shapes.large,
        color = colors.container,
        contentColor = colors.ink,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.new_record), style = MaterialTheme.typography.labelLarge)
                Text(difficulty, style = MaterialTheme.typography.bodyMedium)
            }
            Text(time, style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"), textAlign = TextAlign.End)
        }
    }
}

@Composable
private fun UnlockedAchievements(achievements: List<Achievement>, progress: () -> Float) {
    val colors = MaterialTheme.colorScheme
    Surface(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = colors.primaryContainer) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = pluralStringResource(R.plurals.victory_achievements, achievements.size, achievements.size),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
            )
            for ((index, achievement) in achievements.withIndex()) {
                val start = 0.34f + minOf(index, 5) * 0.06f
                Row(
                    modifier = Modifier.reveal(progress, start, start + 0.24f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(4.dp).background(colors.primary, CircleShape))
                    Text(achievement.title(), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

private fun Modifier.reveal(progress: () -> Float, start: Float, end: Float): Modifier = graphicsLayer {
    val fraction = FastOutSlowInEasing.transform(progress().phase(start, end))
    translationY = 6.dp.toPx() * (1f - fraction)
    alpha = 0.75f + fraction * 0.25f
}
