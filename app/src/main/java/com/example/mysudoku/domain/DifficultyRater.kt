package com.example.mysudoku.domain

internal object DifficultyRater {
    fun rate(grid: SudokuGrid, checkpoint: () -> Unit = {}): Difficulty? {
        val board = grid.toDigits()
        val candidates = IntArray(CELL_COUNT) { cell ->
            if (board[cell] != EMPTY_CELL) {
                0
            } else {
                var mask = ALL_DIGITS
                for (peer in peers[cell]) {
                    val digit = board[peer]
                    if (digit != EMPTY_CELL) mask = mask and digitBit(digit).inv()
                }
                mask
            }
        }
        val logic = Logic(board, candidates)
        var hardest = Difficulty.EASY
        while (EMPTY_CELL in board) {
            checkpoint()
            if (board.indices.any { board[it] == EMPTY_CELL && candidates[it] == 0 }) return null
            when {
                logic.placeNakedSingle() -> Unit
                logic.placeHiddenSingle() -> hardest = maxOf(hardest, Difficulty.MEDIUM)
                logic.removePointingCandidates() || logic.removeNakedPair() -> hardest = Difficulty.HARD
                else -> return null
            }
        }
        return hardest.takeIf { SudokuGrid.fromDigits(board).isCompleteSolution() }
    }

    private class Logic(private val board: IntArray, private val candidates: IntArray) {
        fun placeNakedSingle(): Boolean {
            val cell = candidates.indexOfFirst { it.countOneBits() == 1 }
            if (cell == -1) return false
            place(cell, candidates[cell])
            return true
        }

        fun placeHiddenSingle(): Boolean {
            for (unit in units) {
                for (digit in 1..GRID_SIZE) {
                    val bit = digitBit(digit)
                    var onlyCell = -1
                    for (cell in unit) {
                        if (candidates[cell] and bit == 0) continue
                        if (onlyCell != -1) {
                            onlyCell = -1
                            break
                        }
                        onlyCell = cell
                    }
                    if (onlyCell != -1) {
                        place(onlyCell, bit)
                        return true
                    }
                }
            }
            return false
        }

        fun removePointingCandidates(): Boolean {
            for ((boxIndex, box) in boxes.withIndex()) {
                for (digit in 1..GRID_SIZE) {
                    val bit = digitBit(digit)
                    val matching = box.filter { candidates[it] and bit != 0 }
                    if (matching.size < 2) continue

                    val row = rowOf(matching.first())
                    if (matching.all { rowOf(it) == row } &&
                        removeFrom(rows[row], bit) { boxOf(it) != boxIndex }
                    ) return true

                    val column = columnOf(matching.first())
                    if (matching.all { columnOf(it) == column } &&
                        removeFrom(columns[column], bit) { boxOf(it) != boxIndex }
                    ) return true
                }
            }
            return false
        }

        fun removeNakedPair(): Boolean {
            for (unit in units) {
                for (cell in unit) {
                    val pair = candidates[cell]
                    if (pair.countOneBits() != 2 || unit.count { candidates[it] == pair } != 2) continue
                    if (removeFrom(unit, pair) { candidates[it] != pair }) return true
                }
            }
            return false
        }

        private fun place(cell: Int, bit: Int) {
            board[cell] = bit.countTrailingZeroBits() + 1
            candidates[cell] = 0
            removeFrom(peers[cell], bit) { true }
        }

        private inline fun removeFrom(unit: IntArray, digits: Int, canRemove: (Int) -> Boolean): Boolean {
            var changed = false
            for (cell in unit) {
                if (candidates[cell] and digits != 0 && canRemove(cell)) {
                    candidates[cell] = candidates[cell] and digits.inv()
                    changed = true
                }
            }
            return changed
        }
    }
}
