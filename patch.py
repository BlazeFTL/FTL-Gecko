#!/usr/bin/env python3
import pathlib
import re
import sys

HERE = pathlib.Path(__file__).resolve().parent
ROOT = pathlib.Path(sys.argv[1] if len(sys.argv) > 1 else ".").resolve()
SRC = "app/src/main/java/com/jhaiian/clint/"
RES = "app/src/main/res/"
ADD = HERE / "patch_files"
FILES = {}


def fail(message):
    sys.exit("patch.py: " + message + "\nNothing was changed.")


def read(path):
    if path not in FILES:
        file = ROOT / path
        if not file.is_file():
            fail(f"missing file {path}")
        FILES[path] = file.read_text(encoding="utf-8")
    return FILES[path]


def replace(path, old, new, count=1):
    text = read(path)
    found = text.count(old)
    if found != count:
        fail(f"{path}: expected {count} match(es), found {found} for:\n{old}")
    FILES[path] = text.replace(old, new)


def kt(path, old, new, count=1):
    replace(SRC + path, old, new, count)


def after(path, anchor, extra, count=1):
    kt(path, anchor, anchor + extra, count)


def before(path, anchor, extra, count=1):
    kt(path, anchor, extra + anchor, count)


def imports(path, *names):
    full = SRC + path
    for name in names:
        line = f"import {name}\n"
        if line not in read(full):
            head, sep, tail = FILES[full].partition("\n")
            FILES[full] = head + sep + "\n" + line + tail.lstrip("\n")


def firefox_theme():
    kt("ui/theme/ClintThemeResolver.kt",
       "    val isLight = ThemeMode.isLight(theme)\n    val neutral = ACCENT_PALETTES",
       "    val isLight = ThemeMode.isLight(theme)\n    if (isFirefoxAccent(accent)) return firefoxTheme(accent, isLight)\n    val neutral = ACCENT_PALETTES")
    after("ui/theme/AccentOptions.kt",
          'AccentOption("material_you", R.string.accent_material_you, R.string.accent_material_you_desc),\n',
          '    AccentOption(FIREFOX_ACCENT, R.string.accent_firefox, R.string.accent_firefox_desc),\n'
          '    AccentOption(FIREFOX_RED_ACCENT, R.string.accent_firefox_red, R.string.accent_firefox_desc),\n'
          '    AccentOption(FIREFOX_BLUE_ACCENT, R.string.accent_firefox_blue, R.string.accent_firefox_desc),\n')
    replace(RES + "values/strings.xml",
            '<string name="accent_material_you">Material You</string>\n',
            '<string name="accent_material_you">Material You</string>\n'
            '    <string name="accent_firefox" translatable="false">Firefox Purple</string>\n'
            '    <string name="accent_firefox_red" translatable="false">Firefox Red</string>\n'
            '    <string name="accent_firefox_blue" translatable="false">Firefox Blue</string>\n'
            '    <string name="accent_firefox_desc" translatable="false">Firefox colors and menu. Ignores accent and surface tint</string>\n')


def firefox_menu():
    path = "browser/menu/MenuComposables.kt"
    kt(path,
       "        } else {\n            ClintDropdownMenu(\n                expanded = expanded && currentSnapshot != null,",
       "        } else if (isFirefoxAccent(activity.prefs[AppearancePrefs.ACCENT])) {\n"
       "            FirefoxMenu(expanded, currentSnapshot, actions, popupScrollState, maxMenuHeight) { expanded = false }\n"
       "        } else {\n            ClintDropdownMenu(\n                expanded = expanded && currentSnapshot != null,")
    kt(path, "private fun menuEntryFor(", "internal fun menuEntryFor(")
    imports(path,
            "com.jhaiian.clint.ui.theme.AppearancePrefs",
            "com.jhaiian.clint.ui.theme.isFirefoxAccent")
    kt("browser/menu/ExtensionsMenuPanel.kt",
       "private fun ExtensionSortButton() {",
       "internal fun ExtensionSortButton() {")


