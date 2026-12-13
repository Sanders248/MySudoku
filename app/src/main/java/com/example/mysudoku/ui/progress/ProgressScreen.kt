package com.example.mysudoku.ui.progress

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.example.mysudoku.R
import com.example.mysudoku.domain.Achievement
import com.example.mysudoku.domain.BoardTheme
import com.example.mysudoku.domain.Difficulty
import com.example.mysudoku.domain.LevelStats
import com.example.mysudoku.domain.PlayerProgress
import com.example.mysudoku.ui.components.AchievementCounter
import com.example.mysudoku.ui.components.ScreenHeader
import com.example.mysudoku.ui.components.descriptionResource
import com.example.mysudoku.ui.components.durationLabel
import com.example.mysudoku.ui.components.titleResource

private enum class ProgressTab(val title: Int) {
    STATISTICS(R.string.statistics), ACHIEVEMENTS(R.string.achievements),
}

@Composable
internal fun ProgressScreen(progress: PlayerProgress, startOnAchievements: Boolean, onBack: () -> Unit) {
    var tab by rememberSaveable(startOnAchievements) {
        mutableStateOf(if (startOnAchievements) ProgressTab.ACHIEVEMENTS else ProgressTab.STATISTICS)
    }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(stringResource(R.string.progress), onBack)
        SecondaryTabRow(selectedTabIndex = tab.ordinal, containerColor = MaterialTheme.colorScheme.background) {
            for (choice in ProgressTab.entries) {
                Tab(selected = tab == choice, onClick = { tab = choice }, text = { Text(stringResource(choice.title)) })
            }
        }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            key(tab) {
                Column(
                    modifier = Modifier.widthIn(max = 540.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    when (tab) {
                        ProgressTab.STATISTICS -> {
                            CompletedCard(progress.completed)
                            SectionTitle(stringResource(R.string.progress_by_difficulty))
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Difficulty.entries.forEach { difficulty -> LevelCard(difficulty, progress[difficulty]) }
                            }
                        }
                        ProgressTab.ACHIEVEMENTS -> Achievements(progress)
                    }
                }
            }
        }
    }
}

@Composable
private fun Achievements(progress: PlayerProgress) {
    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surface) {
            AchievementCounter(progress, Modifier.padding(16.dp))
        }
        SectionTitle(stringResource(R.string.timed_achievements))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (difficulty in Difficulty.entries) {
                GoalGroup(stringResource(difficulty.titleResource)) {
                    for (achievement in Achievement.timesFor(difficulty)) {
                        GoalBadge(stringResource(R.string.timed_achievement_limit, achievement.minutes), progress.unlocked(achievement))
                    }
                }
            }
        }

        SectionTitle(stringResource(R.string.aid_achievements))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (assisted in listOf(true, false)) {
                val count = if (assisted) progress.winsWithAids else progress.winsWithoutAids
                GoalGroup(
                    title = pluralStringResource(
                        if (assisted) R.plurals.wins_with_aids else R.plurals.wins_without_aids,
                        count,
                        count,
                    ),
                ) {
                    for (achievement in Achievement.Aid.entries.filter { it.assisted == assisted }) {
                        GoalBadge(
                            label = pluralStringResource(R.plurals.win_goal, achievement.target, achievement.target),
                            unlocked = progress.unlocked(achievement),
                        )
                    }
                }
            }
        }

        ThemeAchievements(progress)

        SectionTitle(stringResource(R.string.milestone_achievements))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (achievement in Achievement.Milestone.entries) AchievementCard(achievement, progress.amount(achievement))
        }
    }
}

@Composable
private fun ThemeAchievements(progress: PlayerProgress) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(stringResource(R.string.theme_achievements))
        Text(
            text = stringResource(R.string.theme_achievements_rule),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        for (theme in BoardTheme.entries) {
            val wins = progress.wins(theme)
            GoalGroup(
                title = stringResource(theme.titleResource),
                modifier = Modifier.testTag("theme_wins_${theme.name}"),
                detail = completedGridCount(wins),
            ) {
                for (achievement in Achievement.winsFor(theme)) {
                    GoalBadge(
                        label = pluralStringResource(R.plurals.grid_goal, achievement.target, achievement.target),
                        unlocked = progress.unlocked(achievement),
                    )
                }
            }
        }
    }
}

@Composable
private fun GoalGroup(title: String, modifier: Modifier = Modifier, detail: String? = null, goals: @Composable () -> Unit) {
    Surface(modifier = modifier, shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                if (detail != null) {
                    Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                goals()
            }
        }
    }
}

@Composable
private fun GoalBadge(label: String, unlocked: Boolean) {
    val state = stringResource(if (unlocked) R.string.achievement_unlocked else R.string.achievement_locked)
    Surface(
        modifier = Modifier.semantics(mergeDescendants = true) { stateDescription = state },
        shape = MaterialTheme.shapes.small,
        color = if (unlocked) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(
            Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AchievementMark(unlocked, Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.labelMedium)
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
                text = completedGridCount(stats.completed),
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
private fun completedGridCount(completed: Int): String = if (completed == 0) {
    stringResource(R.string.no_completed_grids)
} else {
    pluralStringResource(R.plurals.completed_grid_count, completed, completed)
}

@Composable
private fun TimeStat(label: String, millis: Long, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(durationLabel(millis), style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"))
    }
}

@Composable
private fun AchievementCard(achievement: Achievement.Milestone, amount: Int) {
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
private fun AchievementMark(unlocked: Boolean, modifier: Modifier = Modifier) {
    val fill = MaterialTheme.colorScheme.primaryContainer
    val ink = MaterialTheme.colorScheme.onPrimaryContainer
    val outline = MaterialTheme.colorScheme.outline
    Canvas(modifier.size(28.dp)) {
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
