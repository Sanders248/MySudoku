package com.example.mysudoku.domain

internal const val GRID_SIZE = 9
internal const val BOX_SIZE = 3
internal const val CELL_COUNT = GRID_SIZE * GRID_SIZE
internal const val EMPTY_CELL = 0
internal const val ALL_DIGITS = 0b111111111

internal enum class Difficulty { EASY, MEDIUM, ADVANCED, HARD, EXPERT }

/** An immutable, row-major grid. Zero denotes an empty cell. */
@JvmInline
internal value class SudokuGrid private constructor(val encoded: String) {
    operator fun get(cell: Int): Int = encoded[cell] - '0'

    fun withDigit(cell: Int, digit: Int): SudokuGrid {
        require(digit in 0..GRID_SIZE)
        return SudokuGrid(StringBuilder(encoded).apply { setCharAt(cell, '0' + digit) }.toString())
    }

    fun toDigits(): IntArray = IntArray(CELL_COUNT) { get(it) }

    fun isCompleteSolution(): Boolean = units.all { unit ->
        var digits = 0
        for (cell in unit) {
            val digit = get(cell)
            if (digit == EMPTY_CELL) return false
            digits = digits or digitBit(digit)
        }
        digits == ALL_DIGITS
    }

    companion object {
        val Empty = SudokuGrid("0".repeat(CELL_COUNT))

        fun parse(encoded: String): SudokuGrid {
            require(encoded.length == CELL_COUNT && encoded.all { it in '0'..'9' })
            return SudokuGrid(encoded)
        }

        fun fromDigits(digits: IntArray): SudokuGrid = parse(buildString(CELL_COUNT) {
            for (digit in digits) append('0' + digit)
        })
    }
}

internal data class Puzzle(
    val difficulty: Difficulty,
    val givens: SudokuGrid,
    val solution: SudokuGrid,
) {
    init {
        require(solution.isCompleteSolution())
        require((0 until CELL_COUNT).all { givens[it] == EMPTY_CELL || givens[it] == solution[it] })
    }
}

internal fun rowOf(cell: Int): Int = cell / GRID_SIZE
internal fun columnOf(cell: Int): Int = cell % GRID_SIZE
internal fun boxOf(cell: Int): Int = rowOf(cell) / BOX_SIZE * BOX_SIZE + columnOf(cell) / BOX_SIZE
internal fun digitBit(digit: Int): Int = 1 shl (digit - 1)
internal fun digitsIn(mask: Int): List<Int> = (1..GRID_SIZE).filter { mask and digitBit(it) != 0 }

internal val rows = List(GRID_SIZE) { row -> IntArray(GRID_SIZE) { row * GRID_SIZE + it } }
internal val columns = List(GRID_SIZE) { column -> IntArray(GRID_SIZE) { it * GRID_SIZE + column } }
internal val boxes = List(GRID_SIZE) { box ->
    IntArray(GRID_SIZE) { offset ->
        val row = box / BOX_SIZE * BOX_SIZE + offset / BOX_SIZE
        val column = box % BOX_SIZE * BOX_SIZE + offset % BOX_SIZE
        row * GRID_SIZE + column
    }
}
internal val units = rows + columns + boxes
internal val peers = Array(CELL_COUNT) { cell ->
    (rows[rowOf(cell)] + columns[columnOf(cell)] + boxes[boxOf(cell)])
        .distinct().filter { it != cell }.toIntArray()
}
