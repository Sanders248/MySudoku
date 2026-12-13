package com.example.mysudoku.ui.themes

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.mysudoku.R
import com.example.mysudoku.domain.AppAppearance
import com.example.mysudoku.domain.BoardTheme
import com.example.mysudoku.domain.GRID_SIZE
import com.example.mysudoku.ui.components.ScreenHeader
import com.example.mysudoku.ui.components.titleResource

@Composable
internal fun ThemesScreen(
    selected: BoardTheme,
    appearance: AppAppearance,
    onSelect: (BoardTheme) -> Unit,
    onAppearanceChange: (AppAppearance) -> Unit,
    onBack: () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(stringResource(R.string.themes), onBack)
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier.widthIn(max = 540.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                AppearancePicker(appearance, onAppearanceChange)
                Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.board_theme_section),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.semantics { heading() },
                    )
                    for (theme in BoardTheme.entries) {
                        ThemeOption(theme, selected == theme, onClick = { onSelect(theme) })
                    }
                }
            }
        }
    }
}

@Composable
private fun AppearancePicker(selected: AppAppearance, onSelect: (AppAppearance) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.appearance),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (maxWidth < 320.dp * LocalDensity.current.fontScale) {
                Column(Modifier.fillMaxWidth().selectableGroup()) {
                    for (appearance in AppAppearance.entries) {
                        val isSelected = selected == appearance
                        Row(
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .selectable(isSelected, role = Role.RadioButton, onClick = { onSelect(appearance) })
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            RadioButton(selected = isSelected, onClick = null)
                            Text(stringResource(appearance.labelResource))
                        }
                    }
                }
            } else {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    AppAppearance.entries.forEachIndexed { index, appearance ->
                        SegmentedButton(
                            selected = selected == appearance,
                            onClick = { onSelect(appearance) },
                            shape = SegmentedButtonDefaults.itemShape(index, AppAppearance.entries.size),
                            modifier = Modifier.heightIn(min = 48.dp),
                            label = { Text(stringResource(appearance.labelResource)) },
                        )
                    }
                }
            }
        }
    }
}

@get:StringRes
private val AppAppearance.labelResource: Int get() = when (this) {
    AppAppearance.SYSTEM -> R.string.appearance_system
    AppAppearance.LIGHT -> R.string.appearance_light
    AppAppearance.DARK -> R.string.appearance_dark
}

@Composable
private fun ThemeOption(theme: BoardTheme, selected: Boolean, onClick: () -> Unit) {
    val shape = MaterialTheme.shapes.large
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth().clip(shape).selectable(selected, role = Role.RadioButton, onClick = onClick),
        shape = shape,
        color = if (selected) colors.primaryContainer else colors.surface,
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(theme.titleResource), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                RadioButton(selected = selected, onClick = null)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                for (digit in 1..GRID_SIZE) {
                    Box(Modifier.size(24.dp).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
                        BoardSymbol(
                            theme = theme,
                            digit = digit,
                            size = 22.dp,
                            textStyle = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp, lineHeight = 19.sp),
                        )
                    }
                }
            }
        }
    }
}
