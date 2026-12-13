package com.example.mysudoku.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SudokuHintTest {
    @Test
    fun expertDeductionTraceReachesXWingAndPreservesTheSolution() {
        val givens = SudokuGrid.parse("007000080095301720100000903003008000000210000004000190300960074060140000009007000")
        val solution = SudokuGrid.parse("637429581495381726182576943513798462976214358824653197351962874768145239249837615")
        val logic = SudokuLogic(givens)
        val techniques = mutableSetOf<SudokuTechnique>()
        while (!logic.isComplete) {
            val steps = logic.stepsUntilPlacement()
            assertTrue(steps.isNotEmpty())
            for (step in steps) {
                techniques += step.technique
                assertTrue(step.targets.isNotEmpty())
                for (target in step.targets) {
                    val containsSolution = step.digitMask and digitBit(solution[target]) != 0
                    assertEquals(step.technique.placesDigit || step.technique == SudokuTechnique.HIDDEN_PAIR, containsSolution)
                }
                if (step.technique == SudokuTechnique.X_WING) {
                    assertEquals(4, step.sources.size)
                    assertEquals(2, step.sources.map(::rowOf).distinct().size)
                    assertEquals(2, step.sources.map(::columnOf).distinct().size)
                }
            }
            assertTrue(steps.last().technique.placesDigit)
        }
        assertEquals(solution, logic.grid())
        assertTrue(SudokuTechnique.X_WING in techniques)
    }

    @Test
    fun identifiesAnIncorrectEntryBeforeTryingToDeduceFromIt() {
        val solution = SudokuGrid.parse("534128796619475382782639154953267418271984635846351927165843279328796541497512863")
        val puzzle = Puzzle(Difficulty.EASY, solution.withDigit(0, EMPTY_CELL), solution)
        val game = GameSession("test", puzzle).enterDigit(0, 3)
        assertEquals(SudokuHint.IncorrectEntry(0), game.findHint())
    }
}
