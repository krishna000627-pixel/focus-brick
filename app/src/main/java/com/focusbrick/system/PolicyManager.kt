package com.focusbrick.system

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import com.focusbrick.data.prefs.SettingsStore
import com.focusbrick.data.repo.LogRepo
import com.focusbrick.system.admin.StrictDeviceAdminReceiver
import com.focusbrick.system.blocker.BlockerAccessibilityService
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PolicyManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsStore,
    private val logRepo: LogRepo,
) {
    fun isAccessibilityEnabled(): Boolean {
        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
        val enabled = am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_GENERIC)
        val myName = ComponentName(context, BlockerAccessibilityService::class.java).flattenToString()
        val myShort = ComponentName(context, BlockerAccessibilityService::class.java).flattenToShortString()
        if (enabled.any { it.id == myName || it.id == myShort || it.id.contains(context.packageName) }) return true
        // fallback: check secure setting directly
        val setting = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: ""
        return setting.contains(context.packageName)
    }

    fun isDeviceAdminActive(): Boolean {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        val comp = ComponentName(context, StrictDeviceAdminReceiver::class.java)
        return dpm.isAdminActive(comp)
    }

    fun isDefaultLauncher(): Boolean {
        val pm = context.packageManager
        val intent = android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_HOME)
        val res = pm.resolveActivity(intent, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY)
        return res?.activityInfo?.packageName == context.packageName
    }

    /**
     * Self-heal: re-enable our AccessibilityService via WRITE_SECURE_SETTINGS when strict mode is on
     * and we are NOT in a temporary PIN-unlocked settings window / emergency exit window.
     */
    suspend fun enforceAccessibilityIfNeeded(): Boolean {
        val s = settings.flow.first()
        val now = System.currentTimeMillis()
        if (!s.strictMode) return true
        if (s.settingsWindowUntil > now) return true // user intentionally opened settings
        if (s.emergencyExitUntil > now) return true

        if (isAccessibilityEnabled()) return true

        val canWrite = hasWriteSecureSettings()
        if (!canWrite) {
            logRepo.log("accessibility_off", "Cannot self-heal: WRITE_SECURE_SETTINGS not granted")
            return false
        }

        return try {
            val key = Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            val current = Settings.Secure.getString(context.contentResolver, key) ?: ""
            val my = ComponentName(context, BlockerAccessibilityService::class.java).flattenToString()
            val parts = current.split(":").filter { it.isNotBlank() && !it.contains(context.packageName) }.toMutableList()
            parts.add(my)
            val newValue = parts.joinToString(":")
            Settings.Secure.putString(context.contentResolver, key, newValue)
            Settings.Secure.putInt(context.contentResolver, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
            val ok = isAccessibilityEnabled()
            logRepo.log(if (ok) "accessibility_self_healed" else "accessibility_self_heal_failed", newValue)
            ok
        } catch (t: Throwable) {
            logRepo.log("accessibility_self_heal_error", t.message ?: t.toString())
            false
        }
    }

    fun hasWriteSecureSettings(): Boolean {
        return try {
            val granted = context.checkCallingOrSelfPermission(android.Manifest.permission.WRITE_SECURE_SETTINGS)
            // checkCallingOrSelfPermission may not reflect granted protected perm; do a real probe
            val key = "focusbrick_probe"
            val resolver = context.contentResolver
            val before = Settings.Secure.getString(resolver, key)
            Settings.Secure.putString(resolver, key, "1")
            val after = Settings.Secure.getString(resolver, key)
            if (before == null) Settings.Secure.putString(resolver, key, null) else Settings.Secure.putString(resolver, key, before)
            after == "1"
        } catch (_: Throwable) {
            false
        }
    }

    fun hasUsageAccess(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as android.app.AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow("android:get_usage_stats", android.os.Process.myUid(), context.packageName)
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow("android:get_usage_stats", android.os.Process.myUid(), context.packageName)
        }
        return mode == android.app.AppOpsManager.MODE_ALLOWED
    }

    fun hasOverlay(): Boolean = Settings.canDrawOverlays(context)
}
