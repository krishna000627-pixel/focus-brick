package com.focusbrick.ui.wallet

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.focusbrick.data.db.LedgerEntity
import com.focusbrick.data.prefs.SettingsStore
import com.focusbrick.data.repo.WalletRepo
import com.focusbrick.domain.model.SettingsState
import com.focusbrick.ui.common.*
import com.focusbrick.ui.theme.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class WalletViewModel @Inject constructor(
    walletRepo: WalletRepo,
    settings: SettingsStore,
) : ViewModel() {
    val balance = walletRepo.observeBalance().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)
    val ledger = walletRepo.observeLedger().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val settingsState = settings.flow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SettingsState())
}

@Composable
fun WalletScreen(vm: WalletViewModel = hiltViewModel()) {
    val balance by vm.balance.collectAsState()
    val ledger by vm.ledger.collectAsState()
    val s by vm.settingsState.collectAsState()
    val fmt = remember { SimpleDateFormat("MMM d · HH:mm", Locale.getDefault()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp),
    ) {
        item {
            Text("Wallet", style = MaterialTheme.typography.displayMedium, color = Cream)
            Text("Earn by showing up. Spend on brief escapes.", style = MaterialTheme.typography.bodySmall, color = Muted)
        }

        item {
            QuietCard(accent = Gold) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("COINS AVAILABLE", style = MaterialTheme.typography.labelSmall, color = Gold)
                        Spacer(Modifier.height(6.dp))
                        Text("$balance", style = MaterialTheme.typography.displayLarge.copy(fontSize = 68.sp), color = Cream)
                        Spacer(Modifier.height(6.dp))
                        Text("Daily earn cap ${s.dailyEarnCap} · 10 min unlock ${s.unlockCostPer10Min}", style = MaterialTheme.typography.bodySmall, color = Muted)
                    }
                    Box(Modifier.size(72.dp).clip(CircleShape).background(Brush.radialGradient(listOf(Gold.copy(alpha = 0.24f), Color.Transparent))), contentAlignment = Alignment.Center) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(GoldSoft)
                                .border(1.5.dp, Gold.copy(alpha = 0.7f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(Modifier.size(16.dp).clip(CircleShape).background(Gold))
                        }
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile("Unlock / 10 min", "-${s.unlockCostPer10Min}", Modifier.weight(1f), Rose)
                StatTile("Focus reward", "+${s.focusReward}", Modifier.weight(1f), Sage)
            }
        }

        item {
            SectionTitle("Economy")
            Spacer(Modifier.height(10.dp))
            QuietCard {
                RuleRow("Complete habit", "+${s.habitReward}")
                RuleRow("Complete to-do", "+${s.todoReward}")
                RuleRow("Finish focus session", "+${s.focusReward}")
                RuleRow("10-min app unlock", "-${s.unlockCostPer10Min}")
                Spacer(Modifier.height(8.dp))
                Text(
                    "No paid unlocks during an active focus session. No double-claiming.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Dim,
                )
            }
        }

        item { SectionTitle("Ledger", "${ledger.size}") }
        if (ledger.isEmpty()) {
            item { QuietCard { Text("No transactions yet — complete a habit or focus session to begin.", style = MaterialTheme.typography.bodySmall, color = Muted) } }
        } else {
            items(ledger, key = { it.id }) { entry ->
                LedgerRow(entry, fmt)
            }
        }
    }
}

@Composable
private fun LedgerRow(entry: LedgerEntity, fmt: SimpleDateFormat) {
    Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(if (entry.amount > 0) Sage else Rose))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(entry.reason, style = MaterialTheme.typography.titleMedium, color = Cream, maxLines = 1)
            Text(fmt.format(Date(entry.ts)), style = MaterialTheme.typography.bodySmall, color = Dim)
        }
        Text(
            (if (entry.amount > 0) "+" else "") + "${entry.amount}",
            style = MaterialTheme.typography.titleMedium,
            color = if (entry.amount > 0) Sage else Rose,
        )
    }
    HorizontalDivider(color = Hairline)
}

@Composable
private fun RuleRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = Cream)
        Text(value, style = MaterialTheme.typography.titleMedium, color = if (value.startsWith("+")) Sage else Rose)
    }
    HorizontalDivider(color = Hairline)
}
