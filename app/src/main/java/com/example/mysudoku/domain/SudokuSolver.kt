package com.example.mysudoku.domain

import kotlin.random.Random

internal object SudokuSolver {
    fun countSolutions(grid: SudokuGrid, checkpoint: () -> Unit = {}): Int =
        Search(grid, checkpoint).count(limit = 2)

    fun randomSolution(random: Random, checkpoint: () -> Unit): SudokuGrid {
        val search = Search(SudokuGrid.Empty, checkpoint, random)
        check(search.count(limit = 1) == 1)
        return checkNotNull(search.firstSolution)
    }

    private class Search(
        grid: SudokuGrid,
        private val checkpoint: () -> Unit,
        private val random: Random? = null,
    ) {
        private val board = grid.toDigits()
        private val rowMasks = IntArray(GRID_SIZE)
        private val columnMasks = IntArray(GRID_SIZE)
        private val boxMasks = IntArray(GRID_SIZE)
        var firstSolution: SudokuGrid? = null
            private set

        fun count(limit: Int): Int {
            for (cell in board.indices) {
                val digit = board[cell]
                if (digit == EMPTY_CELL) continue
                val bit = digitBit(digit)
                if (candidates(cell) and bit == 0) return 0
                toggle(cell, bit)
            }
            return search(limit)
        }

        private fun search(limit: Int): Int {
            checkpoint()
            var nextCell = -1
            var nextCandidates = 0
            var fewestCandidates = GRID_SIZE + 1
            for (cell in board.indices) {
                if (board[cell] != EMPTY_CELL) continue
                val available = candidates(cell)
                val candidateCount = available.countOneBits()
                if (candidateCount == 0) return 0
                if (candidateCount < fewestCandidates) {
                    nextCell = cell
                    nextCandidates = available
                    fewestCandidates = candidateCount
                    if (candidateCount == 1) break
                }
            }
            if (nextCell == -1) {
                if (random != null) firstSolution = SudokuGrid.fromDigits(board)
                return 1
            }

            var count = 0
            var remaining = nextCandidates
            while (remaining != 0 && count < limit) {
                val bit = pickCandidate(remaining)
                remaining = remaining xor bit
                board[nextCell] = bit.countTrailingZeroBits() + 1
                toggle(nextCell, bit)
                count += search(limit - count)
                toggle(nextCell, bit)
                board[nextCell] = EMPTY_CELL
            }
            return count
        }

        private fun candidates(cell: Int): Int =
            ALL_DIGITS and (rowMasks[rowOf(cell)] or columnMasks[columnOf(cell)] or boxMasks[boxOf(cell)]).inv()

        private fun toggle(cell: Int, bit: Int) {
            rowMasks[rowOf(cell)] = rowMasks[rowOf(cell)] xor bit
            columnMasks[columnOf(cell)] = columnMasks[columnOf(cell)] xor bit
            boxMasks[boxOf(cell)] = boxMasks[boxOf(cell)] xor bit
        }

        private fun pickCandidate(candidates: Int): Int {
            val offset = random?.nextInt(candidates.countOneBits()) ?: 0
            var remaining = candidates
            repeat(offset) { remaining = remaining and (remaining - 1) }
            return remaining.takeLowestOneBit()
        }
    }
}
