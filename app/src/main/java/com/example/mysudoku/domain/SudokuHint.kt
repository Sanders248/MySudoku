package com.example.mysudoku.domain

internal enum class SudokuTechnique(val difficulty: Difficulty, val placesDigit: Boolean = false) {
    SINGLE_CANDIDATE(Difficulty.EASY, placesDigit = true),
    SINGLE_POSITION(Difficulty.MEDIUM, placesDigit = true),
    POINTING_CANDIDATES(Difficulty.ADVANCED),
    NAKED_PAIR(Difficulty.HARD),
    HIDDEN_PAIR(Difficulty.HARD),
    X_WING(Difficulty.EXPERT),
}

internal enum class UnitKind { ROW, COLUMN, BOX }

internal data class HintUnit(val kind: UnitKind, val index: Int)

internal data class SudokuDeduction(
    val technique: SudokuTechnique,
    val digitMask: Int,
    val sources: Set<Int>,
    val targets: Set<Int>,
    val unit: HintUnit?,
)

internal sealed interface SudokuHint {
    data class Steps(val deductions: List<SudokuDeduction>) : SudokuHint
    data class IncorrectEntry(val cell: Int) : SudokuHint
    data object Unavailable : SudokuHint
}

internal fun GameSession.findHint(): SudokuHint {
    val incorrect = (0 until CELL_COUNT).firstOrNull(::isIncorrect)
    if (incorrect != null) return SudokuHint.IncorrectEntry(incorrect)

    val deductions = SudokuLogic(board).stepsUntilPlacement()
    return if (deductions.isEmpty()) SudokuHint.Unavailable else SudokuHint.Steps(deductions)
}
