package com.focusbrick.ui.onboarding

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.focusbrick.data.prefs.SettingsStore
import com.focusbrick.data.repo.LogRepo
import com.focusbrick.domain.model.SettingsState
import com.focusbrick.system.PolicyManager
import com.focusbrick.system.admin.StrictDeviceAdminReceiver
import com.focusbrick.system.timer.EnforcementService
import com.focusbrick.ui.common.PinDialog
import com.focusbrick.ui.common.SectionCard
import com.focusbrick.util.PinUtil
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PermStatus(
    val accessibility: Boolean,
    val usage: Boolean,
    val overlay: Boolean,
    val defaultLauncher: Boolean,
    val deviceAdmin: Boolean,
    val writeSecure: Boolean,
    val notifications: Boolean,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settings: SettingsStore,
    private val policyManager: PolicyManager,
    private val logRepo: LogRepo,
) : ViewModel() {
    val settingsState = settings.flow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SettingsState())

    fun refreshStatus(context: Context): PermStatus {
        val notifications = if (Build.VERSION.SDK_INT >= 33) {
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED
        } else true
        return PermStatus(
            accessibility = policyManager.isAccessibilityEnabled(),
            usage = policyManager.hasUsageAccess(),
            overlay = policyManager.hasOverlay(),
            defaultLauncher = policyManager.isDefaultLauncher(),
            deviceAdmin = policyManager.isDeviceAdminActive(),
            writeSecure = policyManager.hasWriteSecureSettings(),
            notifications = notifications,
        )
    }

    fun setStrict(v: Boolean) = viewModelScope.launch { settings.setStrictMode(v); logRepo.log("strict_mode", v.toString()) }
    fun setDumb(v: Boolean) = viewModelScope.launch { settings.setDumbMode(v) }
    fun setPin(hash: String) = viewModelScope.launch { settings.setPinHash(hash); logRepo.log("pin_changed") }
    fun openSettingsWindow(minutes: Int) = viewModelScope.launch {
        val until = System.currentTimeMillis() + minutes * 60_000L
        settings.setSettingsWindowUntil(until)
        logRepo.log("settings_window_opened", "minutes=$minutes")
    }
    fun emergencyExit(minutes: Int) = viewModelScope.launch {
        val until = System.currentTimeMillis() + minutes * 60_000L
        settings.setEmergencyExitUntil(until)
        settings.setStrictMode(false)
        settings.setFocus(false, 0L, "FOCUS", 0L)
        logRepo.log("emergency_exit", "minutes=$minutes")
    }
    fun endEmergency() = viewModelScope.launch { settings.setEmergencyExitUntil(0L); logRepo.log("emergency_exit_cleared") }
    fun saveDurations(focus: Int, shortB: Int, longB: Int, beforeLong: Int) = viewModelScope.launch { settings.updateDurations(focus, shortB, longB, beforeLong) }
    fun saveRewards(habit: Int, todo: Int, focus: Int, unlock: Int, cap: Int) = viewModelScope.launch { settings.updateRewards(habit, todo, focus, unlock, cap) }
}

