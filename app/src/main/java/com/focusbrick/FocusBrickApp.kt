package com.focusbrick

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class FocusBrickApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val channel = NotificationChannel(
            CHANNEL_ENFORCEMENT,
            getString(R.string.notif_channel_enforcement),
            NotificationManager.IMPORTANCE_LOW
        ).apply { description = getString(R.string.notif_channel_enforcement_desc) }
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(channel)
    }

    companion object {
        const val CHANNEL_ENFORCEMENT = "enforcement"
    }
}
