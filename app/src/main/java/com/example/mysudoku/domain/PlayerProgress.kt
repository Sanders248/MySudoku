package com.example.mysudoku.domain

internal enum class Achievement(val target: Int) {
    FIRST_GRID(1), TEN_GRIDS(10), ALL_LEVELS(Difficulty.entries.size),
}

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
) {
    val completed: Int get() = levels.values.sumOf { it.completed }

    operator fun get(difficulty: Difficulty): LevelStats = levels[difficulty] ?: LevelStats()

    fun amount(achievement: Achievement): Int {
        if (achievement in earned) return achievement.target
        return when (achievement) {
            Achievement.FIRST_GRID, Achievement.TEN_GRIDS -> completed
            Achievement.ALL_LEVELS -> levels.values.count { it.completed > 0 }
        }.coerceAtMost(achievement.target)
    }

    fun unlocked(achievement: Achievement): Boolean = amount(achievement) == achievement.target

    fun record(difficulty: Difficulty, durationMillis: Long): PlayerProgress {
        val updated = copy(levels = levels + (difficulty to get(difficulty).record(durationMillis)))
        return updated.copy(earned = Achievement.entries.filterTo(mutableSetOf(), updated::unlocked))
    }
}
