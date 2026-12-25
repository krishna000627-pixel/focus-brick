package com.focusbrick.ui.focus

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.focusbrick.data.db.FocusSessionEntity
import com.focusbrick.data.prefs.SettingsStore
import com.focusbrick.data.repo.FocusRepo
import com.focusbrick.domain.model.SettingsState
import com.focusbrick.system.timer.EnforcementService
import com.focusbrick.ui.common.*
import com.focusbrick.ui.theme.*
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

private data class FocusMode(val key: String, val label: String)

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

    var selected by remember { mutableStateOf("FOCUS") }
    val modes = listOf(FocusMode("FOCUS", "Focus"), FocusMode("SHORT_BREAK", "Short break"), FocusMode("LONG_BREAK", "Long break"))

    val inFocus = active && endAt > now
    val effectiveType = if (inFocus) type else selected
    val remaining = ((endAt - now).coerceAtLeast(0) / 1000).toInt()
    val mm = remaining / 60
    val ss = remaining % 60
    val totalSeconds = when (effectiveType) {
        "SHORT_BREAK" -> s.shortBreakMinutes * 60
        "LONG_BREAK" -> s.longBreakMinutes * 60
        else -> s.focusMinutes * 60
    }.coerceAtLeast(1)
    val idleSeconds = when (selected) {
        "SHORT_BREAK" -> s.shortBreakMinutes * 60
        "LONG_BREAK" -> s.longBreakMinutes * 60
        else -> s.focusMinutes * 60
    }
    val progress = if (inFocus) (1f - remaining.toFloat() / totalSeconds).coerceIn(0f, 1f) else 0f
    val accent = if (inFocus) {
        if (type == "FOCUS") Periwinkle else Sage
    } else if (selected == "FOCUS") Periwinkle else Sage

    val infinite = rememberInfiniteTransition(label = "breath")
    val pulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse",
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp),
    ) {
        item {
            Text("Focus", style = MaterialTheme.typography.displayMedium, color = Cream)
            Text("No pause. No paid unlock. Just the work.", style = MaterialTheme.typography.bodySmall, color = Muted)
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                modes.forEach { m ->
                    val isSelected = effectiveType == m.key
                    val c = if (m.key == "FOCUS") Periwinkle else Sage
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (isSelected) c.copy(alpha = 0.14f) else Frost.copy(alpha = 0.6f),
                        border = BorderStroke(1.dp, if (isSelected) c.copy(alpha = 0.4f) else Hairline),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            m.label.uppercase(),
                            modifier = Modifier.padding(vertical = 9.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) c else Muted,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }

        item {
            QuietCard(accent = accent) {
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    ModePill(
                        when (effectiveType) {
                            "SHORT_BREAK" -> "Short break"
                            "LONG_BREAK" -> "Long break"
                            else -> "Focus session"
                        },
                        accent,
                    )
                    Spacer(Modifier.height(20.dp))
                    Box(Modifier.size(248.dp), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.fillMaxSize()) {
                            val center = Offset(size.width / 2, size.height / 2)
                            val outerR = size.minDimension / 2 - 4.dp.toPx()
                            val arcInset = 14.dp.toPx()
                            val arcSize = Size(size.width - arcInset * 2, size.height - arcInset * 2)
                            val stroke = 9.dp.toPx()

                            if (inFocus) {
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(accent.copy(alpha = 0.16f + 0.05f * pulse), Color.Transparent),
                                        center = center,
                                        radius = outerR * (0.92f + 0.04f * pulse),
                                    ),
                                    radius = outerR * (0.92f + 0.04f * pulse),
                                    center = center,
                                )
                            }
                            drawCircle(
                                color = Hairline,
                                radius = outerR,
                                center = center,
                                style = Stroke(width = 1.dp.toPx()),
                            )
                            drawCircle(
                                color = accent.copy(alpha = 0.09f),
                                radius = outerR - 26.dp.toPx(),
                                center = center,
                                style = Stroke(width = 1.dp.toPx()),
                            )
                            drawArc(
                                color = accent.copy(alpha = 0.11f),
                                startAngle = -90f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = Offset(arcInset, arcInset),
                                size = arcSize,
                                style = Stroke(width = stroke),
                            )
                            if (inFocus) {
                                drawArc(
                                    color = accent,
                                    startAngle = -90f,
                                    sweepAngle = 360f * progress,
                                    useCenter = false,
                                    topLeft = Offset(arcInset, arcInset),
                                    size = arcSize,
                                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                if (inFocus) String.format("%02d:%02d", mm, ss)
                                else String.format("%02d:%02d", idleSeconds / 60, idleSeconds % 60),
                                style = MaterialTheme.typography.displayMedium.copy(fontFeatureSettings = "\"tnum\""),
                                color = Cream,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                if (inFocus) "REMAINING" else "READY",
                                style = MaterialTheme.typography.labelMedium,
                                color = Muted,
                            )
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                    if (inFocus) {
                        Text(
                            if (type == "FOCUS") "Locked in · +${s.focusReward} coins on completion"
                            else "Rest now · distractions stay locked until break ends",
                            style = MaterialTheme.typography.bodyMedium,
                            color = accent,
                            textAlign = TextAlign.Center,
                        )
                    } else {
                        QuietButton(
                            "Begin ${modes.first { it.key == selected }.label.lowercase()}",
                            onClick = {
                                Sound.start(ctx)
                                EnforcementService.startFocus(ctx, selected, idleSeconds / 60)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            accent = accent,
                            icon = { Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp)) },
                        )
                    }
                }
            }
        }

        item { SectionTitle("Session log", "${sessions.size}") }
        item {
            QuietCard {
                if (sessions.isEmpty()) {
                    Text("No sessions yet. Start one to earn coins.", style = MaterialTheme.typography.bodySmall, color = Muted)
                } else {
                    sessions.take(12).forEach { sess -> SessionRow(sess) }
                }
            }
        }
    }
}

@Composable
private fun SessionRow(s: FocusSessionEntity) {
    val fmt = remember { SimpleDateFormat("MMM d · HH:mm", Locale.getDefault()) }
    val label = when (s.type) { "SHORT_BREAK" -> "Short break"; "LONG_BREAK" -> "Long break"; else -> "Focus" }
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium, color = Cream)
            Text(fmt.format(Date(s.startAt)) + " · ${s.plannedMinutes} min", style = MaterialTheme.typography.bodySmall, color = Muted)
        }
        Text(
            when {
                s.completed && s.coinsEarned > 0 -> "+${s.coinsEarned} coins"
                s.completed -> "Done"
                s.endAt == null -> "Active"
                else -> "Stopped"
            },
            style = MaterialTheme.typography.titleMedium,
            color = if (s.completed) Sage else Muted,
        )
    }
    HorizontalDivider(color = Hairline)
}
