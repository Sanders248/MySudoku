package com.example.mysudoku.domain

internal const val UNDO_LIMIT = 40

internal data class Move(val cell: Int, val previousDigit: Int) {
    init {
        require(cell in 0 until CELL_COUNT && previousDigit in 0..GRID_SIZE)
    }
}

internal data class Victory(val newRecord: Boolean, val unlocked: List<Achievement>)

internal data class GameSession(
    val id: String,
    val puzzle: Puzzle,
    val board: SudokuGrid = puzzle.givens,
    val moves: List<Move> = emptyList(),
    val elapsedMillis: Long = 0,
    val victory: Victory? = null,
) {
    fun canEdit(cell: Int): Boolean =
        cell in 0 until CELL_COUNT && victory == null && puzzle.givens[cell] == EMPTY_CELL

    fun isIncorrect(cell: Int): Boolean = board[cell] != EMPTY_CELL && board[cell] != puzzle.solution[cell]

    fun enterDigit(cell: Int, digit: Int): GameSession {
        if (!canEdit(cell) || digit !in 0..GRID_SIZE || board[cell] == digit) return this
        val move = Move(cell, previousDigit = board[cell])
        return copy(board = board.withDigit(cell, digit), moves = (moves + move).takeLast(UNDO_LIMIT))
    }

    fun undo(): GameSession {
        val move = moves.lastOrNull() ?: return this
        if (!canEdit(move.cell)) return this
        return copy(board = board.withDigit(move.cell, move.previousDigit), moves = moves.dropLast(1))
    }
}
