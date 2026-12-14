package com.example.mysudoku.domain

internal const val UNDO_LIMIT = 40

internal data class Move(val cell: Int, val previousDigit: Int, val previousNotes: Int = 0) {
    init {
        require(cell in 0 until CELL_COUNT && previousDigit in 0..GRID_SIZE)
        require(previousNotes in 0..ALL_DIGITS && (previousDigit == EMPTY_CELL || previousNotes == 0))
    }
}

internal data class Victory(val newRecord: Boolean, val unlocked: List<Achievement>)

internal data class GameAids(
    val highlightMatchingDigits: Boolean = false,
    val disableCompletedDigits: Boolean = false,
    val highlightRelatedCells: Boolean = true,
) {
    val anyEnabled: Boolean get() = highlightMatchingDigits || disableCompletedDigits || highlightRelatedCells
}

internal data class GameSession(
    val id: String,
    val puzzle: Puzzle,
    val board: SudokuGrid = puzzle.givens,
    val moves: List<Move> = emptyList(),
    val elapsedMillis: Long = 0,
    val victory: Victory? = null,
    val aids: GameAids = GameAids(),
    val notes: Map<Int, Int> = emptyMap(),
    val usedHint: Boolean = false,
    val finalStretchAnnounced: Boolean = false,
) {
    fun canEdit(cell: Int): Boolean =
        cell in 0 until CELL_COUNT && victory == null && puzzle.givens[cell] == EMPTY_CELL

    fun canEditNotes(cell: Int): Boolean = canEdit(cell) && board[cell] == EMPTY_CELL

    fun notesAt(cell: Int): Int = notes.getOrDefault(cell, 0)

    fun isIncorrect(cell: Int): Boolean = isIncorrect(cell, board[cell])

    fun isIncorrect(cell: Int, digit: Int): Boolean = digit != EMPTY_CELL && digit != puzzle.solution[cell]

    fun isDigitDisabled(digit: Int): Boolean =
        aids.disableCompletedDigits && digit in 1..GRID_SIZE &&
            (0 until CELL_COUNT).all { puzzle.solution[it] != digit || board[it] == digit }

    fun enterDigit(cell: Int, digit: Int): GameSession {
        if (!canEdit(cell) || digit !in 0..GRID_SIZE || board[cell] == digit) return this
        if (isDigitDisabled(digit)) return this
        return editCell(cell, digit, notes = 0)
    }

    fun enterNote(cell: Int, digit: Int): GameSession {
        if (!canEditNotes(cell) || digit !in 0..GRID_SIZE) return this
        val current = notesAt(cell)
        val updated = if (digit == EMPTY_CELL) {
            0
        } else {
            val bit = digitBit(digit)
            if (current and bit == 0 && isDigitDisabled(digit)) return this
            current xor bit
        }
        if (updated == current) return this
        return editCell(cell, EMPTY_CELL, notes = updated)
    }

    fun undo(): GameSession {
        val move = moves.lastOrNull() ?: return this
        if (!canEdit(move.cell)) return this
        return applyCell(move.cell, move.previousDigit, move.previousNotes, moves.dropLast(1))
    }

    private fun editCell(cell: Int, digit: Int, notes: Int): GameSession {
        val move = Move(cell, board[cell], notesAt(cell))
        return applyCell(cell, digit, notes, (moves + move).takeLast(UNDO_LIMIT))
    }

    private fun applyCell(cell: Int, digit: Int, mask: Int, history: List<Move>): GameSession = copy(
        board = if (board[cell] == digit) board else board.withDigit(cell, digit),
        notes = if (mask == 0) notes - cell else notes + (cell to mask),
        moves = history,
    )
}
