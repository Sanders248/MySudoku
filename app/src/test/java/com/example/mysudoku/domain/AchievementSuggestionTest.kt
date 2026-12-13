package com.example.mysudoku.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AchievementSuggestionTest {
    @Test
    fun keepsTheGoalForFiveMinutesThenAlternatesWithTheNextDifficulty() {
        val progress = PlayerProgress().record(Difficulty.EASY, 7_000, assisted = false, theme = BoardTheme.NUMBERS)
        val first = checkNotNull(progress.suggestAchievement(BoardTheme.NUMBERS, previous = null, nowMillis = 0))
        assertEquals(Achievement.ThemeWins(BoardTheme.CHESS, 1), first.achievement)
        assertEquals(first, progress.suggestAchievement(BoardTheme.NUMBERS, first, nowMillis = 299_999))

        val second = checkNotNull(progress.suggestAchievement(BoardTheme.NUMBERS, first, nowMillis = 300_000))
        assertEquals(Achievement.Time(Difficulty.MEDIUM, 15), second.achievement)

        val third = checkNotNull(progress.suggestAchievement(BoardTheme.NUMBERS, second, nowMillis = 600_000))
        assertEquals(Achievement.ThemeWins(BoardTheme.SPORTS, 1), third.achievement)
    }

    @Test
    fun replacesTheGoalAsSoonAsItIsEarned() {
        val first = PlayerProgress().suggestAchievement(BoardTheme.NUMBERS, previous = null, nowMillis = 0)
        val progress = PlayerProgress().record(Difficulty.EASY, 7_000, assisted = false, theme = BoardTheme.CHESS)
        val suggestion = progress.suggestAchievement(BoardTheme.CHESS, first, nowMillis = 500)
        assertEquals(Achievement.Time(Difficulty.MEDIUM, 15), suggestion?.achievement)
    }

    @Test
    fun suggestsTheLastRemainingGoalAndStopsWhenAllAreUnlocked() {
        val lastGoal = Achievement.Aid.TEN_WITHOUT_AIDS
        val progress = PlayerProgress(earned = Achievement.entries.toSet() - lastGoal)
        val suggestion = progress.suggestAchievement(BoardTheme.NUMBERS, previous = null, nowMillis = 0)
        assertEquals(lastGoal, suggestion?.achievement)
        assertEquals(Achievement.entries.size - 1, progress.unlockedAchievementCount)

        val complete = progress.copy(earned = progress.earned + lastGoal)
        assertNull(complete.suggestAchievement(BoardTheme.NUMBERS, suggestion, nowMillis = 100))
        assertEquals(Achievement.entries.size, complete.unlockedAchievementCount)
    }
}
