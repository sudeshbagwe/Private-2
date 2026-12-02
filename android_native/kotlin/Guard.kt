package com.internal.appprivacy

import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import android.provider.Settings

/** Permission checks and start/stop of the watcher service. */
object Guard {

    @Suppress("DEPRECATION")
    fun hasUsage(c: Context): Boolean {
        val ops = c.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= 29) {
            ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.packageName)
        } else {
            ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun hasOverlay(c: Context): Boolean = Settings.canDrawOverlays(c)

    fun shouldRun(c: Context): Boolean =
        !Prefs.paused(c) && Prefs.protectedApps(c).isNotEmpty() && hasUsage(c) && hasOverlay(c)

    /** Starts the watcher when it is needed, stops it when it is not. */
    fun sync(c: Context) {
        val i = Intent(c, WatchService::class.java)
        if (shouldRun(c)) c.startForegroundService(i) else c.stopService(i)
    }
}
