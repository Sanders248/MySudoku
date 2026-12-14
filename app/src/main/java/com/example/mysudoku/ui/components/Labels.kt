package com.example.mysudoku.ui.components

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.example.mysudoku.R
import com.example.mysudoku.domain.Achievement
import com.example.mysudoku.domain.BoardTheme
import com.example.mysudoku.domain.Difficulty

@get:StringRes
internal val Difficulty.titleResource: Int get() = when (this) {
    Difficulty.EASY -> R.string.difficulty_easy
    Difficulty.MEDIUM -> R.string.difficulty_medium
    Difficulty.ADVANCED -> R.string.difficulty_advanced
    Difficulty.HARD -> R.string.difficulty_hard
    Difficulty.EXPERT -> R.string.difficulty_expert
}

@get:StringRes
internal val Difficulty.descriptionResource: Int get() = when (this) {
    Difficulty.EASY -> R.string.difficulty_easy_description
    Difficulty.MEDIUM -> R.string.difficulty_medium_description
    Difficulty.ADVANCED -> R.string.difficulty_advanced_description
    Difficulty.HARD -> R.string.difficulty_hard_description
    Difficulty.EXPERT -> R.string.difficulty_expert_description
}

@get:StringRes
internal val BoardTheme.titleResource: Int get() = when (this) {
    BoardTheme.NUMBERS -> R.string.board_theme_numbers
    BoardTheme.CHESS -> R.string.board_theme_chess
    BoardTheme.SPORTS -> R.string.board_theme_sports
    BoardTheme.FLAGS -> R.string.board_theme_flags
    BoardTheme.SHAPES -> R.string.board_theme_shapes
    BoardTheme.COLORS -> R.string.board_theme_colors
    BoardTheme.SOLAR_SYSTEM -> R.string.board_theme_solar_system
    BoardTheme.FRUITS -> R.string.board_theme_fruits
    BoardTheme.INSTRUMENTS -> R.string.board_theme_instruments
    BoardTheme.HARLEY -> R.string.board_theme_harley
}

@get:StringRes
internal val Achievement.Milestone.titleResource: Int get() = when (this) {
    Achievement.Milestone.FIRST_GRID -> R.string.first_grid
    Achievement.Milestone.TEN_GRIDS -> R.string.ten_grids
    Achievement.Milestone.ALL_LEVELS -> R.string.all_levels
}

@get:StringRes
internal val Achievement.Milestone.descriptionResource: Int get() = when (this) {
    Achievement.Milestone.FIRST_GRID -> R.string.first_grid_description
    Achievement.Milestone.TEN_GRIDS -> R.string.ten_grids_description
    Achievement.Milestone.ALL_LEVELS -> R.string.all_levels_description
}

@Composable
internal fun Achievement.title(): String = when (this) {
    is Achievement.Milestone -> stringResource(titleResource)
    is Achievement.Time -> stringResource(R.string.timed_achievement_title, stringResource(difficulty.titleResource), minutes)
    is Achievement.Aid -> pluralStringResource(
        if (assisted) R.plurals.wins_with_aids else R.plurals.wins_without_aids,
        target,
        target,
    )
    is Achievement.ThemeWins -> stringResource(
        R.string.themed_achievement_title,
        stringResource(theme.titleResource),
        pluralStringResource(R.plurals.win_goal, target, target),
    )
}

@Composable
internal fun durationLabel(millis: Long, spoken: Boolean = false): String {
    val totalSeconds = millis / 1_000
    val hours = totalSeconds / 3_600
    val minutes = totalSeconds / 60 % 60
    val seconds = totalSeconds % 60
    return if (spoken) {
        when {
            hours > 0 -> stringResource(R.string.time_hours_accessibility, hours, minutes, seconds)
            minutes > 0 -> stringResource(R.string.time_minutes_accessibility, minutes, seconds)
            else -> stringResource(R.string.time_seconds_accessibility, seconds)
        }
    } else if (hours > 0) {
        stringResource(R.string.time_hours, hours, minutes, seconds)
    } else {
        stringResource(R.string.time_minutes, minutes, seconds)
    }
}
