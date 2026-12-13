package com.example.mysudoku.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AchievementTest {
    @Test
    fun timeGoalsUseStrictThresholdsForEachDifficulty() {
        for (difficulty in Difficulty.entries) {
            for (goal in Achievement.timesFor(difficulty)) {
                val atLimit = PlayerProgress().record(
                    difficulty, goal.thresholdMillis, assisted = false, theme = BoardTheme.NUMBERS,
                )
                assertFalse(atLimit.unlocked(goal))
                val belowLimit = atLimit.record(
                    difficulty, goal.thresholdMillis - 1, assisted = false, theme = BoardTheme.NUMBERS,
                )
                assertTrue(belowLimit.unlocked(goal))
                for (other in Difficulty.entries.filter { it != difficulty }) {
                    assertFalse(belowLimit.unlocked(goal.copy(difficulty = other)))
                }
            }
        }
    }

    @Test
    fun aidMilestonesCountEachKindOfVictoryIndependently() {
        var progress = PlayerProgress()
        repeat(9) { progress = progress.record(Difficulty.EASY, 1_000_000, assisted = true, theme = BoardTheme.NUMBERS) }
        assertTrue(progress.unlocked(Achievement.Aid.FIRST_WITH_AIDS))
        assertEquals(9, progress.amount(Achievement.Aid.TEN_WITH_AIDS))
        assertFalse(progress.unlocked(Achievement.Aid.FIRST_WITHOUT_AIDS))

        repeat(10) { progress = progress.record(Difficulty.MEDIUM, 1_000_000, assisted = false, theme = BoardTheme.NUMBERS) }
        assertTrue(progress.unlocked(Achievement.Aid.FIRST_WITHOUT_AIDS))
        assertTrue(progress.unlocked(Achievement.Aid.TEN_WITHOUT_AIDS))
        assertFalse(progress.unlocked(Achievement.Aid.TEN_WITH_AIDS))
        progress = progress.record(Difficulty.HARD, 1_000_000, assisted = true, theme = BoardTheme.NUMBERS)
        assertTrue(progress.unlocked(Achievement.Aid.TEN_WITH_AIDS))
    }

    @Test
    fun unlocksThemeGoalsAtOneFiveAndTenWinsForThatTheme() {
        val (first, fifth, tenth) = Achievement.winsFor(BoardTheme.CHESS)
        var progress = PlayerProgress()
        assertFalse(progress.unlocked(first))

        repeat(4) { progress = progress.record(Difficulty.EASY, 1_000_000, assisted = false, theme = BoardTheme.CHESS) }
        progress = progress.record(Difficulty.EASY, 1_000_000, assisted = false, theme = BoardTheme.FRUITS)
        assertTrue(progress.unlocked(first))
        assertEquals(4, progress.amount(fifth))
        assertFalse(progress.unlocked(fifth))

        progress = progress.record(Difficulty.MEDIUM, 1_000_000, assisted = true, theme = BoardTheme.CHESS)
        assertTrue(progress.unlocked(fifth))
        assertFalse(progress.unlocked(tenth))

        repeat(5) { progress = progress.record(Difficulty.HARD, 1_000_000, assisted = true, theme = BoardTheme.CHESS) }
        assertTrue(progress.unlocked(tenth))
        assertEquals(1, progress.wins(BoardTheme.FRUITS))
        assertEquals(tenth, Achievement.fromId(tenth.id))
    }
}
