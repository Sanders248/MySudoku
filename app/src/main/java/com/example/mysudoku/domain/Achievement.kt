package com.example.mysudoku.domain

internal sealed interface Achievement {
    val id: String
    val target: Int

    enum class Milestone(override val target: Int) : Achievement {
        FIRST_GRID(1), TEN_GRIDS(10), ALL_LEVELS(Difficulty.entries.size);

        override val id: String get() = name
    }

    data class Time(val difficulty: Difficulty, val minutes: Int) : Achievement {
        override val id: String get() = "TIME_${difficulty.name}_$minutes"
        override val target: Int get() = 1
        val thresholdMillis: Long get() = minutes * 60_000L
    }

    enum class Aid(override val target: Int, val assisted: Boolean) : Achievement {
        FIRST_WITH_AIDS(1, assisted = true), TEN_WITH_AIDS(10, assisted = true),
        FIRST_WITHOUT_AIDS(1, assisted = false), TEN_WITHOUT_AIDS(10, assisted = false);

        override val id: String get() = name
    }

    data class ThemeWins(val theme: BoardTheme, override val target: Int) : Achievement {
        override val id: String get() = "THEME_${theme.name}_$target"
    }

    companion object {
        private val timeGoals = listOf(15, 10, 5)
        private val themeGoals = listOf(1, 5, 10)
        fun timesFor(difficulty: Difficulty): List<Time> = timeGoals.map { Time(difficulty, it) }
        fun winsFor(theme: BoardTheme): List<ThemeWins> = themeGoals.map { ThemeWins(theme, it) }

        val entries: List<Achievement> by lazy {
            Milestone.entries + Difficulty.entries.flatMap(::timesFor) + Aid.entries + BoardTheme.entries.flatMap(::winsFor)
        }
        private val byId by lazy { entries.associateBy(Achievement::id) }

        fun fromId(id: String): Achievement = requireNotNull(byId[id]) { "Unknown achievement: $id" }
    }
}