def toolbar_defaults():
    path = "browser/toolbar/ToolbarCustomization.kt"
    kt(path, '    NEW_TAB("new_tab", true),\n', "")
    after(path, '    EXTENSIONS("extensions", true),\n', '    NEW_TAB("new_tab", true),\n')
    kt(path, "setOf(ToolbarButton.PROFILE, ToolbarButton.NEW_TAB)", "setOf(ToolbarButton.PROFILE)")
    kt(path,
       "                if (missing in HIDDEN_BY_DEFAULT && anchor >= 0) list.add(anchor, missing) else list.add(missing)\n"
       "            }\n",
       "                if ((missing in HIDDEN_BY_DEFAULT || missing == ToolbarButton.NEW_TAB) && anchor >= 0) list.add(anchor, missing) else list.add(missing)\n"
       "            }\n"
       "            if (list.indexOf(ToolbarButton.NEW_TAB) > list.indexOf(ToolbarButton.MENU)) {\n"
       "                list.remove(ToolbarButton.NEW_TAB)\n"
       "                list.add(list.indexOf(ToolbarButton.TAB_COUNT), ToolbarButton.NEW_TAB)\n"
       "            }\n")


def toolbar_swipe():
    path = "browser/AddressBarComposables.kt"
    text = read(SRC + path)
    drag = "                .draggable(\n                    orientation = Orientation."
    start = text.find(drag + "Horizontal,\n")
    end = text.find(drag + "Vertical,\n")
    if not 0 <= start < end:
        fail(f"{path}: swipe block not found")
    FILES[SRC + path] = text[:start] + text[end:]
    kt(path, "        modifier = modifier.fillMaxWidth().padding(",
       "        modifier = modifier\n            .fillMaxWidth()\n            .tabSwipe(activity)\n            .padding(")
    imports(path, "com.jhaiian.clint.mod.tabSwipe")

    state = "browser/MainUiState.kt"
    after(state, "internal class MainUiState(private val desktopMode: DesktopMode) {\n",
          "\n    val tabSwipe = TabSwipeState()\n")
    imports(state, "com.jhaiian.clint.mod.TabSwipeState")

    screen = "browser/MainScreen.kt"
    before(screen, "        AnimatedVisibility(\n            visible = state.searchOverlayOpen,",
           "        TabSwipeOverlay(activity, state)\n\n")
    imports(screen, "com.jhaiian.clint.mod.TabSwipeOverlay")

    after("browser/webview/ClintWebView.kt", "    private var surfaceComposited = false\n",
          "    val isComposited: Boolean get() = surfaceComposited\n")
    kt("tabs/TabThumbnailCache.kt", "MAX_DIMENSION_PX = 1024", "MAX_DIMENSION_PX = 1600")


def auto_update():
    activity = "browser/MainActivity.kt"
    after(activity, "                overlayContent?.invoke()\n", "                FtlUpdateHost(this@MainActivity)\n")
    imports(activity, "com.jhaiian.clint.mod.FtlUpdateHost")
    manifest = "app/src/main/AndroidManifest.xml"
    replace(manifest, "    </application>",
            '        <receiver android:name=".mod.FtlUpdateReceiver" android:exported="false">\n'
            '            <intent-filter>\n'
            '                <action android:name="android.intent.action.MY_PACKAGE_REPLACED" />\n'
            '            </intent-filter>\n'
            '        </receiver>\n'
            '    </application>')


