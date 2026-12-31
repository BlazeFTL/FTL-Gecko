package com.jhaiian.clint.mod

import android.graphics.Bitmap
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.AndroidUiDispatcher
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.jhaiian.clint.browser.AddressBarPosition
import com.jhaiian.clint.browser.AddressBarRow
import com.jhaiian.clint.browser.MainActivity
import com.jhaiian.clint.browser.MainUiState
import com.jhaiian.clint.browser.delegates.isIncognitoLocked
import com.jhaiian.clint.browser.home.isClintHomeUrl
import com.jhaiian.clint.tabs.BrowserTab
import com.jhaiian.clint.tabs.TabThumbnailCache
import com.jhaiian.clint.ui.theme.LocalClintColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private val LocalSwipePreview = compositionLocalOf { false }

internal class SwipePage(val id: String, val title: String, val address: String, val isIncognito: Boolean) {
    var image by mutableStateOf<Bitmap?>(null)
}

internal class TabSwipeState {
    var offset by mutableFloatStateOf(0f)
        private set
    var current by mutableStateOf<SwipePage?>(null)
        private set
    var previous by mutableStateOf<SwipePage?>(null)
        private set
    var next by mutableStateOf<SwipePage?>(null)
        private set
    private var dragging by mutableStateOf(false)
    private var timedOut by mutableStateOf(false)
    var rowBounds by mutableStateOf(Rect.Zero)
    var gap = 0f
    var flingVelocity = 0f
    private var job: Job? = null
    private var pendingDirection = 0

    val visible: Boolean get() = dragging && (current?.image != null || timedOut)

    fun prepare(activity: MainActivity) {
        finish(activity)
        val manager = activity.tabManager
        val indices = manager.tabs.indices.filter { !manager.isGhostTab(manager.tabs[it]) }
        val position = indices.indexOf(manager.activeIndex)
        if (position < 0) return
        val tab = manager.tabs[indices[position]]
        val ui = activity.uiState
        val address = if (ui.addressBarPosition == AddressBarPosition.BOTTOM) ui.addressBarTextBottom else ui.addressBarTextTop
        val page = SwipePage(tab.id, tab.title, address, tab.isIncognito)
        if (ui.isHomePage) page.image = TabThumbnailCache.peek(tab.id)
        else tab.webView.captureBitmap { bitmap -> if (bitmap != null) page.image = bitmap }
        current = page
        previous = indices.getOrNull(position - 1)?.let { neighbor(activity, manager.tabs[it]) }
        next = indices.getOrNull(position + 1)?.let { neighbor(activity, manager.tabs[it]) }
    }

    private fun neighbor(activity: MainActivity, tab: BrowserTab): SwipePage {
        val url = tab.webView.url ?: tab.url
        val page = SwipePage(tab.id, tab.title, if (isClintHomeUrl(url)) "" else url, tab.isIncognito)
        if (tab.isIncognito && activity.isIncognitoLocked()) return page
        page.image = TabThumbnailCache.peek(tab.id)
        if (page.image == null) {
            val context = activity.applicationContext
            activity.lifecycleScope.launch {
                val stored = withContext(Dispatchers.IO) { TabThumbnailCache.get(context, page.id) }
                if (page.image == null) page.image = stored
            }
        }
        return page
    }

    fun begin(activity: MainActivity) {
        if (current == null) prepare(activity)
        val page = current ?: return
        offset = 0f
        timedOut = false
        dragging = true
        activity.lifecycleScope.launch {
            delay(90)
            if (current !== page) return@launch
            if (page.image == null) page.image = TabThumbnailCache.peek(page.id)
            timedOut = true
        }
    }

    fun drag(delta: Float) {
        if (!dragging) return
        val target = offset + delta
        val blocked = (target < 0f && next == null) || (target > 0f && previous == null)
        val limit = rowBounds.width + gap
        offset = (offset + if (blocked) delta * 0.2f else delta).coerceIn(-limit, limit)
    }

    fun release(activity: MainActivity, velocity: Float) {
        if (!dragging) return
        val width = rowBounds.width
        val direction = when {
            next != null && offset < 0f && velocity < flingVelocity &&
                (offset < -width * 0.3f || velocity < -flingVelocity) -> -1
            previous != null && offset > 0f && velocity > -flingVelocity &&
                (offset > width * 0.3f || velocity > flingVelocity) -> 1
            else -> 0
        }
        val limit = width + gap
        pendingDirection = direction
        job = activity.lifecycleScope.launch(AndroidUiDispatcher.Main) {
            animate(
                initialValue = offset,
                targetValue = direction * limit,
                initialVelocity = velocity,
                animationSpec = spring(Spring.DampingRatioNoBouncy, 700f, 1f)
            ) { value, _ -> offset = value.coerceIn(-limit, limit) }
            if (direction != 0) {
                pendingDirection = 0
                activity.onSwipeTabChange(direction)
                val view = activity.tabManager.activeTab?.webView
                withTimeoutOrNull(500) {
                    do {
                        delay(32)
                    } while (view?.isComposited == false)
                }
                delay(48)
            }
            reset()
        }
    }

