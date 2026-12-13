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
                logic.removePointingCandidates() -> hardest = maxOf(hardest, Difficulty.ADVANCED)
                logic.removeNakedPair() || logic.removeHiddenPair() -> hardest = maxOf(hardest, Difficulty.HARD)
                logic.removeXWing() -> hardest = Difficulty.EXPERT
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

        fun removeHiddenPair(): Boolean {
            for (unit in units) {
                val positionsByDigit = IntArray(GRID_SIZE) { candidatePositions(unit, digitBit(it + 1)) }
                for (first in 0 until GRID_SIZE - 1) {
                    val positions = positionsByDigit[first]
                    if (positions.countOneBits() != 2) continue
                    for (second in first + 1 until GRID_SIZE) {
                        if (positionsByDigit[second] != positions) continue
                        val firstCell = unit[positions.countTrailingZeroBits()]
                        val secondCell = unit[(positions xor positions.takeLowestOneBit()).countTrailingZeroBits()]
                        val pair = digitBit(first + 1) or digitBit(second + 1)
                        if (candidates[firstCell] == pair && candidates[secondCell] == pair) continue
                        candidates[firstCell] = pair
                        candidates[secondCell] = pair
                        return true
                    }
                }
            }
            return false
        }

        fun removeXWing(): Boolean = removeXWing(rows, columns) || removeXWing(columns, rows)

        private fun removeXWing(baseUnits: List<IntArray>, crossingUnits: List<IntArray>): Boolean {
            for (digit in 1..GRID_SIZE) {
                val bit = digitBit(digit)
                val positionsByUnit = IntArray(GRID_SIZE) { candidatePositions(baseUnits[it], bit) }
                for (first in 0 until GRID_SIZE - 1) {
                    val positions = positionsByUnit[first]
                    if (positions.countOneBits() != 2) continue
                    for (second in first + 1 until GRID_SIZE) {
                        if (positionsByUnit[second] != positions) continue
                        // The digit occupies the two crossing units at the four corners of this rectangle.
                        var changed = false
                        for (crossing in 0 until GRID_SIZE) {
                            if (positions and (1 shl crossing) == 0) continue
                            val firstCorner = baseUnits[first][crossing]
                            val secondCorner = baseUnits[second][crossing]
                            if (removeFrom(crossingUnits[crossing], bit) { it != firstCorner && it != secondCorner }) {
                                changed = true
                            }
                        }
                        if (changed) return true
                    }
                }
            }
            return false
        }

        private fun candidatePositions(unit: IntArray, digit: Int): Int {
            var positions = 0
            for (offset in unit.indices) {
                if (candidates[unit[offset]] and digit != 0) positions = positions or (1 shl offset)
            }
            return positions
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
