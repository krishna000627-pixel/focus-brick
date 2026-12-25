package com.focusbrick.ui.apps

import android.content.Intent
import android.content.pm.PackageManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.focusbrick.data.db.AppRuleEntity
import com.focusbrick.data.repo.AppRuleRepo
import com.focusbrick.domain.model.AppMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class AppEntry(val packageName: String, val label: String, val mode: AppMode)

@HiltViewModel
class AppsViewModel @Inject constructor(
    private val repo: AppRuleRepo
) : ViewModel() {
    val rules = repo.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setMode(pkg: String, label: String, mode: AppMode) = viewModelScope.launch {
        repo.setMode(pkg, label, mode)
    }
}

@Composable
fun AppsScreen(vm: AppsViewModel = hiltViewModel()) {
    val ctx = LocalContext.current
    val rules by vm.rules.collectAsState()
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("ALL") }
    var installed by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        loading = true
        installed = withContext(Dispatchers.IO) { loadLaunchableApps(ctx.packageManager) }
        loading = false
    }

    val ruleMap = remember(rules) { rules.associateBy { it.packageName } }
    val entries = remember(installed, ruleMap, query, filter) {
        installed.map { (pkg, label) ->
            val mode = when (ruleMap[pkg]?.mode) {
                "ALLOWED" -> AppMode.ALLOWED
                "NEUTRAL" -> AppMode.NEUTRAL
                "BLOCKED" -> AppMode.BLOCKED
                else -> AppMode.BLOCKED // default-deny
            }
            AppEntry(pkg, label, mode)
        }.filter { it.label.contains(query, ignoreCase = true) || it.packageName.contains(query, ignoreCase = true) }
            .filter {
                when (filter) {
                    "ALLOWED" -> it.mode == AppMode.ALLOWED
                    "BLOCKED" -> it.mode == AppMode.BLOCKED
                    "NEUTRAL" -> it.mode == AppMode.NEUTRAL
                    else -> true
                }
            }
            .sortedWith(compareBy({ modeRank(it.mode) }, { it.label.lowercase() }))
    }

    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Text("Apps", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text("Default is BLOCKED. Mark only essentials as Allowed (super strict).", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Search apps") }, singleLine = true)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("ALL", "ALLOWED", "BLOCKED", "NEUTRAL").forEach { f ->
                FilterChip(selected = filter == f, onClick = { filter = f }, label = { Text(f.lowercase().replaceFirstChar { it.uppercase() }) })
            }
        }
        Spacer(Modifier.height(8.dp))
        if (loading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
            items(entries, key = { it.packageName }) { app ->
                AppRow(app = app, onMode = { vm.setMode(app.packageName, app.label, it) })
            }
        }
    }
}

private fun modeRank(m: AppMode) = when (m) { AppMode.ALLOWED -> 0; AppMode.NEUTRAL -> 1; AppMode.BLOCKED -> 2 }

@Composable
private fun AppRow(app: AppEntry, onMode: (AppMode) -> Unit) {
    val ctx = LocalContext.current
    val icon = remember(app.packageName) {
        try { ctx.packageManager.getApplicationIcon(app.packageName) } catch (_: Throwable) { null }
    }
    Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                    if (icon != null) {
                        val bmp = remember(icon) {
                            val w = if (icon.intrinsicWidth > 0) icon.intrinsicWidth else 96
                            val h = if (icon.intrinsicHeight > 0) icon.intrinsicHeight else 96
                            val b = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
                            val c = android.graphics.Canvas(b)
                            icon.setBounds(0, 0, c.width, c.height)
                            icon.draw(c)
                            b
                        }
                        Image(BitmapPainter(bmp.asImageBitmap()), contentDescription = null, modifier = Modifier.size(34.dp))
                    } else {
                        Text(app.label.take(1))
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(app.label, fontWeight = FontWeight.Medium, maxLines = 1)
                Text(app.packageName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                SingleChoiceSeg(app.mode, onMode)
            }
        }
    }
}

@Composable
private fun SingleChoiceSeg(current: AppMode, onMode: (AppMode) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        SmallModeChip("Allow", current == AppMode.ALLOWED) { onMode(AppMode.ALLOWED) }
        SmallModeChip("Block", current == AppMode.BLOCKED) { onMode(AppMode.BLOCKED) }
    }
}

@Composable
private fun SmallModeChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(selected = selected, onClick = onClick, label = { Text(label) })
}

private fun loadLaunchableApps(pm: PackageManager): List<Pair<String, String>> {
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val apps = pm.queryIntentActivities(intent, 0)
    return apps.map { ri ->
        val pkg = ri.activityInfo.packageName
        val label = ri.loadLabel(pm)?.toString() ?: pkg
        pkg to label
    }.distinctBy { it.first }.sortedBy { it.second.lowercase() }
}
