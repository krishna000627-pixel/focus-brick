package com.focusbrick.ui.home

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.focusbrick.data.db.AppRuleEntity
import com.focusbrick.data.prefs.SettingsStore
import com.focusbrick.data.repo.AppRuleRepo
import com.focusbrick.data.repo.WalletRepo
import com.focusbrick.domain.model.SettingsState
import com.focusbrick.system.timer.EnforcementService
import com.focusbrick.ui.common.StatChip
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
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
    val dateFmt = remember { SimpleDateFormat("EEEE, MMM d", Locale.getDefault()) }
    val inFocus = focusActive && focusEndAt > now
    val remaining = ((focusEndAt - now).coerceAtLeast(0) / 1000).toInt()
    val mm = remaining / 60
    val ss = remaining % 60

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Spacer(Modifier.height(8.dp))
        Text(timeFmt.format(Date(now)), fontSize = 56.sp, fontWeight = FontWeight.Light, letterSpacing = (-1).sp)
        Text(dateFmt.format(Date(now)), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(16.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatChip("Coins", "$balance", modifier = Modifier.weight(1f))
            StatChip("Mode", if (s.strictMode) "Strict" else "Open", modifier = Modifier.weight(1f))
        }

        Spacer(Modifier.height(16.dp))

        // Focus status card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (inFocus) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
            )
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (inFocus) (if (focusType == "FOCUS") "Focusing" else "Break") else "No active session",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        if (inFocus) String.format("%02d:%02d remaining", mm, ss) else "Start a Pomodoro to earn coins & block distractions",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilledTonalButton(onClick = {
                    if (inFocus) onNavigate("focus")
                    else {
                        EnforcementService.startFocus(ctx, "FOCUS", s.focusMinutes)
                        onNavigate("focus")
                    }
                }) {
                    Icon(if (inFocus) Icons.Filled.Lock else Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (inFocus) "View" else "Start")
                }
            }
        }

        Spacer(Modifier.height(20.dp))
        Text("Allowed apps", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(10.dp))

        if (allowed.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
            ) {
                Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("No allowed apps yet", fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(6.dp))
                    Text("Go to Apps tab to mark apps as Allowed. In strict mode, only Allowed apps open.", style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f, fill = true)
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
    val ctx = LocalContext.current
    val icon = remember(app.packageName) {
        try { ctx.packageManager.getApplicationIcon(app.packageName) } catch (_: Throwable) { null }
    }
    Column(
        modifier = Modifier.clickable(onClick = onClick).padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceVariant, tonalElevation = 2.dp) {
            Box(Modifier.size(52.dp), contentAlignment = Alignment.Center) {
                if (icon != null) {
                    // Render Drawable via AndroidView-less fallback: show initials if no compose-drawable helper.
                    androidx.compose.foundation.Image(
                        painter = drawablePainter(icon),
                        contentDescription = app.label,
                        modifier = Modifier.size(40.dp)
                    )
                } else {
                    Text(app.label.take(1).uppercase(), fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(app.label, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
}

@Composable
private fun drawablePainter(drawable: android.graphics.drawable.Drawable): androidx.compose.ui.graphics.painter.Painter {
    // simple bitmap conversion
    val bitmap = remember(drawable) {
        val w = if (drawable.intrinsicWidth > 0) drawable.intrinsicWidth else 96
        val h = if (drawable.intrinsicHeight > 0) drawable.intrinsicHeight else 96
        val bmp = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bmp)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        bmp
    }
    return androidx.compose.ui.graphics.painter.BitmapPainter(bitmap.asImageBitmap())
}

private fun launchApp(context: Context, pkg: String) {
    val intent = context.packageManager.getLaunchIntentForPackage(pkg) ?: return
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(intent)
}
