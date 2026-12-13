package com.example.mysudoku.domain

internal object DifficultyRater {
    fun rate(grid: SudokuGrid, checkpoint: () -> Unit = {}): Difficulty? {
        val logic = SudokuLogic(grid)
        var hardest = Difficulty.EASY
        while (!logic.isComplete) {
            checkpoint()
            val technique = logic.nextTechnique() ?: return null
            hardest = maxOf(hardest, technique.difficulty)
        }
        return hardest.takeIf { logic.grid().isCompleteSolution() }
    }
}
