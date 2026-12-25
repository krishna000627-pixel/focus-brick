package com.focusbrick.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.focusbrick.data.prefs.SettingsStore
import com.focusbrick.data.repo.LogRepo
import com.focusbrick.data.repo.WalletRepo
import com.focusbrick.domain.model.SettingsState
import com.focusbrick.ui.common.CoinPill
import com.focusbrick.ui.common.ModePill
import com.focusbrick.ui.common.QuietBackground
import com.focusbrick.ui.common.QuietButton
import com.focusbrick.ui.theme.*
import com.focusbrick.util.Sound
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class BlockedActivity : ComponentActivity() {

    @Inject lateinit var settings: SettingsStore
    @Inject lateinit var walletRepo: WalletRepo
    @Inject lateinit var logRepo: LogRepo

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = false
        val blockedPkg = intent.getStringExtra(EXTRA_BLOCKED_PKG) ?: "this app"
        val inFocus = intent.getBooleanExtra(EXTRA_IN_FOCUS, false)
        val appLabel = labelForPkg(blockedPkg)
        Sound.blocked(this)

        setContent {
            FocusBrickTheme {
                QuietBackground {
                    val scope = rememberCoroutineScope()
                    val balance by walletRepo.observeBalance().collectAsState(initial = 0)
                    val settingsState by settings.flow.collectAsState(initial = SettingsState())
                    var msg by remember { mutableStateOf<String?>(null) }
                    var pause by remember { mutableIntStateOf(5) }

                    // ScreenZen-inspired friction: a short reflection pause before an impulse unlock.
                    LaunchedEffect(Unit) {
                        while (pause > 0) {
                            delay(1000)
                            pause--
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp, vertical = 32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        // Soft rose halo behind the frosted panel
                        Box(
                            modifier = Modifier
                                .size(420.dp)
                                .clip(CircleShape)
                                .background(Brush.radialGradient(listOf(Rose.copy(alpha = 0.13f), Color.Transparent))),
                        )
                        Surface(
                            shape = RoundedCornerShape(28.dp),
                            color = Frost.copy(alpha = 0.90f),
                            border = BorderStroke(1.dp, Hairline),
                            shadowElevation = 24.dp,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 30.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                ModePill(if (inFocus) "Focus active" else "Strict mode", Rose)
                                Spacer(Modifier.height(24.dp))
                                Box(
                                    modifier = Modifier
                                        .size(76.dp)
                                        .clip(CircleShape)
                                        .background(RoseSoft)
                                        .border(1.dp, Rose.copy(alpha = 0.35f), CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Filled.Lock, contentDescription = null, tint = Rose, modifier = Modifier.size(30.dp))
                                }
                                Spacer(Modifier.height(20.dp))
                                Text("Blocked", style = MaterialTheme.typography.displayMedium.copy(fontSize = 54.sp), color = Rose)
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    if (inFocus) "“$appLabel” stays locked until your focus session ends."
                                    else "“$appLabel” isn't on your Allowed list.",
                                    textAlign = TextAlign.Center,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Muted,
                                )
                                Spacer(Modifier.height(20.dp))
                                CoinPill(balance)

                                if (msg != null) {
                                    Spacer(Modifier.height(10.dp))
                                    Text(msg!!, color = Rose, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall)
                                }
                                Spacer(Modifier.height(28.dp))

                                QuietButton("Go home", { goHome() }, modifier = Modifier.fillMaxWidth(), primary = false, accent = Periwinkle)

                                if (!inFocus) {
                                    Spacer(Modifier.height(12.dp))
                                    val cost = settingsState.unlockCostPer10Min
                                    val enabled = pause == 0 && balance >= cost
                                    QuietButton(
                                        text = when {
                                            pause > 0 -> "Is this worth $cost coins? · ${pause}s"
                                            balance < cost -> "Need $cost coins for 10 min"
                                            else -> "Spend $cost coins for 10 min"
                                        },
                                        onClick = {
                                            scope.launch {
                                                val now = System.currentTimeMillis()
                                                if (settings.focusActive.first() && settings.focusEndAt.first() > now) {
                                                    msg = "Focus is active. No unlocks during focus."
                                                    return@launch
                                                }
                                                val ok = walletRepo.spend(cost, "Unlock 10 min: $blockedPkg", blockedPkg)
                                                if (ok) {
                                                    settings.setTempUnlock(blockedPkg, now + 10 * 60 * 1000L)
                                                    logRepo.log("temp_unlock", "$blockedPkg for 10m cost=$cost")
                                                    val launch = packageManager.getLaunchIntentForPackage(blockedPkg)
                                                    if (launch != null) startActivity(launch) else goHome()
                                                    finish()
                                                } else {
                                                    msg = "Not enough coins ($cost needed)."
                                                }
                                            }
                                        },
                                        enabled = enabled,
                                        modifier = Modifier.fillMaxWidth(),
                                        accent = Gold,
                                    )
                                } else {
                                    Spacer(Modifier.height(20.dp))
                                    Text(
                                        "NO PAUSE · NO PAID UNLOCK · FINISH THE SESSION",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Gold,
                                        textAlign = TextAlign.Center,
                                    )
                                }

                                Spacer(Modifier.height(18.dp))
                                TextButton(onClick = {
                                    val i = packageManager.getLaunchIntentForPackage(packageName)
                                    if (i != null) startActivity(i) else goHome()
                                }) { Text("Open Focus Brick", color = Muted, style = MaterialTheme.typography.bodySmall) }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun labelForPkg(pkg: String): String = try {
        val pm = packageManager
        val appInfo = pm.getApplicationInfo(pkg, 0)
        pm.getApplicationLabel(appInfo)?.toString() ?: pkg
    } catch (_: Throwable) { pkg }

    private fun goHome() {
        val home = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        startActivity(home)
    }

    override fun onBackPressed() { goHome() }

    companion object {
        const val EXTRA_BLOCKED_PKG = "blocked_pkg"
        const val EXTRA_IN_FOCUS = "in_focus"
    }
}
