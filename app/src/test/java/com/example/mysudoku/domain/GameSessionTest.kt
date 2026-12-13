package com.example.mysudoku.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GameSessionTest {
    @Test
    fun notesToggleAndUndoRestoresTheWholeCell() {
        val solution = SudokuGrid.parse("534128796619475382782639154953267418271984635846351927165843279328796541497512863")
        val givens = solution.withDigit(0, EMPTY_CELL)
        val game = GameSession("test", Puzzle(Difficulty.EASY, givens, solution))
        val noted = game.enterNote(0, 3).enterNote(0, 5)
        assertEquals(listOf(3, 5), digitsIn(noted.notesAt(0)))
        assertEquals(listOf(5), digitsIn(noted.enterNote(0, 3).notesAt(0)))
        assertEquals(noted, noted.enterNote(1, 2))
        assertEquals(noted, noted.enterNote(0, EMPTY_CELL).undo())

        val filled = noted.enterDigit(0, 5)
        assertEquals(0, filled.notesAt(0))
        assertEquals(filled, filled.enterNote(0, 3))
        assertEquals(noted, filled.undo())
    }

    @Test
    fun completedDigitUsesCorrectPositionsAndBecomesAvailableAfterErasing() {
        val solution = SudokuGrid.parse("534128796619475382782639154953267418271984635846351927165843279328796541497512863")
        val givens = solution.withDigit(0, EMPTY_CELL).withDigit(1, EMPTY_CELL)
        val game = GameSession("test", Puzzle(Difficulty.EASY, givens, solution), aids = GameAids(disableCompletedDigits = true))

        assertTrue(game.isDigitDisabled(8))
        val incorrect = game.enterDigit(0, 3)
        assertEquals(9, incorrect.board.encoded.count { it == '3' })
        assertFalse(incorrect.isDigitDisabled(3))

        val completed = incorrect.enterDigit(0, 5)
        assertTrue(completed.isDigitDisabled(5))
        assertEquals(completed, completed.enterDigit(1, 5))
        assertEquals(5, completed.copy(aids = GameAids()).enterDigit(1, 5).board[1])
        val erased = completed.enterDigit(0, EMPTY_CELL)
        assertFalse(erased.isDigitDisabled(5))
        assertTrue(erased.undo().isDigitDisabled(5))
    }
}
