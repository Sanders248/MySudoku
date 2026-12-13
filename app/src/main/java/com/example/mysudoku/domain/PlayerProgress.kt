package com.example.mysudoku.domain

internal data class LevelStats(
    val completed: Int = 0,
    val totalMillis: Long = 0,
    val bestMillis: Long? = null,
) {
    val averageMillis: Long? get() = if (completed > 0) totalMillis / completed else null

    fun record(durationMillis: Long): LevelStats = LevelStats(
        completed = completed + 1,
        totalMillis = totalMillis + durationMillis,
        bestMillis = minOf(bestMillis ?: durationMillis, durationMillis),
    )
}

internal data class PlayerProgress(
    val levels: Map<Difficulty, LevelStats> = emptyMap(),
    val earned: Set<Achievement> = emptySet(),
    val winsWithAids: Int = 0,
    val winsWithoutAids: Int = 0,
    val winsByTheme: Map<BoardTheme, Int> = emptyMap(),
) {
    val completed: Int get() = levels.values.sumOf { it.completed }
    val unlockedAchievementCount: Int get() = Achievement.entries.count(::unlocked)

    operator fun get(difficulty: Difficulty): LevelStats = levels[difficulty] ?: LevelStats()

    fun wins(theme: BoardTheme): Int = winsByTheme.getOrDefault(theme, 0)

    fun amount(achievement: Achievement): Int {
        if (achievement in earned) return achievement.target
        return when (achievement) {
            Achievement.Milestone.FIRST_GRID, Achievement.Milestone.TEN_GRIDS -> completed
            Achievement.Milestone.ALL_LEVELS -> levels.values.count { it.completed > 0 }
            is Achievement.Time -> {
                val best = get(achievement.difficulty).bestMillis
                if (best != null && best < achievement.thresholdMillis) 1 else 0
            }
            is Achievement.Aid -> if (achievement.assisted) winsWithAids else winsWithoutAids
            is Achievement.ThemeWins -> wins(achievement.theme)
        }.coerceAtMost(achievement.target)
    }

    fun unlocked(achievement: Achievement): Boolean = amount(achievement) == achievement.target

    fun record(difficulty: Difficulty, durationMillis: Long, assisted: Boolean, theme: BoardTheme): PlayerProgress {
        val updated = copy(
            levels = levels + (difficulty to get(difficulty).record(durationMillis)),
            winsWithAids = winsWithAids + if (assisted) 1 else 0,
            winsWithoutAids = winsWithoutAids + if (assisted) 0 else 1,
            winsByTheme = winsByTheme + (theme to (wins(theme) + 1)),
        )
        return updated.copy(earned = Achievement.entries.filterTo(mutableSetOf(), updated::unlocked))
    }
}