def extension_startup():
    path = "extensions/ClintExtensions.kt"
    kt(path, "            if (!alreadyInstalled) {\n                toastOnce(",
       "            if (!alreadyInstalled && !UnsignedExtensionStore.knows(appContext, extension.id)) {\n"
       "                toastOnce(")
    after(path, "        buttonPinned = prefs.getBoolean(BUTTON_PINNED_PREF, false)\n",
          "        PinnedCache.load(appContext, pinnedIds, UnsignedExtensionStore.ids(appContext))\n")
    after(path,
          "                if (newId != null && newId != id) UnsignedExtensionStore.remember(appContext, newId, file)\n",
          "                if (newId == null) PinnedCache.failed(id)\n")
    imports(path, "com.jhaiian.clint.mod.PinnedCache")
    after("extensions/UnsignedExtensionStore.kt", "    fun installedId(res: JSONObject?): String? =\n"
          "        res?.takeIf { !it.has(\"error\") }?.optString(\"id\")?.takeIf { it.isNotBlank() }\n",
          "\n    fun ids(context: Context): Set<String> = prefs(context).all.keys.toSet()\n"
          "\n    fun knows(context: Context, id: String): Boolean = prefs(context).contains(id)\n")
    bar = "browser/AddressBarComposables.kt"
    kt(bar, "                    PinnedExtensionButtons(activity, pinnedExtensions.take(pinnedLimit))\n",
       "                    PinnedSlots(pinnedExtensions, isIncognito, pinnedLimit) {\n"
       "                        PinnedExtensionButtons(activity, listOf(it))\n"
       "                    }\n")
    imports(bar, "com.jhaiian.clint.mod.PinnedSlots")


def extension_popup():
    kt("extensions/ExtensionPopupWindow.kt",
       "ExtensionPopupStyle.FULL_SCREEN -> PopupFullScreen(popup)",
       "ExtensionPopupStyle.FULL_SCREEN -> ExtensionScreen(popup)")
    kt("extensions/ExtensionPrefs.kt",
       'EnumPref("extension_popup_style", ExtensionPopupStyle.DIALOG,',
       'EnumPref("extension_popup_style", ExtensionPopupStyle.FULL_SCREEN,')


def switch_thumb():
    kt("ui/ClintSwitch.kt",
       "            checkedThumbColor = colors.onSurface,\n",
       "            checkedThumbColor = colors.onPrimary,\n")


def hold_menu_centered():
    kt("browser/sheets/HoldMenuStore.kt", "prefs.getBoolean(PREF_CENTERED, false)", "prefs.getBoolean(PREF_CENTERED, true)")


def overwrite(path, text):
    read(path)
    FILES[path] = text


def ftl_identity():
    replace("app/build.gradle.kts", 'applicationId = "com.jhaiian.clint.gecko"', 'applicationId = "com.blaze.ftl.gecko"')

    about = "settings/about/AboutScreen.kt"
    kt(about, "https://linktr.ee/jhaiian", "https://github.com/BlazeFTL")
    text = read(SRC + about)
    start = text.find("        AboutCard(stringResource(AboutSettings.COMMUNITY.title)")
    end = text.find("        AboutCard(stringResource(R.string.about_section_contributors)")
    if start < 0 or end < start:
        fail(f"{about}: community cards not found")
    FILES[SRC + about] = text[:start] + text[end:]

    files = list((ROOT / SRC).rglob("*.kt")) + list((ROOT / "app/src").rglob("res/values*/strings.xml"))
    for file in files:
        path = file.relative_to(ROOT).as_posix()
        old = FILES[path] if path in FILES else file.read_text(encoding="utf-8")
        text = old.replace("jhaiian/ClintGecko", "BlazeFTL/FTL-Gecko")
        if path.endswith("strings.xml"):
            text = text.replace(">Exit Clint<", ">Quit FTL Gecko<")
            text = "".join(line if 'name="support_' in line else
                           re.sub(r"(?:\b|(?<=\\n))Clint(?: Gecko)?\b(?! Browser)", "FTL Gecko", line)
                           for line in text.splitlines(True))
            text = text.replace(">jhaiian \\u2197<", ">BlazeFTL \\u2197<")
            if path.endswith("main/res/values/strings.xml"):
                text = re.sub(r'(<string name="about_description">.*?)(</string>)',
                              r"\1 Based on Clint Gecko by jhaiian.\2", text)
        if text != old:
            FILES[path] = text


