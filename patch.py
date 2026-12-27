#!/usr/bin/env python3
import pathlib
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
       "    val isLight = ThemeMode.isLight(theme)\n    if (accent == FIREFOX_ACCENT) return firefoxTheme(isLight)\n    val neutral = ACCENT_PALETTES")
    after("ui/theme/AccentOptions.kt",
          'AccentOption("material_you", R.string.accent_material_you, R.string.accent_material_you_desc),\n',
          '    AccentOption(FIREFOX_ACCENT, R.string.accent_firefox, R.string.accent_firefox_desc),\n')
    replace(RES + "values/strings.xml",
            '<string name="accent_material_you">Material You</string>\n',
            '<string name="accent_material_you">Material You</string>\n'
            '    <string name="accent_firefox" translatable="false">Original Firefox</string>\n'
            '    <string name="accent_firefox_desc" translatable="false">Firefox colors and menu. Ignores accent and surface tint</string>\n')


def firefox_menu():
    path = "browser/menu/MenuComposables.kt"
    kt(path,
       "        } else {\n            ClintDropdownMenu(\n                expanded = expanded && currentSnapshot != null,",
       "        } else if (activity.prefs[AppearancePrefs.ACCENT] == FIREFOX_ACCENT) {\n"
       "            FirefoxMenu(expanded, currentSnapshot, actions, popupScrollState, maxMenuHeight) { expanded = false }\n"
       "        } else {\n            ClintDropdownMenu(\n                expanded = expanded && currentSnapshot != null,")
    kt(path, "private fun menuEntryFor(", "internal fun menuEntryFor(")
    imports(path,
            "com.jhaiian.clint.ui.theme.AppearancePrefs",
            "com.jhaiian.clint.ui.theme.FIREFOX_ACCENT")
    kt("browser/menu/ExtensionsMenuPanel.kt",
       "private fun ExtensionSortButton() {",
       "internal fun ExtensionSortButton() {")


def pinned_icons_and_limit():
    path = "browser/AddressBarComposables.kt"
    kt(path,
       "val bitmap = ClintExtensions.actionIcons[info.id] ?: ClintExtensions.icons[info.id]",
       "val bitmap = key(info.id) { rememberActionIcon(action) }\n"
       "            ?: ClintExtensions.actionIcons[info.id] ?: ClintExtensions.icons[info.id]")
    imports(path,
            "androidx.compose.runtime.key",
            "com.jhaiian.clint.extensions.rememberActionIcon")
    kt("extensions/ClintExtensions.kt",
       "screenWidthDp >= 600 -> 4\n        else -> 2",
       "screenWidthDp >= 600 -> 4\n        else -> 3")


def new_tab_button():
    path = "browser/toolbar/ToolbarCustomization.kt"
    after(path, '    EXTENSIONS("extensions", true),\n', '    NEW_TAB("new_tab", true),\n')
    after(path, "    ToolbarButton.EXTENSIONS -> Icons.Filled.Extension\n",
          "    ToolbarButton.NEW_TAB -> Icons.Filled.Add\n")
    after(path, "    ToolbarButton.EXTENSIONS -> R.string.ext_title\n",
          "    ToolbarButton.NEW_TAB -> R.string.new_tab\n")
    kt(path,
       "if (missing == ToolbarButton.PROFILE && anchor >= 0) list.add(anchor, missing) else list.add(missing)",
       "if (missing == ToolbarButton.NEW_TAB) list.add(list.indexOf(ToolbarButton.EXTENSIONS) + 1, missing)\n"
       "                else if (missing == ToolbarButton.PROFILE && anchor >= 0) list.add(anchor, missing)\n"
       "                else list.add(missing)")
    path = "browser/AddressBarComposables.kt"
    before(path, "                ToolbarButton.PROFILE -> {\n",
           "                ToolbarButton.NEW_TAB -> {\n"
           "                    Box(\n"
           "                        contentAlignment = Alignment.Center,\n"
           "                        modifier = Modifier\n"
           "                            .padding(start = 10.dp)\n"
           "                            .size(34.dp)\n"
           "                            .clip(RoundedCornerShape(8.dp))\n"
           "                            .clickable { if (isIncognito) activity.onNewIncognitoTab() else activity.onNewTab() }\n"
           "                    ) {\n"
           "                        Icon(\n"
           "                            imageVector = Icons.Filled.Add,\n"
           "                            contentDescription = stringResource(R.string.new_tab),\n"
           "                            tint = colors.iconTint,\n"
           "                            modifier = Modifier.size(22.dp)\n"
           "                        )\n"
           "                    }\n"
           "                }\n")
    imports(path, "androidx.compose.material.icons.filled.Add")


