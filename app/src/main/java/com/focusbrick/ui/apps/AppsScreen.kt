package com.focusbrick.ui.apps

import android.content.Intent
import android.content.pm.PackageManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.focusbrick.data.repo.AppRuleRepo
import com.focusbrick.domain.model.AppMode
import com.focusbrick.ui.common.*
import com.focusbrick.ui.theme.*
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
                else -> AppMode.BLOCKED
            }
            AppEntry(pkg, label, mode)
        }.filter { it.label.contains(query, ignoreCase = true) || it.packageName.contains(query, ignoreCase = true) }
            .filter {
                when (filter) {
                    "ALLOWED" -> it.mode == AppMode.ALLOWED
                    "BLOCKED" -> it.mode == AppMode.BLOCKED
                    else -> true
                }
            }
            .sortedWith(compareBy({ modeRank(it.mode) }, { it.label.lowercase() }))
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 16.dp)) {
        Text("Apps", style = MaterialTheme.typography.displayMedium, color = Cream)
        Text("Default is blocked. Allow only your essentials.", style = MaterialTheme.typography.bodySmall, color = Muted)
        Spacer(Modifier.height(16.dp))

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Search apps", color = Dim) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = quietFieldColors(),
        )
        Spacer(Modifier.height(12.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("ALL", "ALLOWED", "BLOCKED").forEach { f ->
                val selected = filter == f
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (selected) Periwinkle.copy(alpha = 0.14f) else Frost.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, if (selected) Periwinkle.copy(alpha = 0.35f) else Hairline),
                ) {
                    Text(
                        f.lowercase().replaceFirstChar { it.uppercase() },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) Periwinkle else Muted,
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        if (loading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = Gold, trackColor = Hairline)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 20.dp)) {
            items(entries, key = { it.packageName }) { app ->
                AppRow(app = app, onMode = { vm.setMode(app.packageName, app.label, it) })
            }
        }
    }
}

private fun modeRank(m: AppMode) = when (m) { AppMode.ALLOWED -> 0; AppMode.NEUTRAL -> 1; AppMode.BLOCKED -> 2 }

@Composable
private fun AppRow(app: AppEntry, onMode: (AppMode) -> Unit) {
    QuietCard(accent = if (app.mode == AppMode.ALLOWED) Sage else null) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            AppIconWell(app.packageName, app.label, size = 44.dp)
            Spacer(Modifier.width(13.dp))
            Column(Modifier.weight(1f)) {
                Text(app.label, style = MaterialTheme.typography.titleMedium, color = Cream, maxLines = 1)
                Text(app.packageName, style = MaterialTheme.typography.bodySmall, color = Dim, maxLines = 1)
            }
            Spacer(Modifier.width(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SmallModeChip("Allow", app.mode == AppMode.ALLOWED, Sage) { onMode(AppMode.ALLOWED) }
                SmallModeChip("Block", app.mode == AppMode.BLOCKED, Rose) { onMode(AppMode.BLOCKED) }
            }
        }
    }
}

@Composable
private fun SmallModeChip(label: String, selected: Boolean, color: Color, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (selected) color.copy(alpha = 0.18f) else FrostHi.copy(alpha = 0.6f),
        border = BorderStroke(1.dp, if (selected) color.copy(alpha = 0.5f) else Hairline),
    ) {
        Text(
            label,
            modifier = androidx.compose.ui.Modifier
                .clickable(onClick = onClick)
                .padding(horizontal = 11.dp, vertical = 7.dp),
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) color else Muted,
        )
    }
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
