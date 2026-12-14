package com.example.mysudoku.domain

internal enum class GameMusic { START, FINAL_STRETCH, VICTORY }

internal data class PlacementAudio(val completedGroup: Boolean, val music: GameMusic?)

/** Called after a correct placement has been applied, including victory if the grid is solved. */
internal fun GameSession.audioForPlacement(cell: Int): PlacementAudio? {
    val groups = listOf(rows[rowOf(cell)], columns[columnOf(cell)], boxes[boxOf(cell)])
    val completedGroup = groups.any { group -> group.all { board[it] == puzzle.solution[it] } }
    val music = when {
        victory != null -> GameMusic.VICTORY
        !finalStretchAnnounced && (0 until CELL_COUNT).count { board[it] != puzzle.solution[it] } == 3 ->
            GameMusic.FINAL_STRETCH
        else -> null
    }
    return if (completedGroup || music != null) PlacementAudio(completedGroup, music) else null
}
