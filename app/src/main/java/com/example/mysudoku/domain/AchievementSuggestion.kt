package com.example.mysudoku.domain

private const val SUGGESTION_INTERVAL_MILLIS = 5 * 60_000L

internal data class AchievementSuggestion(
    val achievement: Achievement,
    val shownAtMillis: Long,
    val lastTheme: BoardTheme?,
)

internal fun PlayerProgress.suggestAchievement(
    activeTheme: BoardTheme,
    previous: AchievementSuggestion?,
    nowMillis: Long,
): AchievementSuggestion? {
    val previousGoal = previous?.achievement
    if (previous != null && !unlocked(previous.achievement) &&
        nowMillis - previous.shownAtMillis in 0 until SUGGESTION_INTERVAL_MILLIS
    ) return previous

    val theme = nextThemeGoal(activeTheme, previous?.lastTheme)
    val time = nextTimeGoal(previousGoal)
    val preferred = if (previousGoal is Achievement.ThemeWins) listOf(time, theme) else listOf(theme, time)
    val goal = preferred.filterNotNull().firstOrNull { it != previousGoal }
        ?: Achievement.entries.firstOrNull { it != previousGoal && !unlocked(it) }
        ?: previousGoal?.takeUnless(::unlocked)
        ?: return null

    return AchievementSuggestion(
        achievement = goal,
        shownAtMillis = nowMillis,
        lastTheme = (goal as? Achievement.ThemeWins)?.theme ?: previous?.lastTheme,
    )
}

private fun PlayerProgress.nextThemeGoal(activeTheme: BoardTheme, lastTheme: BoardTheme?): Achievement.ThemeWins? {
    val remaining = BoardTheme.entries.mapNotNull { theme -> Achievement.winsFor(theme).firstOrNull { !unlocked(it) } }
    val discoveries = remaining.filter { it.target == 1 && it.theme != activeTheme && it.theme != BoardTheme.NUMBERS }
    val choices = discoveries.ifEmpty { remaining }
    val lastIndex = choices.indexOfFirst { it.theme == lastTheme }
    return choices.getOrNull(lastIndex + 1) ?: choices.firstOrNull()
}

private fun PlayerProgress.nextTimeGoal(excluded: Achievement?): Achievement.Time? {
    val hardestSolved = Difficulty.entries.indexOfLast { get(it).completed > 0 }
    // Include the next level and the levels the player has already reached.
    return Difficulty.entries.take(hardestSolved + 2).asReversed().firstNotNullOfOrNull { difficulty ->
        Achievement.timesFor(difficulty).firstOrNull { !unlocked(it) }?.takeUnless { it == excluded }
    }
}
