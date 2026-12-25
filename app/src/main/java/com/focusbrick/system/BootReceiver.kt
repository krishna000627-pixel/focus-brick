package com.focusbrick.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.focusbrick.system.timer.EnforcementService

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED ||
            intent.action == Intent.ACTION_LOCKED_BOOT_COMPLETED) {
            EnforcementService.ensureRunning(context)
        }
    }
}