    private fun finish(activity: MainActivity) {
        job?.cancel()
        job = null
        val direction = pendingDirection
        pendingDirection = 0
        reset()
        if (direction != 0) activity.onSwipeTabChange(direction)
    }

    private fun reset() {
        dragging = false
        timedOut = false
        offset = 0f
        current = null
        previous = null
        next = null
    }
}

@Composable
internal fun Modifier.tabSwipe(activity: MainActivity): Modifier {
    if (LocalSwipePreview.current) return this
    val swipe = activity.uiState.tabSwipe
    with(LocalDensity.current) {
        swipe.gap = 32.dp.toPx()
        swipe.flingVelocity = 400.dp.toPx()
    }
    return onGloballyPositioned { swipe.rowBounds = it.boundsInRoot() }
        .pointerInput(activity) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                swipe.prepare(activity)
            }
        }
        .draggable(
            orientation = Orientation.Horizontal,
            state = rememberDraggableState { swipe.drag(it) },
            onDragStarted = { swipe.begin(activity) },
            onDragStopped = { velocity -> swipe.release(activity, velocity) }
        )
}

@Composable
internal fun TabSwipeOverlay(activity: MainActivity, state: MainUiState) {
    val swipe = state.tabSwipe
    if (!swipe.visible) return
    val current = swipe.current ?: return
    val colors = LocalClintColors.current
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val screen = constraints.maxHeight
        val status = state.statusBarInsetPx
        val topBar = state.topBarFullHeightPx
        val pageTop = if (topBar > status) status + ((1f - state.topBarFraction) * (topBar - status)).toInt() else status
        val pageBottom = screen - maxOf(
            state.systemNavInsetPx,
            (state.bottomBarFullHeightPx * (1f - state.bottomBarFraction)).toInt()
        )
        val rowTop = swipe.rowBounds.top.toInt()
        val rowBottom = swipe.rowBounds.bottom.toInt()
        val atTop = rowTop < screen / 2
        val join = with(density) { 8.dp.roundToPx() }
        val bands = when {
            atTop && pageTop - rowBottom <= join -> listOf(rowTop to pageBottom)
            !atTop && rowTop - pageBottom <= join -> listOf(pageTop to rowBottom)
            else -> listOf(pageTop to pageBottom, rowTop to rowBottom)
        }
        bands.forEach { (top, bottom) ->
            if (bottom > top) Box(
                Modifier
                    .offset { IntOffset(0, top) }
                    .fillMaxWidth()
                    .height(with(density) { (bottom - top).toDp() })
                    .clipToBounds()
                    .background(colors.surface)
            ) {
                listOf(-1 to swipe.previous, 0 to current, 1 to swipe.next).forEach { (slot, page) ->
                    if (page != null) key(page.id) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .graphicsLayer { translationX = swipe.offset + slot * (size.width + swipe.gap) }
                                .background(colors.background)
                                .border(1.dp, colors.divider)
                                .clipToBounds()
                        ) {
                            if (pageTop >= top && pageBottom <= bottom && pageBottom > pageTop) {
                                PagePreview(page, pageTop - top, pageBottom - pageTop)
                            }
                            if (rowTop >= top && rowBottom <= bottom) {
                                BarPreview(activity, state, page, rowTop - top, rowBottom - rowTop, atTop)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PagePreview(page: SwipePage, y: Int, height: Int) {
    val colors = LocalClintColors.current
    Box(
        Modifier
            .offset { IntOffset(0, y) }
            .fillMaxWidth()
            .height(with(LocalDensity.current) { height.toDp() })
            .clipToBounds()
    ) {
        val bitmap = page.image
        if (bitmap != null) {
            Image(
                bitmap = remember(bitmap) { bitmap.asImageBitmap() },
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                alignment = Alignment.TopCenter,
                contentScale = ContentScale.FillWidth
            )
        } else {
            Text(
                page.title,
                color = colors.secondaryText,
                fontSize = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.Center).padding(horizontal = 24.dp)
            )
        }
    }
}

@Composable
private fun BarPreview(activity: MainActivity, state: MainUiState, page: SwipePage, y: Int, height: Int, atTop: Boolean) {
    Box(
        Modifier
            .offset { IntOffset(0, y) }
            .fillMaxWidth()
            .height(with(LocalDensity.current) { height.toDp() })
            .background(LocalClintColors.current.surface)
    ) {
        CompositionLocalProvider(LocalSwipePreview provides true) {
            AddressBarRow(
                activity = activity,
                isIncognito = page.isIncognito,
                addressBarText = page.address,
                isSecure = page.address.startsWith("https://"),
                tabCountText = state.tabCountText,
                isMediaCaptureEnabled = state.isMediaCaptureEnabled,
                activeTabId = page.id,
                onAddressBarClick = {},
                onTabCountClick = {},
                onMediaCaptureClick = {},
                onSwipeTabChange = { false },
                showHomeButton = state.showHomeButton,
                homeButtonOnRight = !atTop && state.homeButtonOnRight,
                stripUrlScheme = state.stripUrlScheme,
                isBottomBar = !atTop
            )
        }
    }
}
