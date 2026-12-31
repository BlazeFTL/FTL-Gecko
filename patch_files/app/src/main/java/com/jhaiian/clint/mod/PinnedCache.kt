package com.jhaiian.clint.mod

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.SystemClock
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.jhaiian.clint.extensions.ClintExtensions
import com.jhaiian.clint.extensions.ExtensionInfo
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val PREFS = "ftl_pinned"
private const val CLICK_WINDOW_MS = 8000L

internal class CachedPin(val name: String, val icon: ImageBitmap, val allowedInPrivate: Boolean)

internal object PinnedCache {
    private val pins = mutableStateMapOf<String, CachedPin>()
    private var restoring by mutableStateOf(emptySet<String>())
    private var queuedId: String? = null
    private var queuedAt = 0L

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun iconFile(context: Context, id: String) =
        File(context.filesDir, "pinned_${Integer.toHexString(id.hashCode())}.png")

    fun load(context: Context, pinned: Set<String>, unsigned: Set<String>) {
        restoring = unsigned
        val prefs = prefs(context)
        pinned.forEach { id ->
            val name = prefs.getString(id, null) ?: return@forEach
            val bitmap = BitmapFactory.decodeFile(iconFile(context, id).path) ?: return@forEach
            pins[id] = CachedPin(name, bitmap.asImageBitmap(), prefs.getBoolean("private:$id", false))
        }
    }

    suspend fun save(context: Context, info: ExtensionInfo, icon: ImageBitmap) {
        withContext(Dispatchers.IO) {
            runCatching {
                iconFile(context, info.id).outputStream().use {
                    icon.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
                }
                prefs(context).edit()
                    .putString(info.id, info.name)
                    .putBoolean("private:${info.id}", info.allowedInPrivate)
                    .apply()
            }
        }
    }

    fun failed(id: String) {
        restoring = restoring - id
    }

    fun placeholder(id: String): CachedPin? {
        val pending = !ClintExtensions.loaded || id in restoring
        return if (pending && ClintExtensions.extensions.none { it.id == id }) pins[id] else null
    }

    fun queueClick(id: String) {
        queuedId = id
        queuedAt = SystemClock.uptimeMillis()
    }

    fun takeClick(id: String): Boolean {
        if (queuedId != id) return false
        queuedId = null
        return SystemClock.uptimeMillis() - queuedAt < CLICK_WINDOW_MS
    }
}

private class PinnedSlot(val id: String, val info: ExtensionInfo?, val cached: CachedPin?)

@Composable
internal fun PinnedSlots(
    live: List<ExtensionInfo>,
    isIncognito: Boolean,
    limit: Int,
    button: @Composable (ExtensionInfo) -> Unit
) {
    val context = LocalContext.current.applicationContext
    val slots = ClintExtensions.pinnedIds
        .sortedBy { ClintExtensions.pinnedOrder.indexOf(it) }
        .mapNotNull { id ->
            val info = live.firstOrNull { it.id == id }
            val cached = if (info == null) {
                PinnedCache.placeholder(id)?.takeIf { !isIncognito || it.allowedInPrivate }
            } else {
                null
            }
            if (info != null || cached != null) PinnedSlot(id, info, cached) else null
        }
        .take(limit)
    slots.forEach { slot ->
        key(slot.id) {
            val info = slot.info
            val cached = slot.cached
            if (info != null) {
                val icon = ClintExtensions.actionIcons[info.id] ?: ClintExtensions.icons[info.id]
                LaunchedEffect(icon) {
                    if (icon != null) PinnedCache.save(context, info, icon)
                }
                val ready = ClintExtensions.actionFor(info.id) != null
                LaunchedEffect(ready) {
                    if (ready && PinnedCache.takeClick(info.id)) ClintExtensions.clickAction(info.id)
                }
                button(info)
            } else if (cached != null) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .padding(start = 10.dp)
                        .size(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { PinnedCache.queueClick(slot.id) }
                ) {
                    Image(bitmap = cached.icon, contentDescription = cached.name, modifier = Modifier.size(22.dp))
                }
            }
        }
    }
}