def extension_popup():
    path = "extensions/ExtensionPopupHost.kt"
    after(path,
          "    var dialog by mutableStateOf<JsDialogRequest?>(null)\n        private set\n",
          "\n    var select by mutableStateOf<SelectPickerRequest?>(null)\n        private set\n"
          "\n    fun dismissSelect(request: SelectPickerRequest) {\n"
          "        request.onCancel?.invoke()\n"
          "        if (select === request) select = null\n"
          "    }\n")
    after(path, "        dialog?.cancel()\n        dialog = null\n",
          "        select?.onCancel?.invoke()\n        select = null\n")
    after(path, "        session.open(ClintGecko.runtime)\n", "        session.setActive(true)\n")
    before(path,
           "        override fun onFilePrompt(",
           """        override fun onChoicePrompt(session: GeckoSession, prompt: GeckoSession.PromptDelegate.ChoicePrompt): GeckoResult<GeckoSession.PromptDelegate.PromptResponse>? {
            val current = popup
            if (current == null || current.session !== session) return GeckoResult.fromValue(prompt.dismiss())
            val multiple = prompt.type == GeckoSession.PromptDelegate.ChoicePrompt.Type.MULTIPLE
            val options = prompt.choices.flatMap { choice ->
                val children = choice.items
                if (children != null) {
                    children.filter { !it.separator }.map {
                        SelectPickerOption(it.id, it.label.orEmpty(), it.selected, it.disabled || choice.disabled, choice.label.orEmpty())
                    }
                } else if (choice.separator) {
                    emptyList()
                } else {
                    listOf(SelectPickerOption(choice.id, choice.label.orEmpty(), choice.selected, choice.disabled, null))
                }
            }
            val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
            var done = false
            select?.onCancel?.invoke()
            select = SelectPickerRequest(
                id = "extension",
                title = prompt.title.orEmpty(),
                options = options,
                multiple = multiple,
                webView = WeakReference<ClintWebView>(null),
                onApply = { values ->
                    if (!done) {
                        done = true
                        result.complete(if (multiple) prompt.confirm(values.toTypedArray()) else prompt.confirm(values.first()))
                    }
                },
                onCancel = {
                    if (!done) {
                        done = true
                        result.complete(prompt.dismiss())
                    }
                }
            )
            return result
        }

""")
    imports(path,
            "com.jhaiian.clint.browser.dialogs.SelectPickerOption",
            "com.jhaiian.clint.browser.dialogs.SelectPickerRequest",
            "com.jhaiian.clint.browser.webview.ClintWebView",
            "java.lang.ref.WeakReference")

    path = "extensions/ExtensionHost.kt"
    after(path,
          "        JsDialog(request) { ExtensionPopupHost.dismissDialog(request) }\n    }\n",
          "    ExtensionPopupHost.select?.let { request ->\n"
          "        SelectPickerDialog(request) { ExtensionPopupHost.dismissSelect(request) }\n"
          "    }\n")
    after(path,
          "    val close = { ExtensionPopupHost.close() }\n    val noRipple = remember { MutableInteractionSource() }\n",
          "    val context = LocalContext.current\n"
          "    var wide by remember { mutableStateOf(ModPrefs.get(context, ModPrefs.FULL_POPUP)) }\n"
          "    val full = popup.fullScreen || wide\n")
    kt(path, "if (popup.fullScreen) Modifier\n", "if (full) Modifier\n")
    kt(path, "RoundedCornerShape(if (popup.fullScreen) 0.dp else 24.dp)", "RoundedCornerShape(if (full) 0.dp else 24.dp)")
    kt(path, "modifier = if (popup.fullScreen) {", "modifier = if (full) {")
    before(path, "                        IconButton(onClick = close) {\n",
           "                        if (!popup.fullScreen) {\n"
           "                            IconButton(onClick = { wide = !wide; ModPrefs.set(context, ModPrefs.FULL_POPUP, wide) }) {\n"
           "                                Icon(\n"
           "                                    if (wide) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,\n"
           '                                    contentDescription = "Full screen",\n'
           "                                    tint = colors.iconTint\n"
           "                                )\n"
           "                            }\n"
           "                        }\n")
    after(path, "                                setSession(popup.session)\n",
          "                                setOnTouchListener { view, event ->\n"
          "                                    if (event.actionMasked == android.view.MotionEvent.ACTION_DOWN) {\n"
          "                                        view.parent?.requestDisallowInterceptTouchEvent(true)\n"
          "                                    }\n"
          "                                    false\n"
          "                                }\n")
    imports(path,
            "androidx.compose.material.icons.filled.Fullscreen",
            "androidx.compose.material.icons.filled.FullscreenExit",
            "com.jhaiian.clint.browser.dialogs.SelectPickerDialog",
            "com.jhaiian.clint.mod.ModPrefs")


