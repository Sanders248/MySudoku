package com.example.mysudoku.ui.progress

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.mysudoku.R
import com.example.mysudoku.domain.Achievement
import com.example.mysudoku.domain.Difficulty
import com.example.mysudoku.domain.LevelStats
import com.example.mysudoku.domain.PlayerProgress
import com.example.mysudoku.ui.components.ScreenHeader
import com.example.mysudoku.ui.components.descriptionResource
import com.example.mysudoku.ui.components.durationLabel
import com.example.mysudoku.ui.components.titleResource

@Composable
internal fun ProgressScreen(progress: PlayerProgress, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(stringResource(R.string.progress), onBack)
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier.widthIn(max = 540.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                CompletedCard(progress.completed)
                SectionTitle(stringResource(R.string.progress_by_difficulty))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Difficulty.entries.forEach { difficulty -> LevelCard(difficulty, progress[difficulty]) }
                }
                SectionTitle(stringResource(R.string.achievements))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Achievement.entries.forEach { achievement ->
                        AchievementCard(achievement, progress.amount(achievement))
                    }
                }
            }
        }
    }
}

@Composable
private fun CompletedCard(completed: Int) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.primaryContainer,
    ) {
        Column(Modifier.padding(20.dp)) {
            Text(completed.toString(), modifier = Modifier.testTag("total_wins"), style = MaterialTheme.typography.displaySmall)
            Text(stringResource(R.string.grids_completed), style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun LevelCard(difficulty: Difficulty, stats: LevelStats) {
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(difficulty.titleResource), style = MaterialTheme.typography.titleMedium)
            Text(
                text = if (stats.completed == 0) stringResource(R.string.no_completed_grids)
                else pluralStringResource(R.plurals.level_win_count, stats.completed, stats.completed),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
            val average = stats.averageMillis
            if (stats.bestMillis != null && average != null) {
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TimeStat(stringResource(R.string.best_time), stats.bestMillis, Modifier.weight(1f))
                    TimeStat(stringResource(R.string.average_time), average, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun TimeStat(label: String, millis: Long, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(durationLabel(millis), style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"))
    }
}

@Composable
private fun AchievementCard(achievement: Achievement, amount: Int) {
    val unlocked = amount == achievement.target
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AchievementMark(unlocked)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(achievement.titleResource), style = MaterialTheme.typography.titleMedium)
                Text(
                    text = stringResource(achievement.descriptionResource),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Text(
                text = if (unlocked) stringResource(R.string.achievement_unlocked)
                else stringResource(R.string.achievement_amount, amount, achievement.target),
                color = if (unlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

@Composable
private fun AchievementMark(unlocked: Boolean) {
    val fill = MaterialTheme.colorScheme.primaryContainer
    val ink = MaterialTheme.colorScheme.onPrimaryContainer
    val outline = MaterialTheme.colorScheme.outline
    Canvas(Modifier.size(28.dp)) {
        if (unlocked) {
            drawCircle(fill)
            val middle = Offset(size.width * 0.43f, size.height * 0.66f)
            val stroke = 1.7.dp.toPx()
            drawLine(ink, Offset(size.width * 0.26f, size.height * 0.49f), middle, stroke, StrokeCap.Round)
            drawLine(ink, middle, Offset(size.width * 0.74f, size.height * 0.35f), stroke, StrokeCap.Round)
        } else {
            drawCircle(outline, radius = size.minDimension * 0.34f, style = Stroke(1.3.dp.toPx()))
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
}
