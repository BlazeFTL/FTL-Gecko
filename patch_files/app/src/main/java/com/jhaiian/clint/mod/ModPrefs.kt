package com.jhaiian.clint.mod

import android.content.Context
import androidx.preference.PreferenceManager

object ModPrefs {
    const val TAB_NEXT = "mod_tab_next"
    const val RANGE_SELECT = "mod_range_select"
    const val CENTER_MENU = "mod_center_menu"
    const val FULL_POPUP = "mod_full_popup"

    fun get(context: Context, key: String): Boolean =
        PreferenceManager.getDefaultSharedPreferences(context).getBoolean(key, key != FULL_POPUP)

    fun set(context: Context, key: String, value: Boolean) {
        PreferenceManager.getDefaultSharedPreferences(context).edit().putBoolean(key, value).apply()
    }
}
