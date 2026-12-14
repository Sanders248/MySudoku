package com.example.mysudoku.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.withResumed
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import androidx.navigation3.ui.defaultPopTransitionSpec
import com.example.mysudoku.R
import com.example.mysudoku.domain.AppAppearance
import com.example.mysudoku.domain.BoardTheme
import com.example.mysudoku.domain.GameMusic
import com.example.mysudoku.ui.game.GameRoute
import com.example.mysudoku.ui.game.HarleyAudioPlayer
import com.example.mysudoku.ui.game.VictoryDialog
import com.example.mysudoku.ui.home.HomeScreen
import com.example.mysudoku.ui.home.NewGameSheet
import com.example.mysudoku.ui.progress.ProgressScreen
import com.example.mysudoku.ui.theme.MySudokuTheme
import com.example.mysudoku.ui.themes.ThemesScreen
import kotlinx.serialization.Serializable

@Serializable private data object Home : NavKey
@Serializable private data object Play : NavKey
@Serializable private data object Progress : NavKey
@Serializable private data object Achievements : NavKey
@Serializable private data object Themes : NavKey

private val returnTransition = defaultPopTransitionSpec<NavKey>()

@Composable
internal fun SudokuApp(
    viewModel: SudokuViewModel,
    harleyAudioPlayer: HarleyAudioPlayer? = null,
    onDarkThemeChanged: (Boolean) -> Unit = {},
) {
    val context = LocalContext.current.applicationContext
    val audioPlayer = harleyAudioPlayer ?: remember(context) { HarleyAudioPlayer(context) }
    val observedState = viewModel.uiState.collectAsStateWithLifecycle()
    val darkTheme = when (observedState.value.player?.appearance ?: AppAppearance.SYSTEM) {
        AppAppearance.SYSTEM -> isSystemInDarkTheme()
        AppAppearance.LIGHT -> false
        AppAppearance.DARK -> true
    }
    LaunchedEffect(darkTheme, onDarkThemeChanged) { onDarkThemeChanged(darkTheme) }
    MySudokuTheme(darkTheme) { SudokuAppContent(viewModel, observedState, audioPlayer) }
}

