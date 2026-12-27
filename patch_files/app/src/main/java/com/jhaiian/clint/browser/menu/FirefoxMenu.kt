package com.jhaiian.clint.browser.menu

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.runtime.key
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Cookie
import androidx.compose.material.icons.outlined.DataSaverOff
import androidx.compose.material.icons.outlined.DataSaverOn
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Laptop
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.TravelExplore
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jhaiian.clint.R
import com.jhaiian.clint.extensions.ClintExtensions
import com.jhaiian.clint.extensions.ExtensionIconTile
import com.jhaiian.clint.extensions.ExtensionMenuOrder
import com.jhaiian.clint.extensions.ExtensionStatus
import com.jhaiian.clint.mod.ModPrefs
import com.jhaiian.clint.ui.ClintDialog
import com.jhaiian.clint.ui.ClintDialogButton
import com.jhaiian.clint.ui.ClintDialogFooter
import com.jhaiian.clint.ui.ClintSwitch
import com.jhaiian.clint.ui.theme.LocalClintColors

@Composable
internal fun FirefoxMenu(
    expanded: Boolean,
    snapshot: BrowserMenuSnapshot?,
    actions: BrowserMenuActions,
    scrollState: ScrollState,
    maxHeight: Dp,
    onDismiss: () -> Unit
) {
    var extensionsPage by remember { mutableStateOf(false) }
    var more by remember { mutableStateOf(false) }
    var modSettings by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }

    LaunchedEffect(expanded) {
        if (!expanded) {
            extensionsPage = false
            more = false
        }
    }

    if (expanded && snapshot != null) {
        CornerMenu(onDismiss, if (extensionsPage) 312.dp else 256.dp, maxHeight) {
            key(extensionsPage) {
                val scroll = if (extensionsPage) rememberScrollState() else scrollState
                Column(Modifier.verticalScroll(scroll).padding(vertical = 4.dp)) {
                    if (extensionsPage) {
                        FirefoxExtensionsPage(actions) { extensionsPage = false }
                    } else {
                        FirefoxMainPage(
                            snapshot = snapshot,
                            actions = actions,
                            more = more,
                            onMore = { more = true },
                            onExtensions = { extensionsPage = true },
                            onEdit = {
                                onDismiss()
                                editing = true
                            },
                            onModSettings = {
                                onDismiss()
                                modSettings = true
                            }
                        )
                    }
                }
            }
        }
    }
    if (editing && snapshot != null) {
        FirefoxMenuEditor(
            layout = snapshot.layout,
            onTopRow = {
                editing = false
                actions.onCustomize()
            },
            onDismiss = { editing = false }
        )
    }
    if (modSettings) ModSettingsDialog { modSettings = false }
}

@Composable
private fun CornerMenu(onDismiss: () -> Unit, width: Dp, maxHeight: Dp, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val margin = with(density) { 8.dp.roundToPx() }
    val nudge = with(density) { 2.dp.roundToPx() }
    var below by remember { mutableStateOf(true) }
    val position = remember(margin, nudge) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize
            ): IntOffset {
                below = anchorBounds.center.y < windowSize.height / 2
                val x = if (layoutDirection == LayoutDirection.Ltr) windowSize.width - popupContentSize.width - margin else margin
                val y = if (below) anchorBounds.top + nudge else anchorBounds.bottom - nudge - popupContentSize.height
                return IntOffset(x, y.coerceAtLeast(0))
            }
        }
    }
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(90)) }
    Popup(popupPositionProvider = position, onDismissRequest = onDismiss, properties = PopupProperties(focusable = true)) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = LocalClintColors.current.popupBackground,
            shadowElevation = 8.dp,
            modifier = Modifier.graphicsLayer {
                val value = progress.value
                scaleX = 0.9f + 0.1f * value
                scaleY = scaleX
                alpha = value
                transformOrigin = TransformOrigin(1f, if (below) 0f else 1f)
            }
        ) {
            Box(Modifier.animateContentSize(tween(100)).width(width).heightIn(max = maxHeight)) { content() }
        }
    }
}

