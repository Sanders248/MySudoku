package com.example.mysudoku.ui.game

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.mysudoku.R
import com.example.mysudoku.domain.BoardTheme
import com.example.mysudoku.domain.CELL_COUNT
import com.example.mysudoku.domain.EMPTY_CELL
import com.example.mysudoku.domain.GRID_SIZE
import com.example.mysudoku.domain.GameSession
import com.example.mysudoku.domain.SudokuHint
import com.example.mysudoku.ui.SudokuViewModel
import com.example.mysudoku.ui.components.ScreenHeader
import com.example.mysudoku.ui.components.durationLabel
import com.example.mysudoku.ui.components.titleResource

@Composable
internal fun GameRoute(
    game: GameSession,
    theme: BoardTheme,
    viewModel: SudokuViewModel,
    onBack: () -> Unit,
    onStopSound: (() -> Unit)?,
) {
    if (game.victory == null) {
        LifecycleResumeEffect(game.id) {
            viewModel.resumeClock(game.id)
            onPauseOrDispose { viewModel.pauseClock(game.id) }
        }
    }
    val clock by viewModel.clock.collectAsStateWithLifecycle()
    val haptics = LocalHapticFeedback.current
    val liveMillis = clock?.takeIf { it.gameId == game.id && game.victory == null }?.elapsedMillis
    var selectedCell by rememberSaveable(game.id) {
        val firstEmpty = (0 until CELL_COUNT).firstOrNull { game.board[it] == EMPTY_CELL }
        val firstIncorrect = (0 until CELL_COUNT).firstOrNull { game.isIncorrect(it) }
        mutableIntStateOf(firstEmpty ?: firstIncorrect ?: 0)
    }

    var notesMode by rememberSaveable(game.id) { mutableStateOf(false) }
    var hint by remember(game.id, game.board) { mutableStateOf<SudokuHint?>(null) }
    var hintStep by remember(hint) { mutableIntStateOf(0) }
    var requestingHint by remember(game.id, game.board) { mutableStateOf(false) }
    if (requestingHint) {
        LaunchedEffect(game.id, game.board) {
            try {
                hint = viewModel.requestHint(game.id, game.board)
            } finally {
                requestingHint = false
            }
        }
    }
    val deductions = (hint as? SudokuHint.Steps)?.deductions.orEmpty()
    val deduction = deductions.getOrNull(hintStep)
    val hintTargets = deduction?.targets ?: (hint as? SudokuHint.IncorrectEntry)?.let { setOf(it.cell) }.orEmpty()
    val completedDigits = remember(game.board, game.puzzle.solution, game.aids) {
        (1..GRID_SIZE).filter(game::isDigitDisabled).toSet()
    }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(stringResource(game.puzzle.difficulty.titleResource), onBack) {
            if (onStopSound != null) StopSoundButton(onStopSound)
            GameTime(maxOf(game.elapsedMillis, liveMillis ?: 0))
        }
        GameLayout(
            showHint = hint != null,
            board = { modifier ->
                SudokuBoard(
                    game = game,
                    theme = theme,
                    selectedCell = selectedCell,
                    onSelectCell = { selectedCell = it },
                    modifier = modifier,
                    hintSources = deduction?.sources.orEmpty(),
                    hintTargets = hintTargets,
                )
            },
            hintCard = {
                hint?.let { visible ->
                    GameHintCard(
                        hint = visible,
                        stepIndex = hintStep,
                        theme = theme,
                        onNext = { if (hintStep < deductions.lastIndex) hintStep++ },
                        onClose = { hint = null },
                    )
                }
            },
            controls = { modifier ->
                val notes = game.notesAt(selectedCell)
                val editable = game.canEdit(selectedCell)
                val canNote = game.canEditNotes(selectedCell)
                Column(modifier.widthIn(max = 496.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    GameTools(
                        notesMode = notesMode,
                        enabled = game.victory == null,
                        hintEnabled = !requestingHint,
                        onToggleNotes = { notesMode = !notesMode },
                        onHint = {
                            if (hint != null) {
                                hint = null
                            } else {
                                requestingHint = true
                            }
                        },
                    )
                    GameKeypad(
                        theme = theme,
                        canEnter = if (notesMode) canNote else editable,
                        canErase = if (notesMode) canNote && notes != 0 else editable && game.board[selectedCell] != EMPTY_CELL,
                        canUndo = game.victory == null && game.moves.isNotEmpty(),
                        completedDigits = completedDigits,
                        notesMode = notesMode,
                        notes = notes,
                        onDigit = { digit ->
                            if (notesMode) {
                                viewModel.enterNote(game.id, selectedCell, digit)
                            } else {
                                if (digit != game.board[selectedCell] && game.isIncorrect(selectedCell, digit)) {
                                    haptics.performHapticFeedback(HapticFeedbackType.Reject)
                                }
                                viewModel.enterDigit(game.id, selectedCell, digit)
                            }
                        },
                        onUndo = { viewModel.undo(game.id) },
                    )
                }
            },
        )
    }
}

@Composable
private fun GameLayout(
    showHint: Boolean,
    board: @Composable (Modifier) -> Unit,
    hintCard: @Composable () -> Unit,
    controls: @Composable (Modifier) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
        val wide = maxWidth >= 580.dp && maxWidth > maxHeight
        if (wide) {
            val side = minOf((maxHeight - 12.dp).coerceAtLeast(0.dp), maxWidth - 274.dp, 496.dp)
            Row(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally),
                verticalAlignment = if (showHint) Alignment.Top else Alignment.CenterVertically,
            ) {
                board(Modifier.size(side))
                Column(Modifier.weight(1f, fill = false).widthIn(max = 496.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    hintCard()
                    controls(Modifier)
                }
            }
        } else {
            val widthLimit = minOf(maxWidth, 496.dp)
            val controlsHeight = when {
                widthLimit >= 480.dp -> 180.dp
                widthLimit < 270.dp -> 289.dp
                else -> 235.dp
            }
            val side = minOf(widthLimit, (maxHeight - controlsHeight).coerceAtLeast(minOf(272.dp, widthLimit)))
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                board(Modifier.size(side))
                if (showHint) {
                    Box(Modifier.widthIn(max = widthLimit).fillMaxWidth()) { hintCard() }
                }
                controls(Modifier.widthIn(max = widthLimit).fillMaxWidth())
            }
        }
    }
}

@Composable
private fun GameTools(notesMode: Boolean, enabled: Boolean, hintEnabled: Boolean, onToggleNotes: () -> Unit, onHint: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = onToggleNotes,
            enabled = enabled,
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).semantics { selected = notesMode },
            colors = if (notesMode) {
                ButtonDefaults.outlinedButtonColors(containerColor = colors.primaryContainer, contentColor = colors.onPrimaryContainer)
            } else {
                ButtonDefaults.outlinedButtonColors()
            },
        ) { Text(stringResource(R.string.notes_mode)) }
        OutlinedButton(onClick = onHint, enabled = enabled && hintEnabled, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
            Text(stringResource(R.string.game_hint))
        }
    }
}

@Composable
private fun GameTime(elapsedMillis: Long) {
    val description = stringResource(R.string.game_time, durationLabel(elapsedMillis, spoken = true))
    Surface(
        modifier = Modifier.padding(end = 14.dp),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Box(Modifier.padding(horizontal = 12.dp, vertical = 7.dp)) {
            Text(
                text = durationLabel(elapsedMillis),
                modifier = Modifier.testTag("game_time").clearAndSetSemantics { contentDescription = description },
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
            )
        }
    }
}