def tabs_next_to_current():
    path = "tabs/TabManager.kt"
    kt(path,
       "    fun add(tab: BrowserTab): Int {\n        touchActive()\n        tabs.add(tab)\n",
       "    private val spawnedFrom = HashMap<String, String>()\n\n"
       "    private fun insertionIndex(tab: BrowserTab, afterId: String?, background: Boolean): Int {\n"
       "        val anchorId = afterId ?: return tabs.size\n"
       "        val anchor = indexOf(anchorId)\n"
       "        if (anchor < 0 || tabs[anchor].isIncognito != tab.isIncognito) return tabs.size\n"
       "        var index = anchor + 1\n"
       "        if (background) {\n"
       "            while (index < tabs.size && spawnedFrom[tabs[index].id] == anchorId) index++\n"
       "            spawnedFrom[tab.id] = anchorId\n"
       "        }\n"
       "        return index\n"
       "    }\n\n"
       "    fun add(tab: BrowserTab, afterId: String? = null): Int {\n        touchActive()\n"
       "        tabs.add(insertionIndex(tab, afterId, false), tab)\n")
    kt(path,
       "    fun addInBackground(tab: BrowserTab): Int {\n        tabs.add(tab)\n        normalizeGroups()\n",
       "    fun addInBackground(tab: BrowserTab, afterId: String? = null): Int {\n"
       "        val activeTabId = activeTab?.id\n"
       "        tabs.add(insertionIndex(tab, afterId, true), tab)\n"
       "        normalizeGroups(activeTabId)\n")

    path = "browser/delegates/MainTabDelegate.kt"
    kt(path,
       "tabManager.addInBackground(tab)\n    bindTab(tab)\n    webView.loadUrl(url)",
       "tabManager.addInBackground(tab, nextToAnchor(openerTabId))\n    bindTab(tab)\n    webView.loadUrl(url)")
    kt(path,
       "tabManager.addInBackground(tab)\n    bindTab(tab)\n    popupWindow.accept()",
       "tabManager.addInBackground(tab, nextToAnchor(openerTabId))\n    bindTab(tab)\n    popupWindow.accept()")
    kt(path,
       "val index = tabManager.add(tab)\n    bindTab(tab, onCloseWindow",
       "val index = tabManager.add(tab, nextToAnchor(openerTabId))\n    bindTab(tab, onCloseWindow")
    before(path, "internal fun MainActivity.activeProfileId(): String",
           "private fun MainActivity.nextToAnchor(openerTabId: String?): String? =\n"
           "    if (ModPrefs.get(this, ModPrefs.TAB_NEXT)) tabManager.find(openerTabId)?.id ?: tabManager.activeTab?.id else null\n\n")
    imports(path, "com.jhaiian.clint.mod.ModPrefs")


