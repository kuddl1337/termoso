package com.termoso.android.update

import android.content.Context
import androidx.core.content.edit

private const val DAY_MS = 24 * 60 * 60 * 1000L

/** A last check in the future means the clock moved back; look again then. */
fun isStartCheckDue(last: Long, now: Long): Boolean = last > now || now - last >= DAY_MS

/** Whether to look at app start (on unless turned off) and when that last succeeded. */
class UpdatePrefs(context: Context) {
    private val prefs = context.getSharedPreferences("updates", Context.MODE_PRIVATE)

    var checkOnStart: Boolean
        get() = prefs.getBoolean("check_on_start", true)
        set(value) = prefs.edit { putBoolean("check_on_start", value) }

    var lastStartCheck: Long
        get() = prefs.getLong("last_start_check", 0)
        set(value) = prefs.edit { putLong("last_start_check", value) }
}
