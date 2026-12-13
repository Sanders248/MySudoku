package com.example.mysudoku.domain

/** Applies logical steps to a private copy of the grid and its candidate masks. */
internal class SudokuLogic(grid: SudokuGrid) {
    private val board = grid.toDigits()
    private val candidates = IntArray(CELL_COUNT) { cell ->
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

    val isComplete: Boolean get() = EMPTY_CELL !in board

    fun grid(): SudokuGrid = SudokuGrid.fromDigits(board)

    fun nextTechnique(): SudokuTechnique? = step(report = null)

    fun stepsUntilPlacement(): List<SudokuDeduction> = buildList {
        while (!isComplete) {
            val before = candidates.copyOf()
            var evidence: Evidence? = null
            val technique = step { evidence = it } ?: break
            val found = checkNotNull(evidence)
            val targets = found.placement?.let { setOf(it) }
                ?: candidates.indices.filterTo(mutableSetOf()) { candidates[it] != before[it] }
            add(SudokuDeduction(technique, found.digitMask, found.sources, targets, found.unit))
            if (technique.placesDigit) break
        }
    }

    private fun step(report: ((Evidence) -> Unit)?): SudokuTechnique? {
        if (board.indices.any { board[it] == EMPTY_CELL && candidates[it] == 0 }) return null
        return when {
            placeNakedSingle(report) -> SudokuTechnique.SINGLE_CANDIDATE
            placeHiddenSingle(report) -> SudokuTechnique.SINGLE_POSITION
            removePointingCandidates(report) -> SudokuTechnique.POINTING_CANDIDATES
            removeNakedPair(report) -> SudokuTechnique.NAKED_PAIR
            removeHiddenPair(report) -> SudokuTechnique.HIDDEN_PAIR
            removeXWing(rows, columns, UnitKind.ROW, report) ||
                removeXWing(columns, rows, UnitKind.COLUMN, report) -> SudokuTechnique.X_WING
            else -> null
        }
    }

    private fun placeNakedSingle(report: ((Evidence) -> Unit)?): Boolean {
        val cell = candidates.indexOfFirst { it.countOneBits() == 1 }
        if (cell == -1) return false
        val bit = candidates[cell]
        report?.invoke(
            Evidence(bit, peers[cell].filter { board[it] != EMPTY_CELL }.distinctBy { board[it] }.toSet(), placement = cell),
        )
        place(cell, bit)
        return true
    }

    private fun placeHiddenSingle(report: ((Evidence) -> Unit)?): Boolean {
        for ((unitIndex, unit) in units.withIndex()) {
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
                    report?.invoke(Evidence(bit, unit.toSet() - onlyCell, unitAt(unitIndex), placement = onlyCell))
                    place(onlyCell, bit)
                    return true
                }
            }
        }
        return false
    }

    private fun removePointingCandidates(report: ((Evidence) -> Unit)?): Boolean {
        for ((boxIndex, box) in boxes.withIndex()) {
            for (digit in 1..GRID_SIZE) {
                val bit = digitBit(digit)
                val matching = box.filter { candidates[it] and bit != 0 }
                if (matching.size < 2) continue

                val row = rowOf(matching.first())
                if (matching.all { rowOf(it) == row } &&
                    removeFrom(rows[row], bit) { boxOf(it) != boxIndex }
                ) {
                    report?.invoke(Evidence(bit, matching.toSet(), HintUnit(UnitKind.ROW, row)))
                    return true
                }

                val column = columnOf(matching.first())
                if (matching.all { columnOf(it) == column } &&
                    removeFrom(columns[column], bit) { boxOf(it) != boxIndex }
                ) {
                    report?.invoke(Evidence(bit, matching.toSet(), HintUnit(UnitKind.COLUMN, column)))
                    return true
                }
            }
        }
        return false
    }

    private fun removeNakedPair(report: ((Evidence) -> Unit)?): Boolean {
        for ((unitIndex, unit) in units.withIndex()) {
            for (cell in unit) {
                val pair = candidates[cell]
                if (pair.countOneBits() != 2 || unit.count { candidates[it] == pair } != 2) continue
                if (removeFrom(unit, pair) { candidates[it] != pair }) {
                    report?.invoke(Evidence(pair, unit.filterTo(mutableSetOf()) { candidates[it] == pair }, unitAt(unitIndex)))
                    return true
                }
            }
        }
        return false
    }

    private fun removeHiddenPair(report: ((Evidence) -> Unit)?): Boolean {
        for ((unitIndex, unit) in units.withIndex()) {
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
                    report?.invoke(Evidence(pair, setOf(firstCell, secondCell), unitAt(unitIndex)))
                    return true
                }
            }
        }
        return false
    }

    private fun removeXWing(
        baseUnits: List<IntArray>,
        crossingUnits: List<IntArray>,
        orientation: UnitKind,
        report: ((Evidence) -> Unit)?,
    ): Boolean {
        for (digit in 1..GRID_SIZE) {
            val bit = digitBit(digit)
            val positionsByUnit = IntArray(GRID_SIZE) { candidatePositions(baseUnits[it], bit) }
            for (first in 0 until GRID_SIZE - 1) {
                val positions = positionsByUnit[first]
                if (positions.countOneBits() != 2) continue
                for (second in first + 1 until GRID_SIZE) {
                    if (positionsByUnit[second] != positions) continue
                    var changed = false
                    for (crossing in 0 until GRID_SIZE) {
                        if (positions and (1 shl crossing) == 0) continue
                        val firstCorner = baseUnits[first][crossing]
                        val secondCorner = baseUnits[second][crossing]
                        if (removeFrom(crossingUnits[crossing], bit) { it != firstCorner && it != secondCorner }) {
                            changed = true
                        }
                    }
                    if (changed) {
                        report?.invoke(
                            Evidence(
                                bit,
                                buildSet {
                                    val firstCrossing = positions.countTrailingZeroBits()
                                    val secondCrossing = (positions xor positions.takeLowestOneBit()).countTrailingZeroBits()
                                    add(baseUnits[first][firstCrossing])
                                    add(baseUnits[first][secondCrossing])
                                    add(baseUnits[second][firstCrossing])
                                    add(baseUnits[second][secondCrossing])
                                },
                                HintUnit(orientation, first),
                            ),
                        )
                        return true
                    }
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

    private fun unitAt(index: Int): HintUnit = when {
        index < GRID_SIZE -> HintUnit(UnitKind.ROW, index)
        index < 2 * GRID_SIZE -> HintUnit(UnitKind.COLUMN, index - GRID_SIZE)
        else -> HintUnit(UnitKind.BOX, index - 2 * GRID_SIZE)
    }

    private data class Evidence(
        val digitMask: Int,
        val sources: Set<Int>,
        val unit: HintUnit? = null,
        val placement: Int? = null,
    )
}