def vector(color, view=108):
    shift = (view - 108) / 2
    arcs = "".join(
        f'        <path android:pathData="{d}" android:strokeColor="{color}" android:strokeWidth="5"\n'
        '            android:strokeLineCap="round" android:fillColor="#00000000" />\n'
        for d in ("M80.3,44.4 A28,28 0 0 1 63.6,80.3", "M27.7,63.6 A28,28 0 0 1 44.4,27.7"))
    return ('<?xml version="1.0" encoding="utf-8"?>\n'
            '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
            f'    android:width="{view}dp" android:height="{view}dp"\n'
            f'    android:viewportWidth="{view}" android:viewportHeight="{view}">\n'
            f'    <group android:translateX="{shift}" android:translateY="{shift}">\n'
            + arcs +
            f'        <path android:pathData="M61,29 L41,57 H52 L47,79 L67,51 H56 Z" android:fillColor="{color}"\n'
            f'            android:strokeColor="{color}" android:strokeWidth="3" android:strokeLineJoin="round" />\n'
            '    </group>\n</vector>\n')


def ftl_icons():
    for name, color in (("ic_launcher_foreground", "#8B5CF6"), ("ic_launcher_foreground_white", "#FFFFFF"),
                        ("ic_launcher_foreground_cyan", "#38BDF8"), ("ic_launcher_foreground_doom", "#4ADE80")):
        overwrite(RES + f"drawable/{name}.xml", vector(color))
    overwrite(RES + "drawable/ic_clint_logo.xml", vector("#764EDD", 72))
    replace(RES + "values/ic_launcher_bg.xml", '"ic_launcher_bg">#111111<', '"ic_launcher_bg">#160E2E<')


def direct_open():
    path = "browser/webview/ClintWebViewClient.kt"
    kt("downloads/DownloadManagerAppLauncher.kt", "private fun packageNameFor(", "internal fun packageNameFor(")
    before(path, "        when (resolveOpenInAppMode(activity, pageHost)) {\n",
           "        val downloader = PreferenceManager.getDefaultSharedPreferences(activity)[DownloadSettingsKeys.DOWNLOAD_MANAGER]\n"
           "        if (resolveInfo.activityInfo.packageName == packageNameFor(activity, downloader)) {\n"
           "            activity.runOnUiThread { open() }\n"
           "            return\n"
           "        }\n")
    imports(path, "androidx.preference.PreferenceManager", "com.jhaiian.clint.downloads.packageNameFor",
            "com.jhaiian.clint.settings.downloads.DownloadSettingsKeys", "com.jhaiian.clint.util.get")


