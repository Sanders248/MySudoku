package com.example.mysudoku.domain

import kotlin.random.Random

internal object FallbackPuzzles {
    fun generate(difficulty: Difficulty, random: Random, checkpoint: () -> Unit): Puzzle {
        val seed = seeds.getValue(difficulty).random(random)
        repeat(4) {
            checkpoint()
            val rowOrder = shuffledUnits(random)
            val columnOrder = shuffledUnits(random)
            val digits = listOf(EMPTY_CELL) + (1..GRID_SIZE).shuffled(random)
            val transpose = random.nextBoolean()

            fun transform(grid: SudokuGrid): SudokuGrid = SudokuGrid.fromDigits(IntArray(CELL_COUNT) { cell ->
                val row = rowOrder[rowOf(cell)]
                val column = columnOrder[columnOf(cell)]
                val original = if (transpose) column * GRID_SIZE + row else row * GRID_SIZE + column
                digits[grid[original]]
            })

            val givens = transform(seed.givens)
            if (DifficultyRater.rate(givens, checkpoint) == difficulty &&
                SudokuSolver.countSolutions(givens, checkpoint) == 1
            ) return Puzzle(difficulty, givens, transform(seed.solution))
        }
        return seed
    }

    private fun shuffledUnits(random: Random): List<Int> = (0 until BOX_SIZE).shuffled(random).flatMap { block ->
        (0 until BOX_SIZE).shuffled(random).map { block * BOX_SIZE + it }
    }

    private fun seed(difficulty: Difficulty, givens: String, solution: String) =
        Puzzle(difficulty, SudokuGrid.parse(givens), SudokuGrid.parse(solution))

    // Generated with SudokuGenerator. Permutations retain variety when the search reaches its deadline.
    private val seeds = mapOf(
        Difficulty.EASY to listOf(
            seed(
                Difficulty.EASY,
                "504128090610075000002009000950207008071004600800301920105043070300090501497500803",
                "534128796619475382782639154953267418271984635846351927165843279328796541497512863",
            ),
            seed(
                Difficulty.EASY,
                "175009200062700109893201000081524060004000870936078400300007506009002008040805092",
                "175689234462753189893241657781524963254936871936178425328497516519362748647815392",
            ),
            seed(
                Difficulty.EASY,
                "148025903706080040090600000075090006983016700600057009007060534004102000800004200",
                "148725963756983142392641857475298316983416725621357489217869534534172698869534271",
            ),
        ),
        Difficulty.MEDIUM to listOf(
            seed(
                Difficulty.MEDIUM,
                "500128090610075000002000000950007008071004600000301900105043070300090501097500803",
                "534128796619475382782639154953267418271984635846351927165843279328796541497512863",
            ),
            seed(
                Difficulty.MEDIUM,
                "175009200062000009893200000081520060004000870936078400300007506009002008040805092",
                "175689234462753189893241657781524963254936871936178425328497516519362748647815392",
            ),
            seed(
                Difficulty.MEDIUM,
                "519240006000000007078000040800174060000305000000900705104592070600010058030008420",
                "519247386462831597378659142853174269796325814241986735184592673627413958935768421",
            ),
        ),
        Difficulty.ADVANCED to listOf(
            seed(
                Difficulty.ADVANCED,
                "500028000600005000002000000950007008071004600000300900100000070300090501097000803",
                "534128796619475382782639154953267418271984635846351927165843279328796541497512863",
            ),
            seed(
                Difficulty.ADVANCED,
                "000120300104000090000800014980030000002080709300007005000000950000945087090700003",
                "859124376124673598736859214987536142562481739341297865478362951213945687695718423",
            ),
            seed(
                Difficulty.ADVANCED,
                "052000040000010000600700000000004035060850002000000400980000700140520689200090010",
                "352986147897412356614735298729164835461853972538279461985641723143527689276398514",
            ),
        ),
        Difficulty.HARD to listOf(
            seed(
                Difficulty.HARD,
                "800063005005000070200004090000086300000052000006300900002600109700020400038000020",
                "849763215315298674267514893174986352983452761526371948452637189791825436638149527",
            ),
            seed(
                Difficulty.HARD,
                "002040900004510020000023400605730209098164500340200080583000090400300005001009000",
                "132847956974516328856923417615738249298164573347295681583672194429381765761459832",
            ),
            seed(
                Difficulty.HARD,
                "080000006402001050000005004040080035160000800908300400090600500000000940705400062",
                "589743216472861359316925784247189635163254897958376421894612573621537948735498162",
            ),
        ),
        Difficulty.EXPERT to listOf(
            seed(
                Difficulty.EXPERT,
                "007000080095301720100000903003008000000210000004000190300960074060140000009007000",
                "637429581495381726182576943513798462976214358824653197351962874768145239249837615",
            ),
            seed(
                Difficulty.EXPERT,
                "003400800500010000000650029000004000640030090307000000070000000026005300004190002",
                "763429851592718463481653729219584637648237195357961248175342986926875314834196572",
            ),
            seed(
                Difficulty.EXPERT,
                "000542300503800070040030000005000000096000084000200060218000507030080000000000608",
                "879542316563819472142736859425678193796351284381294765218963547637485921954127638",
            ),
        ),
    )
}
