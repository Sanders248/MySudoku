package com.example.mysudoku.domain

import java.util.concurrent.CancellationException
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class SudokuGeneratorTest {
    @Test
    fun generatesDistinctGridsWithOneSolutionAtEveryDifficulty() {
        checkGrids(budgetMillis = 1_100)
    }

    @Test
    fun fallbackPreservesUniquenessAndDifficulty() {
        checkGrids(budgetMillis = 0)
    }

    @Test
    fun propagatesCancellationDuringSearch() {
        var checkpoints = 0
        assertThrows(CancellationException::class.java) {
            SudokuGenerator(Random(34)).generate(Difficulty.HARD) {
                if (++checkpoints == 5) throw CancellationException()
            }
        }
    }

    @Test
    fun solverStopsAtTheSecondSolutionAndRejectsConflictingGivens() {
        assertEquals(2, SudokuSolver.countSolutions(SudokuGrid.Empty))
        val conflicting = SudokuGrid.Empty.withDigit(0, 4).withDigit(1, 4)
        assertEquals(0, SudokuSolver.countSolutions(conflicting))
    }

    private fun checkGrids(budgetMillis: Long) {
        for (difficulty in Difficulty.entries) {
            val generated = List(12) { seed ->
                SudokuGenerator(Random(seed), budgetMillis).generate(difficulty) {}
            }
            assertEquals(generated.size, generated.map { it.givens }.distinct().size)
            for (puzzle in generated) {
                assertTrue(puzzle.solution.isCompleteSolution())
                assertTrue(puzzle.givens.encoded.count { it == '0' } >= 35)
                assertEquals(1, SudokuSolver.countSolutions(puzzle.givens))
                assertEquals(difficulty, DifficultyRater.rate(puzzle.givens))
            }
        }
    }
}
