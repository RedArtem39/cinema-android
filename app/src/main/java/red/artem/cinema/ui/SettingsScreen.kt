@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package red.artem.cinema.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import red.artem.cinema.i18n.Lang
import red.artem.cinema.i18n.tr
import red.artem.cinema.ui.theme.ThemeMode
import red.artem.cinema.ui.theme.dynamicColorSupported

@Composable
fun SettingsScreen(
    lang: Lang,
    themeMode: ThemeMode,
    dynamicColor: Boolean,
    onLang: (Lang) -> Unit,
    onTheme: (ThemeMode) -> Unit,
    onDynamicColor: (Boolean) -> Unit,
    onBack: () -> Unit,
) {
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(tr(lang, "settings")) },
                navigationIcon = { BackButton(lang, onBack) },
                scrollBehavior = scroll,
            )
        },
    ) { pad ->
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(pad)
                .padding(16.dp),
        ) {
            SectionTitle(tr(lang, "theme"))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
            ) {
                val modes = ThemeMode.entries
                modes.forEachIndexed { i, mode ->
                    ToggleButton(
                        checked = mode == themeMode,
                        onCheckedChange = { onTheme(mode) },
                        // «Как в системе» длиннее остальных
                        modifier = Modifier
                            .weight(if (mode == ThemeMode.SYSTEM) 1.5f else 1f)
                            .semantics { role = Role.RadioButton },
                        shapes = connectedShapes(i, modes.lastIndex),
                    ) {
                        Text(tr(lang, mode.labelKey), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            if (dynamicColorSupported) {
                SegmentedListItem(
                    checked = dynamicColor,
                    onCheckedChange = onDynamicColor,
                    shapes = ListItemDefaults.segmentedShapes(0, 1),
                    modifier = Modifier.padding(top = 12.dp),
                    leadingContent = { Icon(Icons.Rounded.Palette, null) },
                    trailingContent = { Switch(checked = dynamicColor, onCheckedChange = null) },
                ) { Text(tr(lang, "dynamicColor")) }
            }

            SectionTitle(tr(lang, "language"), Modifier.padding(top = 28.dp))
            Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                Lang.entries.forEachIndexed { i, item ->
                    SegmentedListItem(
                        selected = item == lang,
                        onClick = { onLang(item) },
                        shapes = ListItemDefaults.segmentedShapes(i, Lang.entries.size),
                        leadingContent = { RadioButton(selected = item == lang, onClick = null) },
                    ) { Text(item.label) }
                }
            }
        }
    }
}

@Composable
fun connectedShapes(index: Int, last: Int) = when (index) {
    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
    last -> ButtonGroupDefaults.connectedTrailingButtonShapes()
    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.titleMediumEmphasized,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(start = 4.dp, bottom = 12.dp),
    )
}
