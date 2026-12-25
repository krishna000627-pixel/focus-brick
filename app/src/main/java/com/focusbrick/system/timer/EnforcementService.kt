package com.focusbrick.system.timer

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.focusbrick.FocusBrickApp
import com.focusbrick.MainActivity
import com.focusbrick.R
import com.focusbrick.data.prefs.SettingsStore
import com.focusbrick.data.repo.FocusRepo
import com.focusbrick.data.repo.LogRepo
import com.focusbrick.data.repo.WalletRepo
import com.focusbrick.system.PolicyManager
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import javax.inject.Inject

@AndroidEntryPoint
class EnforcementService : Service() {

    @Inject lateinit var settings: SettingsStore
    @Inject lateinit var policyManager: PolicyManager
    @Inject lateinit var focusRepo: FocusRepo
    @Inject lateinit var walletRepo: WalletRepo
    @Inject lateinit var logRepo: LogRepo

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var loopJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        startForeground(NOTIF_ID, buildNotification("Strict mode active", "Protecting your focus"))
        startLoop()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START_FOCUS -> {
                val type = intent.getStringExtra(EXTRA_TYPE) ?: "FOCUS"
                val minutes = intent.getIntExtra(EXTRA_MINUTES, 25)
                scope.launch { startFocus(type, minutes) }
            }
            ACTION_STOP_FOCUS -> {
                scope.launch { stopFocus(completed = false, reason = "stopped") }
            }
            ACTION_TICK -> { /* just wake loop */ }
        }
        if (loopJob == null || loopJob?.isActive != true) startLoop()
        return START_STICKY
    }

    private fun startLoop() {
        loopJob?.cancel()
        loopJob = scope.launch {
            while (isActive) {
                try {
                    tick()
                } catch (_: Throwable) { }
                delay(5000)
            }
        }
    }

    private suspend fun tick() {
        val s = settings.flow.first()
        val now = System.currentTimeMillis()

        // Self-heal accessibility if strict mode is on
        if (s.strictMode) {
            policyManager.enforceAccessibilityIfNeeded()
        }

        // Handle focus timer completion
        val active = settings.focusActive.first()
        val endAt = settings.focusEndAt.first()
        val type = settings.focusType.first()
        val sessionId = settings.focusSessionId.first()

        if (active && endAt > 0 && now >= endAt) {
            completeFocus(sessionId, type)
        }

        // Update notification
        val notif = if (active && endAt > now) {
            val remainingMs = endAt - now
            val m = (remainingMs / 60000).toInt()
            val sec = ((remainingMs / 1000) % 60).toInt()
            val label = when (type) { "SHORT_BREAK" -> "Break"; "LONG_BREAK" -> "Long break"; else -> "Focus" }
            buildNotification("$label in progress", String.format("%02d:%02d remaining — stay on task", m, sec))
        } else if (s.strictMode) {
            buildNotification("Strict mode active", "Only allowed apps. Start a focus session for deep work.")
        } else {
            buildNotification("Focus Brick", "Strict mode is off")
        }
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        nm.notify(NOTIF_ID, notif)

        // Clear expired temp unlock
        val tempUntil = settings.tempUnlockUntil.first()
        if (tempUntil in 1 until now) {
            settings.clearTempUnlock()
        }
    }

    private suspend fun startFocus(type: String, minutes: Int) {
        val now = System.currentTimeMillis()
        val endAt = now + minutes * 60_000L
        val sessionId = focusRepo.start(type, minutes)
        settings.setFocus(true, endAt, type, sessionId)
        logRepo.log("focus_started", "type=$type minutes=$minutes")
        tick()
    }

    private suspend fun stopFocus(completed: Boolean, reason: String) {
        val sessionId = settings.focusSessionId.first()
        val type = settings.focusType.first()
        if (sessionId > 0) {
            val reward = if (completed && type == "FOCUS") {
                val s = settings.flow.first()
                s.focusReward
            } else 0
            if (reward > 0) walletRepo.earn(reward, "Focus session completed", sessionId.toString())
            focusRepo.finish(sessionId, completed, reward)
        }
        settings.setFocus(false, 0L, "FOCUS", 0L)
        logRepo.log("focus_ended", "completed=$completed reason=$reason")
        tick()
    }

    private suspend fun completeFocus(sessionId: Long, type: String) {
        stopFocus(completed = true, reason = "completed")
    }

    private fun buildNotification(title: String, text: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java)
        val pi = PendingIntent.getActivity(this, 0, openIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, FocusBrickApp.CHANNEL_ENFORCEMENT)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(pi)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        loopJob?.cancel()
        scope.cancel()
        super.onDestroy()
        // Auto-restart if strict mode is meant to be on
        val restart = Intent(applicationContext, EnforcementService::class.java)
        try { applicationContext.startForegroundService(restart) } catch (_: Throwable) {}
    }

    companion object {
        const val ACTION_START_FOCUS = "com.focusbrick.START_FOCUS"
        const val ACTION_STOP_FOCUS = "com.focusbrick.STOP_FOCUS"
        const val ACTION_TICK = "com.focusbrick.TICK"
        const val EXTRA_TYPE = "type"
        const val EXTRA_MINUTES = "minutes"
        private const val NOTIF_ID = 1001

        fun ensureRunning(context: Context) {
            val i = Intent(context, EnforcementService::class.java)
            try {
                context.startForegroundService(i)
            } catch (_: Throwable) {
                try { context.startService(i) } catch (_: Throwable) {}
            }
        }

        fun startFocus(context: Context, type: String, minutes: Int) {
            val i = Intent(context, EnforcementService::class.java).apply {
                action = ACTION_START_FOCUS
                putExtra(EXTRA_TYPE, type)
                putExtra(EXTRA_MINUTES, minutes)
            }
            try { context.startForegroundService(i) } catch (_: Throwable) { context.startService(i) }
        }

        fun stopFocus(context: Context) {
            val i = Intent(context, EnforcementService::class.java).apply { action = ACTION_STOP_FOCUS }
            try { context.startForegroundService(i) } catch (_: Throwable) { context.startService(i) }
        }
    }
}