def range_selection():
    path = "tabs/TabMenuUiState.kt"
    kt(path,
       "    fun toggleSelected(tabId: String) {\n",
       "    private var anchorId: String? = null\n\n"
       "    fun selectRange(tabId: String, orderedIds: List<String>) {\n"
       "        val to = orderedIds.indexOf(tabId)\n"
       "        var from = anchorId?.takeIf { it in selectedIds }?.let { orderedIds.indexOf(it) } ?: -1\n"
       "        if (from < 0) from = orderedIds.indexOfLast { it in selectedIds }\n"
       "        if (to < 0 || from < 0) {\n"
       "            setSelected(listOf(tabId), true)\n"
       "        } else {\n"
       "            setSelected(orderedIds.subList(minOf(from, to), maxOf(from, to) + 1), true)\n"
       "        }\n"
       "        anchorId = tabId\n"
       "    }\n\n"
       "    fun toggleSelected(tabId: String) {\n        anchorId = tabId\n")
    after(path, "    fun enterSelectionMode(tabId: String) {\n", "        anchorId = tabId\n")

    path = "tabs/TabMenuScreen.kt"
    kt(path,
       "onEnterSelection = { uiState.enterSelectionMode(preview.id) },",
       "onEnterSelection = {\n"
       "                                                            if (!uiState.selectionMode) {\n"
       "                                                                uiState.enterSelectionMode(preview.id)\n"
       "                                                            } else if (ModPrefs.get(activity, ModPrefs.RANGE_SELECT)) {\n"
       "                                                                uiState.selectRange(preview.id, renderList.mapNotNull { (it as? TabMenuItem.Tab)?.preview?.id })\n"
       "                                                            }\n"
       "                                                        },",
       count=2)
    imports(path, "com.jhaiian.clint.mod.ModPrefs")
    kt("tabs/TabMenuComponents.kt",
       "({ if (!selectionMode) onEnterSelection() })",
       "({ onEnterSelection() })",
       count=2)


def long_press_menu():
    for path in ("browser/sheets/LinkLongPressSheet.kt", "browser/sheets/ImageLongPressSheet.kt"):
        kt(path,
           "    ModalBottomSheet(\n        onDismissRequest = onDismiss,",
           "    LongPressContainer(\n        onDismissRequest = onDismiss,")
        kt(path,
           "Column(Modifier.fillMaxWidth().widthIn(max = LongPressContentMaxWidth).padding(bottom = 8.dp)) {",
           "ReorderColumn(Modifier.fillMaxWidth().widthIn(max = LongPressContentMaxWidth).padding(bottom = 8.dp)) {")
    path = "browser/sheets/LongPressSheetComponents.kt"
    kt(path,
       "    val colors = LocalClintColors.current\n    Row(\n        Modifier.fillMaxWidth().height(56.dp).clickable(onClick = onClick).padding(horizontal = 16.dp),",
       "    val colors = LocalClintColors.current\n    val order = LocalLongPressOrder.current\n    Row(\n"
       "        Modifier.layoutId(text).fillMaxWidth().height(56.dp).clickable(enabled = order?.editing != true, onClick = onClick).padding(horizontal = 16.dp),")
    kt(path,
       "modifier = Modifier.padding(start = 14.dp))\n",
       "modifier = Modifier.weight(1f).padding(start = 14.dp))\n"
       "        if (order?.editing == true) LongPressEditControls(order, text)\n")
    imports(path, "androidx.compose.ui.layout.layoutId")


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
    for step in (firefox_theme, firefox_menu, pinned_icons_and_limit, new_tab_button,
                 extension_popup, tabs_next_to_current, range_selection, long_press_menu):
        step()
        print("ok", step.__name__)
    for path, text in FILES.items():
        (ROOT / path).write_text(text, encoding="utf-8")
    for source, target in added:
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_bytes(source.read_bytes())
    print(f"patched {len(FILES)} files, added {len(added)}")


main()
