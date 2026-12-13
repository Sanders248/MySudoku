package com.example.mysudoku.data

import com.example.mysudoku.domain.Achievement
import com.example.mysudoku.domain.GameSession
import com.example.mysudoku.domain.Victory

/** Applied to the current snapshot inside the same transaction as the player's move. */
internal fun PlayerData.play(
    gameId: String,
    elapsedMillis: Long,
    move: (GameSession) -> GameSession,
): PlayerData {
    val current = game?.takeIf { it.id == gameId && it.victory == null } ?: return this
    val played = move(current)
    if (played == current) return this

    val updated = played.copy(elapsedMillis = maxOf(current.elapsedMillis, elapsedMillis))
    if (updated.board != updated.puzzle.solution) return copy(game = updated)

    val difficulty = updated.puzzle.difficulty
    val oldBest = progress[difficulty].bestMillis
    val nextProgress = progress.record(
        difficulty, updated.elapsedMillis, assisted = updated.aids.anyEnabled || updated.usedHint, theme = theme,
    )
    val victory = Victory(
        newRecord = oldBest == null || updated.elapsedMillis < oldBest,
        unlocked = Achievement.entries.filter { !progress.unlocked(it) && nextProgress.unlocked(it) },
    )
    return copy(game = updated.copy(victory = victory, moves = emptyList()), progress = nextProgress)
}
