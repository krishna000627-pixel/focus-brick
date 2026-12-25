package com.focusbrick.ui.focus

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.focusbrick.data.db.FocusSessionEntity
import com.focusbrick.data.prefs.SettingsStore
import com.focusbrick.data.repo.FocusRepo
import com.focusbrick.domain.model.SettingsState
import com.focusbrick.system.timer.EnforcementService
import com.focusbrick.ui.common.SectionCard
import com.focusbrick.util.Sound
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class FocusViewModel @Inject constructor(
    focusRepo: FocusRepo,
    settings: SettingsStore,
) : ViewModel() {
    val sessions = focusRepo.observeRecent().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val settingsState = settings.flow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SettingsState())
    val focusActive = settings.focusActive.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)
    val focusEndAt = settings.focusEndAt.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)
    val focusType = settings.focusType.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "FOCUS")
}

@Composable
fun FocusScreen(vm: FocusViewModel = hiltViewModel()) {
    val ctx = LocalContext.current
    val s by vm.settingsState.collectAsState()
    val active by vm.focusActive.collectAsState()
    val endAt by vm.focusEndAt.collectAsState()
    val type by vm.focusType.collectAsState()
    val sessions by vm.sessions.collectAsState()

    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(1000); now = System.currentTimeMillis() } }

    val inFocus = active && endAt > now
    val remaining = ((endAt - now).coerceAtLeast(0) / 1000).toInt()
    val mm = remaining / 60
    val ss = remaining % 60
    val totalSeconds = when (type) {
        "SHORT_BREAK" -> s.shortBreakMinutes * 60
        "LONG_BREAK" -> s.longBreakMinutes * 60
        else -> s.focusMinutes * 60
    }.coerceAtLeast(1)
    val progress = if (inFocus) 1f - (remaining.toFloat() / totalSeconds.toFloat()) else 0f

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item {
            Text("Focus", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("Pomodoro. Strict mode: no pause, no paid unlock during focus.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        item {
            Card(shape = RoundedCornerShape(28.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        when (type) { "SHORT_BREAK" -> "Short break"; "LONG_BREAK" -> "Long break"; else -> "Focus" },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(12.dp))
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(220.dp)) {
                        CircularProgressIndicator(
                            progress = { if (inFocus) progress.coerceIn(0f, 1f) else 0f },
                            modifier = Modifier.fillMaxSize(),
                            strokeWidth = 10.dp,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        )
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                if (inFocus) String.format("%02d:%02d", mm, ss) else String.format("%02d:00", s.focusMinutes),
                                fontSize = 44.sp,
                                fontWeight = FontWeight.Light
                            )
                            Text(if (inFocus) "remaining" else "ready", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    if (inFocus) {
                        Text("Session is locked in. You can stop it (logged) from Settings with PIN.", textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Button(onClick = {
                                Sound.start(ctx)
                                EnforcementService.startFocus(ctx, "FOCUS", s.focusMinutes)
                            }) { Text("Start ${s.focusMinutes} min focus") }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { EnforcementService.startFocus(ctx, "SHORT_BREAK", s.shortBreakMinutes) }) { Text("Short break") }
                            OutlinedButton(onClick = { EnforcementService.startFocus(ctx, "LONG_BREAK", s.longBreakMinutes) }) { Text("Long break") }
                        }
                    }
                }
            }
        }

        item { SectionCard("Recent sessions") {
            if (sessions.isEmpty()) {
                Text("No sessions yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                sessions.take(10).forEach { sess -> SessionRow(sess) }
            }
        } }
    }
}

@Composable
private fun SessionRow(s: FocusSessionEntity) {
    val fmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }
    val label = when (s.type) { "SHORT_BREAK" -> "Short break"; "LONG_BREAK" -> "Long break"; else -> "Focus" }
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, fontWeight = FontWeight.Medium)
            Text(fmt.format(Date(s.startAt)) + " · ${s.plannedMinutes} min", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            when {
                s.completed && s.coinsEarned > 0 -> "+${s.coinsEarned} 🪙"
                s.completed -> "Done"
                s.endAt == null -> "…"
                else -> "Stopped"
            },
            style = MaterialTheme.typography.labelLarge,
            color = if (s.completed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
