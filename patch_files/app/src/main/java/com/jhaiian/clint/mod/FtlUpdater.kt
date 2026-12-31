package com.jhaiian.clint.mod

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.TextView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.withResumed
import com.jhaiian.clint.R
import com.jhaiian.clint.browser.MainActivity
import com.jhaiian.clint.ui.ClintDialog
import com.jhaiian.clint.ui.ClintDialogButton
import com.jhaiian.clint.ui.theme.LocalClintColors
import io.noties.markwon.Markwon
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

private const val RELEASE_API = "https://api.github.com/repos/BlazeFTL/FTL-Gecko/releases/latest"
private const val PREFS = "ftl_update"
private const val KEY_CHECKED = "checked_at"
private const val KEY_IGNORED = "ignored_version"
private const val KEY_INSTALLING = "installing_version"
private const val WEEK_MS = 7L * 24 * 60 * 60 * 1000
private const val RETRY_MS = 60L * 60 * 1000
private const val APK_NAME = "ftl_update.apk"
private const val CHANNEL = "ftl_update"
private const val NOTIFICATION_ID = 46001

private enum class Step { OFFER, DOWNLOADING, FAILED }

private data class FtlRelease(
    val version: String,
    val notes: String,
    val url: String,
    val size: Long,
    val date: String
)

private val client = OkHttpClient()
private var failedAt = 0L

private fun Context.updatePrefs() = getSharedPreferences(PREFS, Context.MODE_PRIVATE)

private fun Context.installedVersion(): String = packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()

private fun isNewer(remote: String, local: String): Boolean {
    val a = remote.split('.').map { it.toIntOrNull() ?: 0 }
    val b = local.split('.').map { it.toIntOrNull() ?: 0 }
    for (i in 0 until maxOf(a.size, b.size)) {
        val difference = a.getOrElse(i) { 0 } - b.getOrElse(i) { 0 }
        if (difference != 0) return difference > 0
    }
    return false
}

private fun fetchRelease(): FtlRelease? {
    val request = Request.Builder().url(RELEASE_API).header("Accept", "application/vnd.github+json").build()
    return client.newCall(request).execute().use { response ->
        if (response.code == 404) return null
        if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
        val json = JSONObject(response.body.string())
        val assets = json.getJSONArray("assets")
        val files = (0 until assets.length()).map { assets.getJSONObject(it) }
        val asset = Build.SUPPORTED_ABIS.firstNotNullOfOrNull { abi ->
            files.firstOrNull { it.getString("name").endsWith("-$abi.apk") }
        } ?: return null
        val body = if (json.isNull("body")) "" else json.getString("body")
        FtlRelease(
            version = json.getString("tag_name").removePrefix("v"),
            notes = body.substringBefore("## SHA-256")
                .replace(Regex("<!--.*?-->", RegexOption.DOT_MATCHES_ALL), "")
                .trim(),
            url = asset.getString("browser_download_url"),
            size = asset.getLong("size"),
            date = json.optString("published_at").substringBefore('T')
        )
    }
}

private suspend fun dueRelease(context: Context): FtlRelease? = withContext(Dispatchers.IO) {
    val prefs = context.updatePrefs()
    val now = System.currentTimeMillis()
    if (now - prefs.getLong(KEY_CHECKED, 0L) in 0L until WEEK_MS) return@withContext null
    if (now - failedAt in 0L until RETRY_MS) return@withContext null
    try {
        val release = fetchRelease()
        if (release != null && isNewer(release.version, context.installedVersion()) &&
            release.version != prefs.getString(KEY_IGNORED, null)
        ) {
            release
        } else {
            prefs.edit().putLong(KEY_CHECKED, now).apply()
            null
        }
    } catch (_: Exception) {
        failedAt = now
        null
    }
}

private fun apkFile(context: Context) = File(File(context.cacheDir, "updates").apply { mkdirs() }, APK_NAME)

private suspend fun download(context: Context, release: FtlRelease, onProgress: (Float) -> Unit): File =
    withContext(Dispatchers.IO) {
        val file = apkFile(context)
        if (file.length() != release.size) {
            client.newCall(Request.Builder().url(release.url).build()).execute().use { response ->
                if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                response.body.byteStream().use { input ->
                    file.outputStream().use { output ->
                        val buffer = ByteArray(65536)
                        var total = 0L
                        while (true) {
                            ensureActive()
                            val count = input.read(buffer)
                            if (count < 0) break
                            output.write(buffer, 0, count)
                            total += count
                            onProgress(total.toFloat() / release.size)
                        }
                    }
                }
            }
        }
        val info = context.packageManager.getPackageArchiveInfo(file.path, 0)
        if (file.length() != release.size || info == null || info.packageName != context.packageName ||
            info.versionName != release.version
        ) {
            file.delete()
            throw IOException("Downloaded APK is invalid")
        }
        file
    }

