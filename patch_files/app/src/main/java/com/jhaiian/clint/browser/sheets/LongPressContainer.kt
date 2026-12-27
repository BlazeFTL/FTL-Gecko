package com.jhaiian.clint.browser.sheets

import android.content.SharedPreferences
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.preference.PreferenceManager
import com.jhaiian.clint.mod.ModPrefs
import com.jhaiian.clint.ui.theme.LocalClintColors

private const val PREF_ORDER = "mod_menu_order"
private const val PREF_HIDDEN = "mod_menu_hidden"

internal class LongPressOrder(private val prefs: SharedPreferences) {
    var order by mutableStateOf(read(PREF_ORDER))
        private set
    var hidden by mutableStateOf(read(PREF_HIDDEN).toSet())
        private set
    var editing by mutableStateOf(false)
    var shown: List<String> = emptyList()

    private fun read(key: String): List<String> =
        prefs.getString(key, null)?.split('\n')?.filter { it.isNotEmpty() }.orEmpty()

    private fun save(key: String, values: Collection<String>) {
        prefs.edit().putString(key, values.joinToString("\n")).apply()
    }

    fun move(id: String, delta: Int) {
        val from = shown.indexOf(id)
        val to = from + delta
        if (from < 0 || to !in shown.indices) return
        val full = (order + shown).distinct().toMutableList()
        val a = full.indexOf(id)
        val b = full.indexOf(shown[to])
        full[a] = full[b].also { full[b] = full[a] }
        order = full
        save(PREF_ORDER, full)
    }

    fun toggle(id: String) {
        hidden = if (id in hidden) hidden - id else hidden + id
        save(PREF_HIDDEN, hidden)
    }

    fun reset() {
        order = emptyList()
        hidden = emptySet()
        prefs.edit().remove(PREF_ORDER).remove(PREF_HIDDEN).apply()
    }
}

internal val LocalLongPressOrder = staticCompositionLocalOf<LongPressOrder?> { null }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LongPressContainer(
    onDismissRequest: () -> Unit,
    sheetState: SheetState,
    contentWindowInsets: @Composable () -> WindowInsets,
    containerColor: Color,
    dragHandle: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val context = LocalContext.current
    if (!ModPrefs.get(context, ModPrefs.CENTER_MENU)) {
        ModalBottomSheet(
            onDismissRequest = onDismissRequest,
            sheetState = sheetState,
            contentWindowInsets = contentWindowInsets,
            containerColor = containerColor,
            dragHandle = dragHandle,
            content = content
        )
        return
    }
    val order = remember { LongPressOrder(PreferenceManager.getDefaultSharedPreferences(context)) }
    val colors = LocalClintColors.current
    val maxHeight = LocalConfiguration.current.screenHeightDp.dp * 0.85f
    Dialog(onDismissRequest = onDismissRequest) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = containerColor,
            modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth().heightIn(max = maxHeight)
        ) {
            CompositionLocalProvider(LocalLongPressOrder provides order) {
                Column {
                    Column(Modifier.weight(1f, fill = false)) { content() }
                    HorizontalDivider(color = colors.divider)
                    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.End) {
                        if (order.editing) {
                            TextButton(onClick = { order.reset() }) { Text("Reset", color = colors.primary) }
                        }
                        TextButton(onClick = { order.editing = !order.editing }) {
                            Text(if (order.editing) "Done" else "Edit menu", color = colors.primary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ReorderColumn(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val state = LocalLongPressOrder.current
    Layout(content = content, modifier = modifier) { measurables, constraints ->
        var items = measurables
        val first = measurables.indexOfFirst { it.layoutId is String }
        if (state != null && first >= 0) {
            val rows = measurables.filter { it.layoutId is String }
            val full = (state.order + rows.map { it.layoutId as String }).distinct()
            val sorted = rows.sortedBy { full.indexOf(it.layoutId as String) }
            state.shown = sorted.map { it.layoutId as String }
            if (state.order.isNotEmpty() || state.hidden.isNotEmpty() || state.editing) {
                val visible = if (state.editing) sorted else sorted.filterNot { (it.layoutId as String) in state.hidden }
                items = measurables.take(first) + visible
            }
        }
        val placeables = items.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
        layout(constraints.maxWidth, placeables.sumOf { it.height }) {
            var y = 0
            placeables.forEach {
                it.placeRelative(0, y)
                y += it.height
            }
        }
    }
}

@Composable
internal fun LongPressEditControls(order: LongPressOrder, id: String) {
    val tint = LocalClintColors.current.iconTint
    Row {
        IconButton(onClick = { order.move(id, -1) }, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Move up", tint = tint)
        }
        IconButton(onClick = { order.move(id, 1) }, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Move down", tint = tint)
        }
        IconButton(onClick = { order.toggle(id) }, modifier = Modifier.size(36.dp)) {
            Icon(
                if (id in order.hidden) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                contentDescription = "Show or hide",
                tint = tint
            )
        }
    }
}