def tab_tray():
    path = "tabs/TabMenuScreen.kt"
    incognito = """                NewTabButton(
                    text = stringResource(R.string.new_incognito_tab),
                    iconRes = Icons.Filled.VisibilityOff,
                    modifier = Modifier.weight(1f).padding(start = 6.dp),
                    onClick = { activity.onNewIncognitoTab(); onDismiss() }
                )
"""
    normal = """                NewTabButton(
                    text = stringResource(R.string.new_tab),
                    iconRes = Icons.Filled.Add,
                    modifier = Modifier.weight(1f).padding(end = 6.dp),
                    onClick = { activity.onNewTab(); onDismiss() }
                )
"""
    kt(path, normal + incognito,
       incognito.replace("start = 6.dp", "end = 6.dp") + normal.replace("end = 6.dp", "start = 6.dp"))

    text = read(SRC + path)
    start = text.find("        val groupChips: @Composable () -> Unit = {")
    end = text.find("        val quickActions:")
    if start < 0 or end < start:
        fail(f"{path}: group chips block not found")
    FILES[SRC + path] = text[:start] + """        val groupChips: @Composable () -> Unit = {
            val scope = rememberCoroutineScope()
            val tint = LocalClintColors.current.primary
            Row(
                Modifier.fillMaxWidth().padding(end = 8.dp, top = if (buttonsAtBottom) 6.dp else 0.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.weight(1f)) {
                    if (groupsEnabled) TabGroupChipsRow(
                        groups = shownGroups,
                        counts = groupCounts,
                        activeGroupId = activeGroupId,
                        hoverTarget = dragState.hoverTarget,
                        onChipClick = { revealGroup(it.id) },
                        onNewGroup = { editorRequest = TabGroupEditorRequest.CreateWithNewTab(false) },
                        onChipBounds = { id, bounds -> if (bounds == null) dragState.chipBounds.remove(id) else dragState.chipBounds[id] = bounds }
                    )
                }
                Row(
                    Modifier.height(36.dp).clip(RoundedCornerShape(18.dp))
                        .border(1.dp, LocalClintColors.current.divider, RoundedCornerShape(18.dp))
                        .clickable {
                            activity.onNewTab()
                            val manager = activity.tabManager
                            manager.moveTab(manager.activeIndex, manager.tabs.lastIndex)
                            activity.refreshTabStrip()
                            activity.refreshTabGroupBar()
                            onDismiss()
                        }
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.LibraryAdd, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
                    Text("New tab at end", color = LocalClintColors.current.onSurface, fontSize = 13.sp, modifier = Modifier.padding(start = 6.dp))
                }
                IconButton(onClick = { scope.launch { gridState.scrollToItem(0) } }) {
                    Icon(Icons.Filled.KeyboardDoubleArrowUp, contentDescription = "Go to top", tint = tint)
                }
                IconButton(onClick = {
                    scope.launch { gridState.scrollToItem((gridState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)) }
                }) { Icon(Icons.Filled.KeyboardDoubleArrowDown, contentDescription = "Go to bottom", tint = tint) }
            }
        }

""" + text[end:]
    kt(path, "if (groupsEnabled) groupChips()", "groupChips()", 2)
    ui = "androidx.compose."
    imports(path, ui + "foundation.layout.height", ui + "foundation.layout.size", ui + "foundation.layout.padding",
            ui + "foundation.border", ui + "foundation.clickable", ui + "foundation.shape.RoundedCornerShape",
            ui + "ui.draw.clip", ui + "material3.Text", ui + "ui.unit.dp", ui + "ui.unit.sp")
    imports(path, ui + "foundation.layout.Box", ui + "runtime.rememberCoroutineScope", ui + "material3.Icon",
            ui + "material3.IconButton", ui + "material.icons.filled.LibraryAdd",
            ui + "material.icons.filled.KeyboardDoubleArrowUp", ui + "material.icons.filled.KeyboardDoubleArrowDown",
            "kotlinx.coroutines.launch", "com.jhaiian.clint.ui.theme.LocalClintColors",
            "com.jhaiian.clint.browser.delegates.refreshTabStrip",
            "com.jhaiian.clint.browser.delegates.refreshTabGroupBar")


def pin_to_home():
    path = "tabs/TabMenuComponents.kt"
    kt(path, "TabPinMenuButton(preview.isPinned,", "TabPinMenuButton(preview, preview.isPinned,", 2)
    kt(path, "private fun TabPinMenuButton(\n    pinned: Boolean,",
       "private fun TabPinMenuButton(\n    preview: TabPreview,\n    pinned: Boolean,")
    after(path, "                expanded = false; onTogglePin()\n            }\n",
          "            val context = LocalContext.current\n"
          "            val icon = rememberTabFavicon(preview)\n"
          "            ListMenuItem(Icons.Filled.Home, \"Pin to Home Screen\", checked = false) {\n"
          "                expanded = false\n"
          "                pinTabToHome(context, preview.id, if (preview.isIncognito) null else icon)\n"
          "            }\n")
    imports(path, "androidx.compose.material.icons.filled.Home", "com.jhaiian.clint.mod.pinTabToHome")


