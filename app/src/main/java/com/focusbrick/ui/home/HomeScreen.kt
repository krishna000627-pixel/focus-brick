package com.focusbrick.ui.home

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.focusbrick.data.db.AppRuleEntity
import com.focusbrick.data.prefs.SettingsStore
import com.focusbrick.data.repo.AppRuleRepo
import com.focusbrick.data.repo.WalletRepo
import com.focusbrick.domain.model.SettingsState
import com.focusbrick.system.timer.EnforcementService
import com.focusbrick.ui.common.*
import com.focusbrick.ui.theme.*
import com.focusbrick.util.Sound
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    appRuleRepo: AppRuleRepo,
    walletRepo: WalletRepo,
    private val settings: SettingsStore,
) : ViewModel() {
    val allowed: StateFlow<List<AppRuleEntity>> = appRuleRepo.observeAllowed()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val balance: StateFlow<Int> = walletRepo.observeBalance()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)
    val settingsState: StateFlow<SettingsState> = settings.flow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SettingsState())
    val focusActive: StateFlow<Boolean> = settings.focusActive
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)
    val focusEndAt: StateFlow<Long> = settings.focusEndAt
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)
    val focusType: StateFlow<String> = settings.focusType
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "FOCUS")
}

@Composable
fun HomeScreen(onNavigate: (String) -> Unit, vm: HomeViewModel = hiltViewModel()) {
    val ctx = LocalContext.current
    val allowed by vm.allowed.collectAsState()
    val balance by vm.balance.collectAsState()
    val s by vm.settingsState.collectAsState()
    val focusActive by vm.focusActive.collectAsState()
    val focusEndAt by vm.focusEndAt.collectAsState()
    val focusType by vm.focusType.collectAsState()

    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(1000); now = System.currentTimeMillis() } }

    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val dateFmt = remember { SimpleDateFormat("EEEE · MMM d", Locale.getDefault()) }
    val inFocus = focusActive && focusEndAt > now
    val remaining = ((focusEndAt - now).coerceAtLeast(0) / 1000).toInt()
    val mm = remaining / 60
    val ss = remaining % 60
    val totalSeconds = (s.focusMinutes * 60).coerceAtLeast(1)
    val progress = if (inFocus) (1f - remaining.toFloat() / totalSeconds).coerceIn(0f, 1f) else 0f
    val focusAccent = if (inFocus) Periwinkle else Gold

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            ModePill(if (s.strictMode) "Strict mode" else "Open", if (s.strictMode) Rose else Muted)
            Spacer(Modifier.weight(1f))
            CoinPill(balance)
        }

        Spacer(Modifier.height(26.dp))

        Text(timeFmt.format(Date(now)), style = MaterialTheme.typography.displayLarge, color = Cream)
        Spacer(Modifier.height(2.dp))
        Text(dateFmt.format(Date(now)).uppercase(), style = MaterialTheme.typography.labelMedium, color = Muted)

        Spacer(Modifier.height(24.dp))

        QuietCard(
            accent = focusAccent,
            modifier = Modifier.clickable {
                if (inFocus) onNavigate("focus")
                else {
                    Sound.start(ctx)
                    EnforcementService.startFocus(ctx, "FOCUS", s.focusMinutes)
                    onNavigate("focus")
                }
            },
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (inFocus) (if (focusType == "FOCUS") "FOCUS IN PROGRESS" else "ON A BREAK") else "READY TO FOCUS",
                        style = MaterialTheme.typography.labelSmall,
                        color = focusAccent,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (inFocus) String.format("%02d:%02d", mm, ss) else "One session",
                        style = MaterialTheme.typography.displaySmall,
                        color = Cream,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (inFocus) "Locked in · no pause, no unlock" else "${s.focusMinutes} min · only Allowed apps open",
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Box(Modifier.size(74.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        val stroke = 4.dp.toPx()
                        val inset = stroke / 2 + 2.dp.toPx()
                        drawCircle(
                            color = focusAccent.copy(alpha = 0.14f),
                            radius = (size.minDimension / 2) - inset,
                            center = Offset(size.width / 2, size.height / 2),
                            style = Stroke(width = stroke),
                        )
                        if (inFocus) {
                            drawArc(
                                color = focusAccent,
                                startAngle = -90f,
                                sweepAngle = 360f * progress,
                                useCenter = false,
                                topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                                size = androidx.compose.ui.geometry.Size(size.width - inset * 2, size.height - inset * 2),
                                style = Stroke(width = stroke, cap = StrokeCap.Round),
                            )
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = if (inFocus) focusAccent.copy(alpha = 0.16f) else Gold,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (inFocus) {
                                Text(
                                    String.format("%02d", remaining / 60),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = focusAccent,
                                )
                            } else {
                                Icon(
                                    Icons.Filled.PlayArrow,
                                    contentDescription = "Start focus",
                                    tint = InkDeep,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(22.dp))
        SectionTitle(
            "Allowed",
            "${allowed.size}",
            action = {
                TextButton(onClick = { onNavigate("apps") }) {
                    Text("MANAGE", style = MaterialTheme.typography.labelSmall, color = Gold)
                }
            }
        )
        Spacer(Modifier.height(14.dp))

        if (allowed.isEmpty()) {
            QuietCard(accent = Gold) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                ) {
                    Text("Your quiet corner", style = MaterialTheme.typography.headlineSmall, color = Cream)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "In strict mode, only apps you mark Allowed can open. Start with Phone, Messages and Clock.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(16.dp))
                    QuietButton("Choose allowed apps", { onNavigate("apps") }, modifier = Modifier.fillMaxWidth())
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f, fill = true),
                contentPadding = PaddingValues(bottom = 8.dp),
            ) {
                items(allowed, key = { it.packageName }) { app ->
                    AllowedAppTile(app = app, onClick = { launchApp(ctx, app.packageName) })
                }
            }
        }
    }
}

@Composable
private fun AllowedAppTile(app: AppRuleEntity, onClick: () -> Unit) {
    Column(
        modifier = Modifier.clickable(onClick = onClick).padding(2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AppIconWell(app.packageName, app.label, size = 62.dp)
        Spacer(Modifier.height(8.dp))
        Text(
            app.label,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            color = Cream,
        )
    }
}

private fun launchApp(context: Context, pkg: String) {
    val intent = context.packageManager.getLaunchIntentForPackage(pkg) ?: return
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(intent)
}
