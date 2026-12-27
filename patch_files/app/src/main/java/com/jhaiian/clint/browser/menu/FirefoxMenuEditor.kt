package com.jhaiian.clint.browser.menu

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.preference.PreferenceManager
import com.jhaiian.clint.R
import com.jhaiian.clint.ui.ClintDialog
import com.jhaiian.clint.ui.ClintDialogButton
import com.jhaiian.clint.ui.ClintDialogFooter
import com.jhaiian.clint.ui.theme.LocalClintColors

internal object FirefoxMenuOrder {
    const val DIVIDER = "|"
    const val MORE = "@more"
    const val HIDDEN = "@hidden"
    const val SETTINGS = "@settings"
    const val MOD = "@mod"
    private const val PREF = "mod_ff_menu_order"

    fun item(token: String): CustomizableMenuItem? = CustomizableMenuItem.entries.firstOrNull { it.name == token }

    private fun defaults(layout: BrowserMenuLayout): List<String> {
        val hidden = layout.itemsIn(MenuSection.HIDDEN).map { it.name }
        fun shown(vararg items: CustomizableMenuItem) = items.map { it.name }.filter { it !in hidden }
        val library = shown(
            CustomizableMenuItem.NEW_TAB,
            CustomizableMenuItem.NEW_INCOGNITO_TAB,
            CustomizableMenuItem.HISTORY,
            CustomizableMenuItem.BOOKMARKS,
            CustomizableMenuItem.DOWNLOADS
        )
        val page = shown(
            CustomizableMenuItem.CREATE_FAVORITE,
            CustomizableMenuItem.FIND_IN_PAGE,
            CustomizableMenuItem.DESKTOP_MODE,
            CustomizableMenuItem.EXTENSIONS
        )
        val account = shown(CustomizableMenuItem.NEW_PROFILE_TAB)
        val exit = shown(CustomizableMenuItem.EXIT)
        val placed = (library + page + account + exit + hidden).toSet()
        val rest = (layout.itemsIn(MenuSection.GRID) + layout.itemsIn(MenuSection.TOGGLES) + layout.itemsIn(MenuSection.LIST))
            .map { it.name }
            .filter { it !in placed }
        return library + "|1" + page + MORE + rest + "|2" + account + SETTINGS + "|3" + MOD + exit + HIDDEN + hidden
    }

    fun load(context: Context, layout: BrowserMenuLayout): List<String> {
        val stored = PreferenceManager.getDefaultSharedPreferences(context).getString(PREF, null)
            ?.split(',')
            ?: return defaults(layout)
        val known = CustomizableMenuItem.entries.map { it.name }
        val markers = listOf(MORE, HIDDEN, SETTINGS, MOD)
        val list = stored.filter { it in known || it in markers || it.startsWith(DIVIDER) }.distinct().toMutableList()
        if (HIDDEN !in list) list.add(HIDDEN)
        if (MORE !in list) list.add(list.indexOf(HIDDEN), MORE)
        known.filter { it !in list }.forEach { list.add(list.indexOf(HIDDEN), it) }
        listOf(SETTINGS, MOD).forEach { fixed ->
            val at = list.indexOf(fixed)
            if (at < 0 || at > list.indexOf(HIDDEN)) {
                list.remove(fixed)
                list.add(list.indexOf(HIDDEN), fixed)
            }
        }
        return list
    }

    fun save(context: Context, list: List<String>) {
        PreferenceManager.getDefaultSharedPreferences(context).edit().putString(PREF, list.joinToString(",")).apply()
    }

    fun reset(context: Context) {
        PreferenceManager.getDefaultSharedPreferences(context).edit().remove(PREF).apply()
    }
}

@Composable
internal fun FirefoxMenuEditor(layout: BrowserMenuLayout, onTopRow: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val colors = LocalClintColors.current
    val rowHeight = 46.dp
    val rowPx = with(LocalDensity.current) { rowHeight.toPx() }
    val rows = remember { mutableStateListOf<String>().apply { addAll(FirefoxMenuOrder.load(context, layout)) } }
    var dragged by remember { mutableStateOf<String?>(null) }
    var offset by remember { mutableFloatStateOf(0f) }
    val close = {
        FirefoxMenuOrder.save(context, rows)
        onDismiss()
    }

    ClintDialog(
        title = "Edit menu",
        onDismiss = close,
        footer = {
            ClintDialogFooter {
                ClintDialogButton("Top row", onClick = {
                    FirefoxMenuOrder.save(context, rows)
                    onTopRow()
                })
                ClintDialogButton("Reset", onClick = {
                    FirefoxMenuOrder.reset(context)
                    val fresh = FirefoxMenuOrder.load(context, layout)
                    rows.clear()
                    rows.addAll(fresh)
                })
                ClintDialogButton("Done", onClick = close)
            }
        }
    ) {
        rows.forEach { token ->
            key(token) {
                val item = FirefoxMenuOrder.item(token)
                val label = when {
                    item != null -> stringResource(item.titleRes())
                    token == FirefoxMenuOrder.SETTINGS -> stringResource(R.string.settings)
                    token == FirefoxMenuOrder.MOD -> "Mod Settings"
                    token == FirefoxMenuOrder.MORE -> "More (items below go inside)"
                    token == FirefoxMenuOrder.HIDDEN -> "Hidden (items below)"
                    else -> "Divider"
                }
                val marker = token == FirefoxMenuOrder.MORE || token == FirefoxMenuOrder.HIDDEN
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(rowHeight)
                        .zIndex(if (dragged == token) 1f else 0f)
                        .graphicsLayer { translationY = if (dragged == token) offset else 0f }
                        .background(if (dragged == token) colors.surfaceVariant else Color.Transparent)
                        .padding(start = 20.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        label,
                        color = when {
                            marker -> colors.primary
                            token.startsWith(FirefoxMenuOrder.DIVIDER) -> colors.secondaryText
                            else -> colors.onSurface
                        },
                        fontSize = 15.sp,
                        fontWeight = if (marker) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        Icons.Filled.DragHandle,
                        contentDescription = "Move",
                        tint = colors.iconTint,
                        modifier = Modifier
                            .size(46.dp)
                            .pointerInput(token) {
                                detectDragGestures(
                                    onDragStart = {
                                        dragged = token
                                        offset = 0f
                                    },
                                    onDragEnd = { dragged = null },
                                    onDragCancel = { dragged = null }
                                ) { change, amount ->
                                    change.consume()
                                    offset += amount.y
                                    val index = rows.indexOf(token)
                                    if (offset > rowPx / 2 && index < rows.lastIndex) {
                                        rows.add(index + 1, rows.removeAt(index))
                                        offset -= rowPx
                                    } else if (offset < -rowPx / 2 && index > 0) {
                                        rows.add(index - 1, rows.removeAt(index))
                                        offset += rowPx
                                    }
                                }
                            }
                            .padding(11.dp)
                    )
                }
            }
        }
    }
}
