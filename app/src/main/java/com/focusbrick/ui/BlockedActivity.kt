package com.focusbrick.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.focusbrick.data.prefs.SettingsStore
import com.focusbrick.data.repo.WalletRepo
import com.focusbrick.data.repo.LogRepo
import com.focusbrick.ui.theme.FocusBrickTheme
import dagger.hilt.android.AndroidEntryPoint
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
        val blockedPkg = intent.getStringExtra(EXTRA_BLOCKED_PKG) ?: "this app"
        val inFocus = intent.getBooleanExtra(EXTRA_IN_FOCUS, false)

        setContent {
            FocusBrickTheme {
                val scope = rememberCoroutineScope()
                val balance by walletRepo.observeBalance().collectAsState(initial = 0)
                val settingsState by settings.flow.collectAsState(initial = com.focusbrick.domain.model.SettingsState())
                var msg by remember { mutableStateOf<String?>(null) }

                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Blocked", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(12.dp))
                        Text(
                            if (inFocus) "Focus is active. \"$blockedPkg\" is not allowed right now."
                            else "\"$blockedPkg\" is blocked in strict mode.",
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Spacer(Modifier.height(8.dp))
                        Text("Coins: $balance", style = MaterialTheme.typography.labelLarge)
                        if (msg != null) {
                            Spacer(Modifier.height(8.dp))
                            Text(msg!!, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
                        }
                        Spacer(Modifier.height(24.dp))

                        Button(onClick = { goHome() }, modifier = Modifier.fillMaxWidth()) {
                            Text("Go Home")
                        }

                        if (!inFocus) {
                            Spacer(Modifier.height(12.dp))
                            val cost = settingsState.unlockCostPer10Min
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        val s = settings.flow.first()
                                        val now = System.currentTimeMillis()
                                        val focusActive = settings.focusActive.first()
                                        val focusEnd = settings.focusEndAt.first()
                                        if (focusActive && focusEnd > now) {
                                            msg = "Focus is active. No unlocks during focus."
                                            return@launch
                                        }
                                        val ok = walletRepo.spend(cost, "Unlock 10 min: $blockedPkg", blockedPkg)
                                        if (ok) {
                                            val until = System.currentTimeMillis() + 10 * 60 * 1000L
                                            settings.setTempUnlock(blockedPkg, until)
                                            logRepo.log("temp_unlock", "$blockedPkg for 10m cost=$cost")
                                            msg = "Unlocked for 10 minutes."
                                            // Return to the app the user wanted
                                            val launch = packageManager.getLaunchIntentForPackage(blockedPkg)
                                            if (launch != null) startActivity(launch) else goHome()
                                            finish()
                                        } else {
                                            msg = "Not enough coins ($cost needed)."
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Spend $cost coins for 10 min (not during focus)")
                            }
                        } else {
                            Spacer(Modifier.height(12.dp))
                            Text(
                                "No pause, no paid unlock during focus. Finish the session.",
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }

                        Spacer(Modifier.height(24.dp))
                        TextButton(onClick = {
                            // Open our app (home/settings) - still protected by PIN inside
                            val i = packageManager.getLaunchIntentForPackage(packageName)
                            if (i != null) startActivity(i) else goHome()
                        }) { Text("Open Focus Brick") }
                    }
                }
            }
        }
    }

    private fun goHome() {
        val home = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        startActivity(home)
    }

    override fun onBackPressed() {
        // In strict mode don't let back escape to the blocked app
        goHome()
    }

    companion object {
        const val EXTRA_BLOCKED_PKG = "blocked_pkg"
        const val EXTRA_IN_FOCUS = "in_focus"
    }
}
