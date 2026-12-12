package com.example.mysudoku.domain

import kotlin.random.Random

internal fun interface PuzzleGenerator {
    fun generate(difficulty: Difficulty, checkCancelled: () -> Unit): Puzzle
}

internal class SudokuGenerator(
    private val random: Random = Random.Default,
    private val budgetMillis: Long = 1_100,
) : PuzzleGenerator {
    override fun generate(difficulty: Difficulty, checkCancelled: () -> Unit): Puzzle {
        val start = System.nanoTime()
        val checkpoint = {
            checkCancelled()
            if ((System.nanoTime() - start) / 1_000_000 >= budgetMillis) throw SearchDeadline()
        }
        try {
            while (true) {
                val solution = SudokuSolver.randomSolution(random, checkpoint)
                val givens = carve(solution, difficulty, checkpoint)
                if (givens != null) return Puzzle(difficulty, givens, solution)
            }
        } catch (_: SearchDeadline) {
            return FallbackPuzzles.generate(difficulty, random, checkCancelled)
        }
    }

    private fun carve(solution: SudokuGrid, difficulty: Difficulty, checkpoint: () -> Unit): SudokuGrid? {
        var givens = solution
        var removed = 0
        val minimumEmptyCells = random.nextInt(35, 44)
        for (cell in (0 until CELL_COUNT).shuffled(random)) {
            checkpoint()
            val candidate = givens.withDigit(cell, EMPTY_CELL)
            if (SudokuSolver.countSolutions(candidate, checkpoint) != 1) continue
            givens = candidate
            removed++
            if (removed >= minimumEmptyCells && DifficultyRater.rate(givens, checkpoint) == difficulty) {
                return givens
            }
        }
        return null
    }

    private class SearchDeadline : RuntimeException(null, null, false, false)
}
