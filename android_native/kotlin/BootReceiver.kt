package com.internal.appprivacy

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Restarts the watcher after the phone reboots. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) Guard.sync(context)
    }
}
