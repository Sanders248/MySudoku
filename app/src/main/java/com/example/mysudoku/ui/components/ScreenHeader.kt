package com.example.mysudoku.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.mysudoku.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ScreenHeader(title: String, onBack: () -> Unit, actions: @Composable RowScope.() -> Unit = {}) {
    val label = stringResource(R.string.back)
    val arrowColor = MaterialTheme.colorScheme.onSurface
    val mirror = LocalLayoutDirection.current == LayoutDirection.Rtl
    TopAppBar(
        title = { Text(title, modifier = Modifier.semantics { heading() }) },
        navigationIcon = {
            IconButton(onClick = onBack, modifier = Modifier.semantics { contentDescription = label }) {
                Canvas(Modifier.size(24.dp)) {
                    scale(scaleX = if (mirror) -1f else 1f, scaleY = 1f) {
                        val tip = Offset(size.width * 0.24f, size.height * 0.5f)
                        val stroke = 2.dp.toPx()
                        drawLine(arrowColor, tip, Offset(size.width * 0.78f, tip.y), stroke, StrokeCap.Round)
                        drawLine(arrowColor, tip, Offset(size.width * 0.49f, size.height * 0.24f), stroke, StrokeCap.Round)
                        drawLine(arrowColor, tip, Offset(size.width * 0.49f, size.height * 0.76f), stroke, StrokeCap.Round)
                    }
                }
            }
        },
        actions = actions,
        windowInsets = WindowInsets(0, 0, 0, 0),
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
    )
}