@Composable
fun SettingsScreen(vm: SettingsViewModel = hiltViewModel()) {
    val ctx = LocalContext.current
    val s by vm.settingsState.collectAsState()
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf(vm.refreshStatus(ctx)) }
    var showPinForStrictOff by remember { mutableStateOf(false) }
    var showPinForSettingsWindow by remember { mutableStateOf(false) }
    var showPinForEmergency by remember { mutableStateOf(false) }
    var showSetPin by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf<String?>(null) }

    fun refresh() { status = vm.refreshStatus(ctx) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(bottom = 28.dp)
    ) {
        item {
            Text("Settings", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("Super strict mode. Grant permissions for real blocking.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (msg != null) { Spacer(Modifier.height(6.dp)); Text(msg!!, color = MaterialTheme.colorScheme.primary) }
        }

        item {
            SectionCard("Permissions / setup") {
                StatusRow("Accessibility (blocker)", status.accessibility) {
                    ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
                StatusRow("Usage access", status.usage) {
                    ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
                StatusRow("Display over other apps", status.overlay) {
                    ctx.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
                StatusRow("Default launcher (Home)", status.defaultLauncher) {
                    val i = Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    ctx.startActivity(i)
                }
                StatusRow("Device admin (anti-uninstall)", status.deviceAdmin) {
                    val comp = ComponentName(ctx, StrictDeviceAdminReceiver::class.java)
                    val i = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                        putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, comp)
                        putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, "Enable to prevent easy uninstall while strict mode is on. Disable from inside Focus Brick with your PIN.")
                    }
                    ctx.startActivity(i)
                }
                StatusRow("WRITE_SECURE_SETTINGS (self-heal)", status.writeSecure, actionLabel = "How") {
                    msg = "Run via ADB once: adb shell pm grant ${ctx.packageName} android.permission.WRITE_SECURE_SETTINGS"
                }
                StatusRow("Notifications", status.notifications) {
                    if (Build.VERSION.SDK_INT >= 33) {
                        (ctx as? android.app.Activity)?.requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 101)
                    } else {
                        ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                            putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        })
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { refresh() }) { Text("Refresh status") }
                    OutlinedButton(onClick = {
                        EnforcementService.ensureRunning(ctx)
                        scope.launch { vm.refreshStatus(ctx); refresh() }
                        msg = "Enforcement service started."
                    }) { Text("Start enforcement") }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "ADB command (copy manually):\nadb shell pm grant ${ctx.packageName} android.permission.WRITE_SECURE_SETTINGS",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            SectionCard("Strictness") {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Strict mode", fontWeight = FontWeight.Medium)
                        Text("Default-deny: only Allowed apps can open. Blocker self-heals when possible.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = s.strictMode, onCheckedChange = { wantOn ->
                        if (wantOn) { vm.setStrict(true); refresh() }
                        else {
                            if (s.pinHash.isNotBlank()) showPinForStrictOff = true else { vm.setStrict(false); refresh() }
                        }
                    })
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Dumb mode", fontWeight = FontWeight.Medium)
                        Text("Hide/deny non-allowed apps on home and outside focus too.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = s.dumbMode, onCheckedChange = { vm.setDumb(it) })
                }
            }
        }

        item {
            SectionCard("PIN & safety") {
                Text("PIN protects disabling strict mode, opening settings window, and emergency exit.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { showSetPin = true }) { Text(if (s.pinHash.isBlank()) "Set PIN" else "Change PIN") }
                    OutlinedButton(onClick = {
                        if (s.pinHash.isNotBlank()) showPinForSettingsWindow = true else { vm.openSettingsWindow(2); msg = "Settings window open for 2 minutes (self-heal paused)." }
                    }) { Text("2-min settings window") }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        if (s.pinHash.isNotBlank()) showPinForEmergency = true else { vm.emergencyExit(5); msg = "Emergency exit: strict mode off for 5 minutes." }
                    }) { Text("Emergency exit (5 min)") }
                    if (s.emergencyExitUntil > System.currentTimeMillis()) {
                        TextButton(onClick = { vm.endEmergency(); msg = "Emergency exit cleared." }) { Text("End emergency") }
                    }
                }
                val now = System.currentTimeMillis()
                if (s.settingsWindowUntil > now) Text("Settings window active until ${formatTs(s.settingsWindowUntil)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                if (s.emergencyExitUntil > now) Text("Emergency exit active until ${formatTs(s.emergencyExitUntil)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }

        item {
            SectionCard("Pomodoro & rewards") {
                var focus by remember(s.focusMinutes) { mutableStateOf(s.focusMinutes.toString()) }
                var shortB by remember(s.shortBreakMinutes) { mutableStateOf(s.shortBreakMinutes.toString()) }
                var longB by remember(s.longBreakMinutes) { mutableStateOf(s.longBreakMinutes.toString()) }
                var beforeLong by remember(s.sessionsBeforeLongBreak) { mutableStateOf(s.sessionsBeforeLongBreak.toString()) }
                var habitR by remember(s.habitReward) { mutableStateOf(s.habitReward.toString()) }
                var todoR by remember(s.todoReward) { mutableStateOf(s.todoReward.toString()) }
                var focusR by remember(s.focusReward) { mutableStateOf(s.focusReward.toString()) }
                var unlockCost by remember(s.unlockCostPer10Min) { mutableStateOf(s.unlockCostPer10Min.toString()) }
                var cap by remember(s.dailyEarnCap) { mutableStateOf(s.dailyEarnCap.toString()) }

                Text("Durations (minutes)", fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumField("Focus", focus, Modifier.weight(1f)) { focus = it }
                    NumField("Short", shortB, Modifier.weight(1f)) { shortB = it }
                    NumField("Long", longB, Modifier.weight(1f)) { longB = it }
                }
                Spacer(Modifier.height(8.dp))
                Text("Rewards / costs (coins)", fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumField("Habit", habitR, Modifier.weight(1f)) { habitR = it }
                    NumField("To-do", todoR, Modifier.weight(1f)) { todoR = it }
                    NumField("Focus", focusR, Modifier.weight(1f)) { focusR = it }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumField("Unlock/10m", unlockCost, Modifier.weight(1f)) { unlockCost = it }
                    NumField("Daily cap", cap, Modifier.weight(1f)) { cap = it }
                }
                Spacer(Modifier.height(10.dp))
                Button(onClick = {
                    vm.saveDurations(
                        focus.toIntOrNull() ?: 25,
                        shortB.toIntOrNull() ?: 5,
                        longB.toIntOrNull() ?: 15,
                        beforeLong.toIntOrNull() ?: 4,
                    )
                    vm.saveRewards(
                        habitR.toIntOrNull() ?: 5,
                        todoR.toIntOrNull() ?: 5,
                        focusR.toIntOrNull() ?: 10,
                        unlockCost.toIntOrNull() ?: 10,
                        cap.toIntOrNull() ?: 60,
                    )
                    msg = "Saved."
                }) { Text("Save") }
            }
        }

        item {
            SectionCard("How super-strict works") {
                Text(
                    "• Default-deny: apps not marked Allowed are blocked.\n" +
                    "• During focus: no pause, no coin unlock. Finish the session.\n" +
                    "• Outside focus (strict/dumb): blocked apps can be unlocked for 10 min by spending coins.\n" +
                    "• With WRITE_SECURE_SETTINGS granted, the app re-enables its Accessibility service if it gets turned off (unless you open a 2-min settings window / emergency exit).\n" +
                    "• Device admin (optional) prevents easy uninstall while enabled.\n" +
                    "• Emergency exit always available with your PIN.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (showPinForStrictOff) {
        PinDialog(title = "Enter PIN to disable strict mode", pinHash = s.pinHash, onDismiss = { showPinForStrictOff = false }, onSuccess = {
            showPinForStrictOff = false; vm.setStrict(false); msg = "Strict mode disabled."
        })
    }
    if (showPinForSettingsWindow) {
        PinDialog(title = "Enter PIN to open settings window", pinHash = s.pinHash, onDismiss = { showPinForSettingsWindow = false }, onSuccess = {
            showPinForSettingsWindow = false; vm.openSettingsWindow(2); msg = "Settings window open for 2 minutes."
        })
    }
    if (showPinForEmergency) {
        PinDialog(title = "Enter PIN for emergency exit", pinHash = s.pinHash, onDismiss = { showPinForEmergency = false }, onSuccess = {
            showPinForEmergency = false; vm.emergencyExit(5); msg = "Emergency exit active for 5 minutes. Strict mode off."
        })
    }
    if (showSetPin) {
        SetPinDialog(currentHash = s.pinHash, onDismiss = { showSetPin = false }, onSet = { newHash ->
            vm.setPin(newHash); showSetPin = false; msg = if (newHash.isBlank()) "PIN cleared." else "PIN saved."
        })
    }
}

@Composable
private fun StatusRow(name: String, ok: Boolean, actionLabel: String = "Open", onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(name, fontWeight = FontWeight.Medium)
            Text(if (ok) "Granted / OK" else "Not granted", style = MaterialTheme.typography.bodySmall, color = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
        }
        TextButton(onClick = onClick) { Text(actionLabel) }
    }
}

@Composable
private fun NumField(label: String, value: String, modifier: Modifier = Modifier, onChange: (String) -> Unit) {
    OutlinedTextField(value = value, onValueChange = { if (it.all { c -> c.isDigit() } && it.length <= 3) onChange(it) }, label = { Text(label) }, singleLine = true, modifier = modifier)
}

@Composable
private fun SetPinDialog(currentHash: String, onDismiss: () -> Unit, onSet: (String) -> Unit) {
    var current by remember { mutableStateOf("") }
    var next by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (currentHash.isBlank()) "Set PIN" else "Change PIN") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (currentHash.isNotBlank()) OutlinedTextField(value = current, onValueChange = { if (it.length <= 8 && it.all { c -> c.isDigit() }) current = it }, label = { Text("Current PIN") }, singleLine = true)
                OutlinedTextField(value = next, onValueChange = { if (it.length <= 8 && it.all { c -> c.isDigit() }) next = it }, label = { Text("New PIN (4-8 digits, blank to clear)") }, singleLine = true)
                OutlinedTextField(value = confirm, onValueChange = { if (it.length <= 8 && it.all { c -> c.isDigit() }) confirm = it }, label = { Text("Confirm new PIN") }, singleLine = true)
                if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (currentHash.isNotBlank() && !PinUtil.matches(current, currentHash)) { error = "Current PIN wrong"; return@TextButton }
                if (next.isBlank()) { onSet(""); return@TextButton }
                if (next.length < 4) { error = "PIN must be at least 4 digits"; return@TextButton }
                if (next != confirm) { error = "PINs do not match"; return@TextButton }
                onSet(PinUtil.hash(next))
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

private fun formatTs(ts: Long): String {
    val fmt = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault())
    return fmt.format(java.util.Date(ts))
}