def background_tabs():
    view = "browser/webview/ClintWebView.kt"
    before(view, "    fun loadUrl(url: String) {\n", """    private var requestedUrl: String? = null
    private var blankReloadedUrl: String? = null
    private var loadGraceUntil = 0L

    fun loadInBackground(url: String) {
        loadUrl(url)
        if (destroyed || !session.isOpen) return
        val grace = 30_000L
        loadGraceUntil = SystemClock.elapsedRealtime() + grace
        sessionDeactivated = false
        sessionActivated = true
        session.setActive(true)
        session.setPriorityHint(GeckoSession.PRIORITY_HIGH)
        ClintGecko.main.postDelayed(detachDeactivateRunnable, grace)
    }

    private fun reloadIfBlank() {
        val url = currentUrl ?: return
        if (destroyed || !session.isOpen || !isWindowActive() || pagePainted || progress < 100) return
        if (!url.startsWith("http") || url == blankReloadedUrl) return
        blankReloadedUrl = url
        session.reload()
    }

""")
    paused = ("        paused = true\n        ClintGecko.clearForeground(this)\n"
              "        if (destroyed || !session.isOpen) return\n"
              "        if (!sessionDeactivated) session.setFocused(false)\n")
    kt(view, paused + "        if (!isMediaPlaying) deactivateSession()\n",
       paused + "        if (!isMediaPlaying && SystemClock.elapsedRealtime() >= loadGraceUntil) deactivateSession()\n")
    after(view, "        coverSurface()\n        paused = false\n", "        postDelayed({ reloadIfBlank() }, 4000)\n")
    before(view, "        if (!pagePainted) showCover()\n        ensureOpen()\n", "        requestedUrl = url\n")
    kt(view, "        val target = currentUrl\n",
       "        val target = currentUrl?.takeUnless { it.isEmpty() || it == \"about:blank\" } ?: requestedUrl\n")
    kt(view, "            state != null -> session.restoreState(state)\n",
       "            state != null && runCatching { state[state.currentIndex].uri }.getOrNull() != \"about:blank\" ->\n"
       "                session.restoreState(state)\n")

    kt("browser/delegates/MainTabDelegate.kt", "    webView.loadUrl(url)\n    webView.onPause()\n",
       "    webView.loadInBackground(url)\n")

    memory = "browser/delegates/MainTabMemoryDelegate.kt"
    kt(memory, "MAX_LIVE_BACKGROUND_TABS = 6", "MAX_LIVE_BACKGROUND_TABS = 12")
    kt(memory, "BACKGROUND_TRIM_KEEP_LIVE = 2", "BACKGROUND_TRIM_KEEP_LIVE = 8")
    kt(memory, "5 * GIB -> 4", "5 * GIB -> 8")
    before(memory, "private var cachedLiveTabBudget = -1\n",
           "private const val IDLE_UNLOAD_MILLIS = 15L * 60L * 1000L\n"
           "private const val IDLE_CHECK_MILLIS = 5L * 60L * 1000L\n"
           "private var idleTrim: Runnable? = null\n")
    kt(memory,
       "        .drop(minOf(keepLive, liveBackgroundTabBudget()))\n        .forEach { it.webView.hibernate() }\n",
       "        .forEachIndexed { index, tab ->\n"
       "            val idle = !tab.isPinned && System.currentTimeMillis() - tab.lastActiveAt >= IDLE_UNLOAD_MILLIS\n"
       "            if (idle || index >= minOf(keepLive, liveBackgroundTabBudget())) tab.webView.hibernate()\n"
       "        }\n"
       "    idleTrim?.let { ClintGecko.main.removeCallbacks(it) }\n"
       "    idleTrim = Runnable { if (!isDestroyed) trimBackgroundTabs() }\n"
       "        .also { ClintGecko.main.postDelayed(it, IDLE_CHECK_MILLIS) }\n")
    imports(memory, "com.jhaiian.clint.browser.webview.ClintGecko")
    kt("browser/MainActivity.kt", "DEEP_BACKGROUND_TRIM_DELAY_MS = 60000L", "DEEP_BACKGROUND_TRIM_DELAY_MS = 900000L")


