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
                val atLimit = PlayerProgress().record(difficulty, goal.thresholdMillis, assisted = false)
                assertFalse(atLimit.unlocked(goal))
                val belowLimit = atLimit.record(difficulty, goal.thresholdMillis - 1, assisted = false)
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
        repeat(9) { progress = progress.record(Difficulty.EASY, 1_000_000, assisted = true) }
        assertTrue(progress.unlocked(Achievement.Aid.FIRST_WITH_AIDS))
        assertEquals(9, progress.amount(Achievement.Aid.TEN_WITH_AIDS))
        assertFalse(progress.unlocked(Achievement.Aid.FIRST_WITHOUT_AIDS))

        repeat(10) { progress = progress.record(Difficulty.MEDIUM, 1_000_000, assisted = false) }
        assertTrue(progress.unlocked(Achievement.Aid.FIRST_WITHOUT_AIDS))
        assertTrue(progress.unlocked(Achievement.Aid.TEN_WITHOUT_AIDS))
        assertFalse(progress.unlocked(Achievement.Aid.TEN_WITH_AIDS))
        assertTrue(progress.record(Difficulty.HARD, 1_000_000, assisted = true).unlocked(Achievement.Aid.TEN_WITH_AIDS))
    }
}
