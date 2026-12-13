package com.example.mysudoku.data

import androidx.datastore.core.DataStore
import com.example.mysudoku.domain.AchievementSuggestion
import com.example.mysudoku.domain.AppAppearance
import com.example.mysudoku.domain.BoardTheme
import com.example.mysudoku.domain.GameSession
import com.example.mysudoku.domain.PlayerProgress
import com.example.mysudoku.domain.SudokuGrid
import com.example.mysudoku.domain.suggestAchievement
import kotlinx.coroutines.flow.Flow

internal class GameRepository(private val store: DataStore<PlayerData>) {
    val data: Flow<PlayerData> = store.data

    suspend fun refreshAchievementSuggestion(nowMillis: Long) {
        store.updateData { current ->
            val suggestion = current.progress.suggestAchievement(current.theme, current.achievementSuggestion, nowMillis)
            current.copy(achievementSuggestion = suggestion)
        }
    }

    suspend fun selectTheme(theme: BoardTheme) {
        store.updateData { current -> current.copy(theme = theme) }
    }

    suspend fun selectAppearance(appearance: AppAppearance) {
        store.updateData { current -> current.copy(appearance = appearance) }
    }

    suspend fun replaceGame(expectedId: String?, game: GameSession, theme: BoardTheme? = null): Boolean {
        val saved = store.updateData { current ->
            if (current.game?.id == expectedId) current.copy(game = game, theme = theme ?: current.theme) else current
        }
        return saved.game?.id == game.id
    }

    suspend fun play(gameId: String, elapsedMillis: Long, move: (GameSession) -> GameSession) {
        store.updateData { it.play(gameId, elapsedMillis, move) }
    }

    suspend fun markHintUsed(gameId: String, board: SudokuGrid): Boolean {
        val saved = store.updateData { current ->
            val game = current.game
            if (game?.id == gameId && game.board == board && game.victory == null && !game.usedHint) {
                current.copy(game = game.copy(usedHint = true))
            } else {
                current
            }
        }.game
        return saved?.id == gameId && saved.board == board && saved.victory == null && saved.usedHint
    }

    suspend fun checkpoint(gameId: String, elapsedMillis: Long) {
        store.updateData { current ->
            val game = current.game
            if (game?.id == gameId && game.victory == null && elapsedMillis > game.elapsedMillis) {
                current.copy(game = game.copy(elapsedMillis = elapsedMillis))
            } else {
                current
            }
        }
    }

    suspend fun dismissVictory(gameId: String) {
        store.updateData { current ->
            if (current.game?.id == gameId && current.game.victory != null) current.copy(game = null) else current
        }
    }
}

internal data class PlayerData(
    val game: GameSession? = null,
    val progress: PlayerProgress = PlayerProgress(),
    val theme: BoardTheme = BoardTheme.NUMBERS,
    val appearance: AppAppearance = AppAppearance.SYSTEM,
    val achievementSuggestion: AchievementSuggestion? = null,
)
