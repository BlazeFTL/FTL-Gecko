package com.jhaiian.clint.mod

import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import com.jhaiian.clint.browser.MainActivity
import com.jhaiian.clint.browser.delegates.saveFavorite
import com.jhaiian.clint.browser.home.isClintHomeUrl

internal fun pinTabToHome(context: Context, tabId: String, icon: Bitmap?) {
    val activity = generateSequence(context) { (it as? ContextWrapper)?.baseContext }
        .filterIsInstance<MainActivity>().firstOrNull() ?: return
    val tab = activity.tabManager.find(tabId) ?: return
    val url = tab.restorableUrl ?: return
    if (!isClintHomeUrl(url)) activity.saveFavorite(url, tab.title, icon)
}