private fun install(activity: MainActivity, apk: File, version: String) {
    activity.updatePrefs().edit().putString(KEY_INSTALLING, version).apply()
    val uri = FileProvider.getUriForFile(activity, "${activity.packageName}.fileprovider", apk)
    activity.startActivity(
        Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    )
}

private fun notifyUpdate(context: Context, title: String, text: String, target: Intent) {
    runCatching {
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "App updates", NotificationManager.IMPORTANCE_DEFAULT)
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification_24)
            .setContentTitle(title)
            .setContentText(text)
            .setAutoCancel(true)
            .setContentIntent(
                PendingIntent.getActivity(
                    context, NOTIFICATION_ID, target,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
            .build()
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    }
}

class FtlUpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val prefs = context.updatePrefs()
        val version = prefs.getString(KEY_INSTALLING, null) ?: return
        prefs.edit().remove(KEY_INSTALLING).apply()
        apkFile(context).delete()
        if (version != context.installedVersion()) return
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        notifyUpdate(context, "FTL Gecko updated to $version", "Tap to open", launch)
        runCatching { context.startActivity(launch) }
    }
}

@Composable
internal fun FtlUpdateHost(activity: MainActivity) {
    if (activity.isWebApp) return
    var release by remember { mutableStateOf<FtlRelease?>(null) }
    var step by remember { mutableStateOf(Step.OFFER) }
    var progress by remember { mutableFloatStateOf(0f) }
    var failure by remember { mutableStateOf("") }
    var job by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()

    DisposableEffect(activity) {
        var check: Job? = null
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                NotificationManagerCompat.from(activity).cancel(NOTIFICATION_ID)
                if (release == null && check?.isActive != true) {
                    check = activity.lifecycleScope.launch { dueRelease(activity)?.let { release = it } }
                }
            }
        }
        activity.lifecycle.addObserver(observer)
        onDispose { activity.lifecycle.removeObserver(observer) }
    }

    val installed = remember { activity.installedVersion() }
    val shown = release ?: return
    val colors = LocalClintColors.current

    fun later() {
        activity.updatePrefs().edit().putLong(KEY_CHECKED, System.currentTimeMillis()).apply()
        release = null
        step = Step.OFFER
    }

    fun start() {
        step = Step.DOWNLOADING
        progress = 0f
        job = scope.launch {
            try {
                val apk = download(activity, shown) { progress = it }
                activity.lifecycle.withResumed {}
                install(activity, apk, shown.version)
                later()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                failure = error.message ?: error.javaClass.simpleName
                step = Step.FAILED
            }
        }
    }

    ClintDialog(
        title = "FTL Gecko ${shown.version} available",
        onDismiss = { if (step != Step.DOWNLOADING) later() },
        cancelable = step != Step.DOWNLOADING,
        footer = {
            Row(
                Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                when (step) {
                    Step.OFFER -> {
                        ClintDialogButton("Never Remind", color = colors.secondaryText, onClick = {
                            activity.updatePrefs().edit().putString(KEY_IGNORED, shown.version).apply()
                            later()
                        })
                        ClintDialogButton("Update", onClick = { start() })
                    }
                    Step.DOWNLOADING -> {
                        Spacer(Modifier)
                        ClintDialogButton("Cancel", onClick = {
                            job?.cancel()
                            step = Step.OFFER
                        })
                    }
                    Step.FAILED -> {
                        ClintDialogButton("Close", color = colors.secondaryText, onClick = { later() })
                        ClintDialogButton("Retry", onClick = { start() })
                    }
                }
            }
        }
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            val megabytes = "%.1f MB".format(shown.size / 1048576.0)
            Text(
                "Installed $installed • $megabytes • ${shown.date}",
                color = colors.secondaryText,
                fontSize = 12.sp
            )
            Spacer(Modifier.height(10.dp))
            when (step) {
                Step.OFFER -> {
                    val textColor = colors.onSurface.toArgb()
                    val linkColor = colors.primary.toArgb()
                    AndroidView(
                        factory = { TextView(it).apply { textSize = 13f } },
                        update = { view ->
                            view.setTextColor(textColor)
                            view.setLinkTextColor(linkColor)
                            Markwon.create(view.context).setMarkdown(view, shown.notes)
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Step.DOWNLOADING -> {
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth(),
                        color = colors.primary,
                        trackColor = colors.surfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("${(progress * 100).toInt()}%", color = colors.secondaryText, fontSize = 12.sp)
                }
                Step.FAILED -> Text(failure, color = colors.colorError, fontSize = 14.sp)
            }
        }
    }
}
