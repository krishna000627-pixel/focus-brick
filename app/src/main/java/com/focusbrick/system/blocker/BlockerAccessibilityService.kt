package com.focusbrick.system.blocker

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import com.focusbrick.data.prefs.SettingsStore
import com.focusbrick.data.repo.AppRuleRepo
import com.focusbrick.domain.model.AppMode
import com.focusbrick.ui.BlockedActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class BlockerAccessibilityService : AccessibilityService() {

    @Inject lateinit var settings: SettingsStore
    @Inject lateinit var appRuleRepo: AppRuleRepo

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName) return // never block ourselves

        val type = event.eventType
        if (type != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && type != AccessibilityEvent.TYPE_WINDOWS_CHANGED) return

        scope.launch {
            try {
                val s = settings.flow.first()
                val now = System.currentTimeMillis()

                // Emergency exit window: do not block anything
                if (s.emergencyExitUntil > now) return@launch

                val focusActive = settings.focusActive.first()
                val focusEnd = settings.focusEndAt.first()
                val inFocus = focusActive && focusEnd > now

                // Temp unlock window (only applies outside focus)
                val tempPkg = settings.tempUnlockPkg.first()
                val tempUntil = settings.tempUnlockUntil.first()
                val hasTempUnlock = !inFocus && tempPkg == pkg && tempUntil > now

                // Always-allowed safety baseline: our own app + default dialer/phone.
                if (isAlwaysAllowed(pkg)) return@launch

                // Settings window: allow Settings/package installer so user can recover/fix permissions.
                if (s.settingsWindowUntil > now && isSettingsPackage(pkg)) return@launch

                val mode = appRuleRepo.getMode(pkg)

                val shouldBlock = when {
                    hasTempUnlock -> false
                    inFocus -> {
                        // During focus: allow only ALLOWED apps; block everything else (strict)
                        mode != AppMode.ALLOWED
                    }
                    s.strictMode || s.dumbMode -> {
                        // Outside focus but in strict/dumb mode: default-deny, only ALLOWED passes
                        mode != AppMode.ALLOWED
                    }
                    else -> false
                }

                if (shouldBlock) {
                    val i = Intent(this@BlockerAccessibilityService, BlockedActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        putExtra(BlockedActivity.EXTRA_BLOCKED_PKG, pkg)
                        putExtra(BlockedActivity.EXTRA_IN_FOCUS, inFocus)
                    }
                    startActivity(i)
                }
            } catch (_: Throwable) {
                // fail closed in strict mode is handled by next event; avoid crash
            }
        }
    }

    override fun onInterrupt() {}

    override fun onServiceConnected() {
        super.onServiceConnected()
        // Nudge enforcement service to (self-heal and) keep running
        com.focusbrick.system.timer.EnforcementService.ensureRunning(this)
    }

    private fun isAlwaysAllowed(pkg: String): Boolean {
        if (pkg == packageName) return true
        // Core system UI / keyboard / phone - never block to avoid soft-bricking
        val allow = setOf(
            "com.android.systemui",
            "com.android.phone",
            "com.android.dialer",
            "com.google.android.dialer",
            "com.samsung.android.dialer",
            "com.android.server.telecom",
            "com.android.incallui",
            "com.google.android.inputmethod.latin",
            "com.android.inputmethod.latin",
            "com.samsung.android.honeyboard",
            "com.android.permissioncontroller",
            "android",
        )
        if (pkg in allow) return true
        // Default dialer
        val dialIntent = android.content.Intent(android.content.Intent.ACTION_DIAL)
        val dialer = packageManager.resolveActivity(dialIntent, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY)
        if (dialer?.activityInfo?.packageName == pkg) return true
        return false
    }

    private fun isSettingsPackage(pkg: String): Boolean {
        val settingsPkgs = setOf(
            "com.android.settings",
            "com.android.packageinstaller",
            "com.google.android.packageinstaller",
            "com.samsung.android.packageinstaller",
            "com.miui.securitycenter",
            "com.android.permissioncontroller",
        )
        return pkg in settingsPkgs || pkg.contains("settings", ignoreCase = true)
    }
}