@Composable
private fun FirefoxMainPage(
    snapshot: BrowserMenuSnapshot,
    actions: BrowserMenuActions,
    more: Boolean,
    onMore: () -> Unit,
    onExtensions: () -> Unit,
    onEdit: () -> Unit,
    onModSettings: () -> Unit
) {
    val colors = LocalClintColors.current
    val context = LocalContext.current
    val layout = snapshot.layout
    val entries = CustomizableMenuItem.entries.associateWith { menuEntryFor(it, snapshot, actions, false, onExtensions) }

    if (snapshot.showNavRow && layout.showNavBar) {
        Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
            layout.navSlots.forEach { slot ->
                val label = stringResource(slot.titleRes())
                val icon = when {
                    slot == MenuNavSlot.RELOAD && snapshot.isLoading -> Icons.Filled.Close
                    slot == MenuNavSlot.BOOKMARK && snapshot.page.isBookmarked -> Icons.Filled.Bookmark
                    else -> slot.icon()
                }
                val enabled = when (slot) {
                    MenuNavSlot.BACK -> snapshot.canGoBack
                    MenuNavSlot.FORWARD -> snapshot.canGoForward
                    MenuNavSlot.SHARE -> snapshot.isWebPage
                    else -> true
                }
                val onClick = when (slot) {
                    MenuNavSlot.BACK -> actions.onGoBack
                    MenuNavSlot.FORWARD -> actions.onGoForward
                    MenuNavSlot.HOME -> actions.onHome
                    MenuNavSlot.RELOAD -> actions.onRefreshOrStop
                    MenuNavSlot.BOOKMARK -> actions.onToggleBookmark
                    MenuNavSlot.SHARE -> actions.onShare
                    MenuNavSlot.NEW_TAB -> actions.onNewTab
                }
                IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.weight(1f)) {
                    Icon(icon, contentDescription = label, tint = colors.iconTint, modifier = Modifier.alpha(if (enabled) 1f else 0.38f))
                }
            }
        }
        FirefoxDivider()
    }

    val lines = ArrayList<String>()
    var inMore = false
    var moreAdded = false
    for (token in FirefoxMenuOrder.load(context, layout)) {
        if (token == FirefoxMenuOrder.HIDDEN) break
        if (token.startsWith(FirefoxMenuOrder.DIVIDER)) {
            inMore = false
            if (lines.isNotEmpty() && lines.last() != FirefoxMenuOrder.DIVIDER) lines.add(FirefoxMenuOrder.DIVIDER)
            continue
        }
        if (token == FirefoxMenuOrder.MORE) {
            inMore = true
            continue
        }
        val fixed = token == FirefoxMenuOrder.SETTINGS || token == FirefoxMenuOrder.MOD
        if (!fixed && FirefoxMenuOrder.item(token)?.let { entries[it] } == null) continue
        if (inMore && !more) {
            if (!moreAdded) {
                moreAdded = true
                lines.add(FirefoxMenuOrder.MORE)
            }
            continue
        }
        lines.add(token)
    }
    if (lines.lastOrNull() == FirefoxMenuOrder.DIVIDER) lines.removeAt(lines.lastIndex)

    lines.forEach { line ->
        when (line) {
            FirefoxMenuOrder.DIVIDER -> FirefoxDivider()
            FirefoxMenuOrder.MORE -> FirefoxRow("More", onClick = onMore, leading = { MenuIcon(Icons.Filled.MoreHoriz) }) { Chevron() }
            FirefoxMenuOrder.SETTINGS -> FirefoxRow(
                stringResource(R.string.settings),
                onClick = actions.onSettings,
                leading = { MenuIcon(Icons.Outlined.Settings) }
            ) {
                IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Outlined.Edit, contentDescription = stringResource(R.string.menu_customize), tint = colors.iconTint, modifier = Modifier.size(18.dp))
                }
            }
            FirefoxMenuOrder.MOD -> FirefoxRow("Mod Settings", onClick = onModSettings, leading = { MenuIcon(Icons.Outlined.AutoAwesome) })
            else -> FirefoxMenuOrder.item(line)?.let { entries[it] }?.let { entry ->
                if (entry.item == CustomizableMenuItem.EXIT) {
                    FirefoxRow(
                        entry.label,
                        textColor = colors.colorError,
                        onClick = entry.onClick,
                        leading = { Icon(Icons.Filled.Cancel, contentDescription = null, tint = colors.colorError, modifier = Modifier.size(24.dp)) }
                    )
                } else {
                    EntryRow(entry)
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FirefoxExtensionsPage(actions: BrowserMenuActions, onBack: () -> Unit) {
    val colors = LocalClintColors.current
    val context = LocalContext.current
    ExtensionMenuOrder.ensureLoaded(context)
    val pinLimit = ClintExtensions.pinnedLimit(LocalConfiguration.current.screenWidthDp)

    FirefoxRow("Extensions Manager", onClick = actions.onOpenExtensionsSettings, leading = { MenuIcon(Icons.Outlined.Extension) }) {
        ExtensionSortButton()
        val pinned = ClintExtensions.buttonPinned
        IconButton(onClick = { ClintExtensions.setExtensionsButtonPinned(!pinned) }, modifier = Modifier.size(36.dp)) {
            Icon(
                if (pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                contentDescription = stringResource(if (pinned) R.string.ext_unpin_button_search_bar else R.string.ext_pin_button_search_bar),
                tint = colors.iconTint,
                modifier = Modifier.size(18.dp)
            )
        }
    }
    FirefoxDivider()
    ExtensionMenuOrder.apply(ClintExtensions.extensions.toList(), emptySet()).forEach { info ->
        val on = info.status == ExtensionStatus.ON
        val action = if (on) ClintExtensions.actionFor(info.id) else null
        val actionable = action != null && action.enabled != false
        val badge = action?.badgeText?.takeIf { it.isNotBlank() }
        val icon = ClintExtensions.icons[info.id]
        FirefoxRow(
            info.name,
            modifier = Modifier.alpha(if (on) 1f else 0.5f),
            onLongClick = { ClintExtensions.setPinned(info.id, info.id !in ClintExtensions.pinnedIds, pinLimit) },
            onClick = {
                ExtensionMenuOrder.markUsed(context, info.id)
                actions.onExtensionClick(info.id, actionable)
            },
            leading = {
                if (icon != null) Image(icon, contentDescription = null, modifier = Modifier.size(24.dp))
                else ExtensionIconTile(info, 24.dp)
            }
        ) {
            if (badge != null) Pill(badge)
        }
    }
    FirefoxDivider()
    FirefoxRow("Extensions", onClick = onBack, leading = { MenuIcon(Icons.AutoMirrored.Outlined.ArrowBack) })
}

@Composable
private fun EntryRow(entry: MenuEntryUi) {
    FirefoxRow(
        entry.label,
        enabled = entry.enabled,
        onLongClick = entry.onLongClick,
        onClick = entry.onClick,
        leading = { MenuIcon(firefoxIcon(entry)) }
    ) {
        val checked = entry.checked
        val badge = entry.badge
        when {
            entry.item == CustomizableMenuItem.EXTENSIONS -> Chevron()
            checked != null -> Pill(if (checked) "On" else "Off")
            badge != null -> Pill(badge)
        }
    }
}

private fun firefoxIcon(entry: MenuEntryUi): ImageVector = when (entry.item) {
    CustomizableMenuItem.NEW_TAB -> Icons.Outlined.Add
    CustomizableMenuItem.NEW_INCOGNITO_TAB -> Icons.Outlined.VisibilityOff
    CustomizableMenuItem.NEW_PROFILE_TAB -> Icons.Outlined.AccountCircle
    CustomizableMenuItem.SHARE -> Icons.Outlined.Share
    CustomizableMenuItem.OPEN_IN_APP -> Icons.Outlined.Apps
    CustomizableMenuItem.CREATE_SHORTCUT -> Icons.Outlined.PushPin
    CustomizableMenuItem.CREATE_FAVORITE -> Icons.Outlined.StarBorder
    CustomizableMenuItem.DOWNLOADS -> Icons.Outlined.FileDownload
    CustomizableMenuItem.MEDIA_CAPTURE -> Icons.Outlined.VideoLibrary
    CustomizableMenuItem.GRABBER -> Icons.Outlined.TravelExplore
    CustomizableMenuItem.EXTENSIONS -> Icons.Outlined.Extension
    CustomizableMenuItem.WEBSITE_BLOCKER -> Icons.Outlined.Block
    CustomizableMenuItem.BOOKMARKS -> Icons.Outlined.Bookmarks
    CustomizableMenuItem.HISTORY -> Icons.Outlined.Schedule
    CustomizableMenuItem.READER_MODE -> Icons.AutoMirrored.Outlined.MenuBook
    CustomizableMenuItem.FIND_IN_PAGE -> Icons.Outlined.Search
    CustomizableMenuItem.TRANSLATE -> Icons.Outlined.Translate
    CustomizableMenuItem.DESKTOP_MODE -> Icons.Outlined.Laptop
    CustomizableMenuItem.DATA_SAVER -> Icons.Outlined.DataSaverOn
    CustomizableMenuItem.DISABLE_DATA_SAVER_FOR_SITE -> Icons.Outlined.DataSaverOff
    CustomizableMenuItem.COOKIES_CONTROL -> Icons.Outlined.Cookie
    else -> entry.icon
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FirefoxRow(
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    textColor: Color? = null,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
    leading: @Composable () -> Unit,
    trailing: @Composable () -> Unit = {}
) {
    val colors = LocalClintColors.current
    Row(
        modifier
            .fillMaxWidth()
            .height(48.dp)
            .combinedClickable(enabled = enabled, onClick = onClick, onLongClick = onLongClick)
            .alpha(if (enabled) 1f else 0.38f)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) { leading() }
        Text(
            label,
            color = textColor ?: colors.popupText,
            fontSize = 16.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(start = 16.dp, end = 8.dp)
        )
        trailing()
    }
}

@Composable
private fun MenuIcon(icon: ImageVector) {
    Icon(icon, contentDescription = null, tint = LocalClintColors.current.iconTint, modifier = Modifier.size(22.dp))
}

@Composable
private fun Pill(text: String) {
    val colors = LocalClintColors.current
    Box(Modifier.clip(CircleShape).background(colors.surfaceVariant).padding(horizontal = 12.dp, vertical = 3.dp)) {
        Text(text, color = colors.popupText, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
private fun Chevron() {
    val colors = LocalClintColors.current
    Box(Modifier.size(24.dp).clip(CircleShape).background(colors.surfaceVariant), contentAlignment = Alignment.Center) {
        Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = colors.popupText, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun FirefoxDivider() {
    HorizontalDivider(color = LocalClintColors.current.divider, modifier = Modifier.padding(vertical = 2.dp))
}

@Composable
private fun ModSettingsDialog(onDismiss: () -> Unit) {
    ClintDialog(
        title = "Mod Settings",
        onDismiss = onDismiss,
        footer = { ClintDialogFooter { ClintDialogButton("Done", onClick = onDismiss) } }
    ) {
        ModSwitch(ModPrefs.TAB_NEXT, "New tab next to current tab", "Open new tabs right after the current tab")
        ModSwitch(ModPrefs.RANGE_SELECT, "Long press to select range", "In tab selection, long press a second tab")
        ModSwitch(ModPrefs.CENTER_MENU, "Center long press menu", "Link and image menu in the middle, with reorder and hide")
    }
}

@Composable
private fun ModSwitch(key: String, title: String, summary: String) {
    val colors = LocalClintColors.current
    val context = LocalContext.current
    var on by remember { mutableStateOf(ModPrefs.get(context, key)) }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surfaceVariant)
            .clickable {
                on = !on
                ModPrefs.set(context, key, on)
            }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Text(summary, color = colors.secondaryText, fontSize = 13.sp)
        }
        ClintSwitch(checked = on)
    }
}
