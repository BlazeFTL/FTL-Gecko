package com.jhaiian.clint.extensions

import android.graphics.drawable.ColorDrawable
import android.view.MotionEvent
import android.view.ViewGroup
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.jhaiian.clint.R
import com.jhaiian.clint.ui.ClintDialogStatusBarEffect
import com.jhaiian.clint.ui.theme.LocalClintColors
import com.jhaiian.clint.util.ignoreErrors
import kotlinx.coroutines.delay
import org.mozilla.geckoview.GeckoView

@Composable
internal fun ExtensionScreen(popup: ExtensionPopup) {
    val colors = LocalClintColors.current
    val close = { ExtensionPopupHost.close() }
    Dialog(
        onDismissRequest = close,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        val view = LocalView.current
        val bar = colors.surface.toArgb()
        val light = colors.isLight
        SideEffect {
            (view.parent as? DialogWindowProvider)?.window?.let { window ->
                window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                window.setBackgroundDrawable(ColorDrawable(bar))
                window.setDimAmount(0f)
                window.statusBarColor = android.graphics.Color.TRANSPARENT
                window.navigationBarColor = android.graphics.Color.TRANSPARENT
                window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.isAppearanceLightStatusBars = light
                controller.isAppearanceLightNavigationBars = light
            }
        }
        ClintDialogStatusBarEffect()
        Column(Modifier.fillMaxSize().background(colors.surface).systemBarsPadding().imePadding()) {
            Row(
                Modifier.fillMaxWidth().height(56.dp).padding(start = 4.dp, end = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = close) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.ext_action_close),
                        tint = colors.iconTint
                    )
                }
                Text(
                    popup.title,
                    color = colors.onSurface,
                    fontSize = 22.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(start = 20.dp)
                )
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(colors.divider))
            val background = colors.cardBackground.toArgb()
            var growthGap by remember(popup) { mutableStateOf(12.dp) }
            LaunchedEffect(popup, popup.loaded) {
                while (popup.loaded && growthGap > 0.dp) {
                    delay(400L)
                    growthGap -= 4.dp
                }
            }
            Box(Modifier.fillMaxWidth().weight(1f)) {
                key(popup.session) {
                    AndroidView(
                        factory = { ctx ->
                            GeckoView(ctx).apply {
                                setBackgroundColor(background)
                                setSession(popup.session)
                                setOnTouchListener { v, event ->
                                    if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                                        v.parent?.requestDisallowInterceptTouchEvent(true)
                                    }
                                    false
                                }
                            }
                        },
                        onRelease = { released -> ignoreErrors { released.releaseSession() } },
                        modifier = Modifier.fillMaxSize().padding(bottom = growthGap)
                    )
                }
            }
        }
    }
}
