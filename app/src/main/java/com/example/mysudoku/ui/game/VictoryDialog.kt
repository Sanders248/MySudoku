package com.example.mysudoku.ui.game

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.mysudoku.R
import com.example.mysudoku.domain.GameSession
import com.example.mysudoku.ui.components.durationLabel
import com.example.mysudoku.ui.components.title
import com.example.mysudoku.ui.components.titleResource

@Composable
internal fun VictoryDialog(game: GameSession, onNewGame: () -> Unit, onHome: () -> Unit) {
    val victory = checkNotNull(game.victory)
    Dialog(onDismissRequest = onHome) {
        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surface) {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                VictoryMark(game.id)
                Text(
                    text = stringResource(R.string.victory_title),
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = stringResource(
                        R.string.victory_summary,
                        stringResource(game.puzzle.difficulty.titleResource),
                        durationLabel(game.elapsedMillis),
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                )
                if (victory.newRecord) {
                    Text(
                        text = stringResource(R.string.new_record),
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelLarge,
                        textAlign = TextAlign.Center,
                    )
                }
                if (victory.unlocked.isNotEmpty()) {
                    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.primaryContainer) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                pluralStringResource(R.plurals.victory_achievements, victory.unlocked.size),
                                style = MaterialTheme.typography.labelLarge,
                            )
                            for (achievement in victory.unlocked) {
                                Text(achievement.title(), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
                Button(onClick = onNewGame, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.new_grid))
                }
                TextButton(onClick = onHome, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.home))
                }
            }
        }
    }
}

@Composable
private fun VictoryMark(gameId: String) {
    val checkProgress = remember(gameId) { Animatable(0f) }
    val fill = MaterialTheme.colorScheme.primaryContainer
    val ink = MaterialTheme.colorScheme.onPrimaryContainer
    LaunchedEffect(gameId) { checkProgress.animateTo(1f, tween(durationMillis = 480)) }
    Canvas(Modifier.size(76.dp)) {
        drawCircle(fill)
        val path = Path().apply {
            moveTo(size.width * 0.27f, size.height * 0.51f)
            lineTo(size.width * 0.43f, size.height * 0.67f)
            lineTo(size.width * 0.73f, size.height * 0.35f)
        }
        val drawn = Path()
        val measure = PathMeasure().apply { setPath(path, forceClosed = false) }
        measure.getSegment(0f, measure.length * checkProgress.value, drawn, startWithMoveTo = true)
        drawPath(drawn, ink, style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
