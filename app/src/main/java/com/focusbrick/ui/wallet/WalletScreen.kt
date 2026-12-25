package com.focusbrick.ui.wallet

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.focusbrick.data.db.LedgerEntity
import com.focusbrick.data.prefs.SettingsStore
import com.focusbrick.data.repo.WalletRepo
import com.focusbrick.domain.model.SettingsState
import com.focusbrick.ui.common.SectionCard
import com.focusbrick.ui.common.StatChip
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
    val fmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

    val earnedToday = 0 // display hint; source of truth is in store (kept simple)

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item {
            Text("Wallet", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("Earn coins from habits and completed focus sessions. Spend them on temporary unlocks (only when not focusing).", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatChip("Balance", "$balance", modifier = Modifier.weight(1f))
                StatChip("Daily cap", "${s.dailyEarnCap}", modifier = Modifier.weight(1f))
            }
        }
        item {
            SectionCard("Coin rules (strict)") {
                RuleRow("Complete habit", "+${s.habitReward}")
                RuleRow("Complete to-do", "+${s.todoReward}")
                RuleRow("Complete focus session", "+${s.focusReward}")
                RuleRow("Unlock blocked app (10 min)", "-${s.unlockCostPer10Min}")
                Spacer(Modifier.height(8.dp))
                Text("No paid unlock during active focus. No double-claiming the same habit period.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item { Text("History", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) }
        if (ledger.isEmpty()) {
            item { Text("No transactions yet.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        } else {
            items(ledger, key = { it.id }) { entry ->
                LedgerRow(entry, fmt)
            }
        }
    }
}

@Composable
private fun RuleRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Text(value, fontWeight = FontWeight.SemiBold, color = if (value.startsWith("+")) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun LedgerRow(e: LedgerEntity, fmt: SimpleDateFormat) {
    Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(e.reason, fontWeight = FontWeight.Medium)
                Text(fmt.format(Date(e.ts)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                (if (e.amount > 0) "+" else "") + "${e.amount}",
                fontWeight = FontWeight.Bold,
                color = if (e.amount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
            )
        }
    }
}