def home_page():
    home = "browser/home/"
    layout = home + "HomepageLayout.kt"
    kt(layout, "val showQuickActions: Boolean = true,", "val showQuickActions: Boolean = false,")
    kt(layout, "scope.bool(PREF_HOMEPAGE_SHOW_QUICK_ACTIONS, true)", "scope.bool(PREF_HOMEPAGE_SHOW_QUICK_ACTIONS, false)")

    sections = home + "HomeSections.kt"
    before(sections, "private fun Modifier.logoShortcut(", "internal const val FAVORITES_MAX = 15\n\n")
    kt(sections, "    HomeSectionTitle(stringResource(R.string.home_favorites))\n    if (tiles.isEmpty()) {\n",
       "    if (tiles.isEmpty()) {\n")
    kt(sections, "            showAdd = true,\n", "            showAdd = tiles.size < FAVORITES_MAX,\n")

    preview = home + "HomepagePreview.kt"
    text, found = re.subn(r"\n[ \t]*HomeSectionTitle\(stringResource\(R\.string\.home_favorites\)\)(?=\n)", "", read(SRC + preview))
    if found != 1:
        fail(f"{preview}: favorites title not found")
    FILES[SRC + preview] = text
    kt(preview, "private const val PREVIEW_COLUMNS = 3", "private const val PREVIEW_COLUMNS = 5")

    clint = home + "ClintHome.kt"
    kt(clint, "else (gridWidth / tileWidth).toInt().coerceIn(if (isDesktop) 2 else 3, 6)",
       "else if (isDesktop) (gridWidth / tileWidth).toInt().coerceIn(2, 6) else 5")
    after(clint, "    fun commitTiles(updated: List<HomeTile>, icon: Pair<String, Bitmap>? = null) {\n",
          "        if (updated.size > FAVORITES_MAX && updated.size > tiles.size) {\n"
          "            Toast.makeText(context, \"Favorites are full (5x3)\", Toast.LENGTH_SHORT).show()\n"
          "            return\n"
          "        }\n")
    imports(clint, "android.widget.Toast")

    favorite = "browser/delegates/MainFavoriteDelegate.kt"
    after(favorite, "        val tiles = HomeTileStore.load(appContext, tileProfile)\n",
          "        if (tiles.size >= FAVORITES_MAX) {\n"
          "            runOnUiThread { showClintSnackbar(message = \"Favorites are full (5x3)\") }\n"
          "            return@execute\n"
          "        }\n")
    imports(favorite, "com.jhaiian.clint.browser.home.FAVORITES_MAX")


def pinned_order():
    path = "extensions/ClintExtensions.kt"
    after(path, "    var pinnedIds by mutableStateOf<Set<String>>(emptySet())\n        private set\n",
          "    var pinnedOrder by mutableStateOf<List<String>>(emptyList())\n        private set\n")
    after(path, "        pinnedIds = prefs.getStringSet(PINNED_PREF, null)?.toSet().orEmpty()\n",
          "        pinnedOrder = prefs.getString(\"pinned_extensions_order\", null)?.split(',').orEmpty()\n")
    kt(path, "        pinnedIds = next\n",
       "        val order = (pinnedOrder + extensions.map { it.id }).distinct().filter { it in next && it != id }\n"
       "        pinnedOrder = if (pinned) order + id else order\n"
       "        pinnedIds = next\n")
    kt(path, ".edit().putStringSet(PINNED_PREF, next).apply()",
       ".edit().putStringSet(PINNED_PREF, next)\n"
       "            .putString(\"pinned_extensions_order\", pinnedOrder.joinToString(\",\")).apply()")
    kt("browser/AddressBarComposables.kt",
       "        it.id in pinnedIds && it.status == ExtensionStatus.ON && (!isIncognito || it.allowedInPrivate)\n    }\n",
       "        it.id in pinnedIds && it.status == ExtensionStatus.ON && (!isIncognito || it.allowedInPrivate)\n"
       "    }.sortedBy { ClintExtensions.pinnedOrder.indexOf(it.id) }\n")