@Composable
private fun SudokuAppContent(viewModel: SudokuViewModel, observedState: State<SudokuUiState>, audioPlayer: HarleyAudioPlayer) {
    val state = observedState.value
    val player = state.player
    val game = player?.game
    val backStack = rememberNavBackStack(Home)
    val destination = backStack.last()
    val snackbar = remember { SnackbarHostState() }
    val saveError = stringResource(R.string.save_failed)
    val ready = state.newGame as? NewGameState.Ready
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    fun canPlayAudio(gameId: String): Boolean {
        val current = viewModel.uiState.value
        return backStack.last() == Play && current.newGame == NewGameState.Closed &&
            current.player?.theme == BoardTheme.HARLEY && current.player.game?.id == gameId &&
            lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
    }

    fun returnFrom(screen: NavKey) {
        if (backStack.size < 2 || backStack.last() != screen) return
        val currentGame = observedState.value.player?.game
        if (screen == Play && currentGame?.victory != null) {
            viewModel.dismissVictory(currentGame.id)
        } else {
            backStack.removeLastOrNull()
        }
    }

    if (destination == Home && player != null && !state.readFailed && game?.victory == null && state.newGame == NewGameState.Closed) {
        LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onHomeShown() }
    }

    LifecycleResumeEffect(audioPlayer) {
        onPauseOrDispose { audioPlayer.stop() }
    }

    LaunchedEffect(destination, game?.id, player?.theme, state.newGame) {
        if (game == null || !canPlayAudio(game.id)) audioPlayer.stop()
    }

    LaunchedEffect(audioPlayer, viewModel, backStack, lifecycle) {
        viewModel.placementAudio.collect { (gameId, audio) ->
            if (canPlayAudio(gameId)) {
                if (audio.completedGroup) audioPlayer.revEngine()
                audio.music?.let(audioPlayer::playMusic)
            }
        }
    }

    LaunchedEffect(player != null, game?.id, game?.victory, ready, destination) {
        when {
            player != null && game == null && destination == Play -> returnFrom(Play)
            ready != null && game?.id == ready.gameId -> lifecycle.withResumed {
                if (viewModel.uiState.value.newGame != ready) return@withResumed
                if (backStack.last() != Play) backStack.add(Play)
                viewModel.onNewGameOpened(ready.gameId)
                if (canPlayAudio(ready.gameId)) audioPlayer.playMusic(GameMusic.START)
            }
            game?.victory != null && destination == Home -> backStack.add(Play)
        }
    }

    LaunchedEffect(state.writeFailed) {
        if (state.writeFailed) {
            snackbar.showSnackbar(saveError)
            viewModel.clearWriteFailure()
        }
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { insets ->
        Box(Modifier.fillMaxSize().padding(insets).consumeWindowInsets(insets)) {
            if (state.readFailed || player == null) {
                LoadingSave(state.readFailed, viewModel::readPlayer)
            } else {
                val isPlaying = destination == Play && game != null && game.victory == null &&
                    state.newGame == NewGameState.Closed
                NavDisplay(
                    backStack = backStack,
                    modifier = if (isPlaying) Modifier.keepScreenOn() else Modifier,
                    onBack = { returnFrom(destination) },
                    popTransitionSpec = returnTransition,
                    predictivePopTransitionSpec = { returnTransition() },
                    entryProvider = { key ->
                        NavEntry(key) {
                            val current = observedState.value.player ?: return@NavEntry
                            val currentGame = current.game
                            when (key) {
                                Home -> HomeScreen(
                                    game = currentGame,
                                    progress = current.progress,
                                    suggestion = current.achievementSuggestion?.achievement?.takeUnless(current.progress::unlocked),
                                    onResumeGame = { if (backStack.last() == Home) backStack.add(Play) },
                                    onNewGame = { viewModel.openNewGame() },
                                    onTrySuggestion = { viewModel.openNewGame(it) },
                                    onProgress = { if (backStack.last() == Home) backStack.add(Progress) },
                                    onAchievements = { if (backStack.last() == Home) backStack.add(Achievements) },
                                    onThemes = { if (backStack.last() == Home) backStack.add(Themes) },
                                )
                                Play -> if (currentGame != null) {
                                    GameRoute(
                                        game = currentGame,
                                        theme = current.theme,
                                        viewModel = viewModel,
                                        onBack = { returnFrom(key) },
                                        onStopSound = if (currentGame.victory == null && audioPlayer.isActive) audioPlayer::stop else null,
                                    )
                                }
                                Progress, Achievements -> ProgressScreen(current.progress, startOnAchievements = key == Achievements) {
                                    returnFrom(key)
                                }
                                Themes -> ThemesScreen(
                                    selected = current.theme,
                                    appearance = current.appearance,
                                    onSelect = viewModel::selectTheme,
                                    onAppearanceChange = viewModel::selectAppearance,
                                    onBack = { returnFrom(key) },
                                )
                                else -> error("Unknown destination: $key")
                            }
                        }
                    },
                )
            }
        }
    }

    if (game?.victory != null && destination == Play) {
        VictoryDialog(
            game = game,
            visible = state.newGame == NewGameState.Closed,
            playCelebration = state.celebrationGameId == game.id,
            onNewGame = { viewModel.openNewGame() },
            onHome = { returnFrom(Play) },
            onStopSound = if (audioPlayer.isActive) audioPlayer::stop else null,
        )
    }
    if (state.newGame != NewGameState.Closed) NewGameSheet(state.newGame, state.newGameOptions, viewModel)
}

@Composable
private fun LoadingSave(failed: Boolean, onRetry: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        if (!failed) CircularProgressIndicator()
        Text(
            text = stringResource(if (failed) R.string.load_failed else R.string.loading_save),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        if (failed) Button(onClick = onRetry) { Text(stringResource(R.string.retry)) }
    }
}