def long_press_select():
    path = "tabs/TabDragState.kt"
    after(path, "    var gridOriginInRoot: Offset = Offset.Zero\n",
          "    var heldKey by mutableStateOf<String?>(null)\n")
    text = read(SRC + path)
    start = text.find("    .pointerInput(originKey) {\n")
    if start < 0:
        fail(f"{path}: long press drag not found")
    FILES[SRC + path] = text[:start] + """    .pointerInput(originKey) {
        var touchStart = Offset.Zero
        var pressOrigin = Offset.Zero
        var pending = Offset.Zero
        fun release() {
            if (dragState.heldKey == originKey) dragState.heldKey = null
        }
        try {
            detectDragGesturesAfterLongPress(
                onDragStart = { offset ->
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    touchStart = offset
                    pressOrigin = dragState.handleOrigins[originKey] ?: Offset.Zero
                    pending = Offset.Zero
                    if (!dragState.active) {
                        dragState.heldKey = originKey
                        onLongPress()
                    }
                },
                onDrag = { change, amount ->
                    change.consume()
                    if (isLifted()) {
                        dragState.drag(amount)
                        onMove()
                    } else {
                        pending += amount
                        if (pending.getDistance() > viewConfiguration.touchSlop) {
                            val origin = dragState.handleOrigins[originKey] ?: pressOrigin
                            onLift(touchStart + pressOrigin - origin)
                            if (isLifted()) {
                                dragState.drag(pending)
                                onMove()
                            }
                        }
                    }
                },
                onDragEnd = {
                    release()
                    if (isLifted()) onDrop()
                },
                onDragCancel = {
                    release()
                    if (isLifted()) onCancel()
                }
            )
        } finally {
            release()
        }
    }
"""

    path = "tabs/TabMenuScreen.kt"
    kt(path, "longPressDragModifier = if (dragAllowed) {\n",
       "longPressDragModifier = if (dragAllowed || dragState.heldKey == groupCardOriginKey(group.id)) {\n")
    kt(path, "val cardDragModifier = if (dragAllowed) {\n",
       "val cardDragModifier = if (dragAllowed || dragState.heldKey == tabCardOriginKey(preview.id)) {\n")
    kt(path, "onLift = { offset -> dragState.startGroup(",
       "onLift = { offset -> uiState.exitSelectionMode(); dragState.startGroup(")
    kt(path, "onLift = { offset -> dragState.start(tabId,",
       "onLift = { offset -> uiState.exitSelectionMode(); dragState.start(tabId,")


def new_files():
    added = []
    for source in sorted(ADD.rglob("*.kt")):
        target = ROOT / source.relative_to(ADD)
        if target.exists():
            fail(f"{target.relative_to(ROOT)} already exists (already patched?)")
        added.append((source, target))
    if not added:
        fail("patch_files is empty or missing")
    return added


def main():
    added = new_files()
    for step in (firefox_theme, firefox_menu, toolbar_defaults, toolbar_swipe, extension_popup, switch_thumb, hold_menu_centered,
                 direct_open, tab_tray, pin_to_home, background_tabs, home_page, pinned_order, long_press_select, auto_update,
                 extension_startup,
                 ftl_icons, ftl_identity):
        step()
        print("ok", step.__name__)
    for path, text in FILES.items():
        (ROOT / path).write_text(text, encoding="utf-8")
    for source, target in added:
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_bytes(source.read_bytes())
    print(f"patched {len(FILES)} files, added {len(added)}")


main()
