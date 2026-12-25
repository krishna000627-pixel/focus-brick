package com.focusbrick.ui.habits

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.focusbrick.data.db.HabitEntity
import com.focusbrick.data.db.TodoEntity
import com.focusbrick.data.prefs.SettingsStore
import com.focusbrick.data.repo.HabitRepo
import com.focusbrick.data.repo.TodoRepo
import com.focusbrick.data.repo.WalletRepo
import com.focusbrick.data.repo.isSameDay
import com.focusbrick.data.repo.isSameWeek
import com.focusbrick.data.repo.todayKey
import com.focusbrick.domain.model.SettingsState
import com.focusbrick.ui.common.*
import com.focusbrick.ui.theme.*
import com.focusbrick.util.Sound
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HabitsViewModel @Inject constructor(
    private val habitRepo: HabitRepo,
    private val todoRepo: TodoRepo,
    private val walletRepo: WalletRepo,
    private val settings: SettingsStore,
) : ViewModel() {
    val habits = habitRepo.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val todos = todoRepo.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val balance = walletRepo.observeBalance().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)
    val settingsState = settings.flow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SettingsState())
    val earnedToday = settings.earnedToday.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    fun addHabit(title: String, reward: Int, schedule: String) = viewModelScope.launch {
        habitRepo.add(title.trim(), reward, schedule)
    }
    fun addTodo(title: String, reward: Int) = viewModelScope.launch {
        todoRepo.add(title.trim(), reward)
    }
    fun deleteHabit(id: Long) = viewModelScope.launch { habitRepo.delete(id) }
    fun deleteTodo(id: Long) = viewModelScope.launch { todoRepo.delete(id) }

    fun completeHabit(h: HabitEntity, onResult: (String) -> Unit) = viewModelScope.launch {
        val now = System.currentTimeMillis()
        val already = when (h.schedule) {
            "WEEKLY" -> h.lastCompletedAt != null && isSameWeek(h.lastCompletedAt, now)
            else -> h.lastCompletedAt != null && isSameDay(h.lastCompletedAt, now)
        }
        if (already) { onResult("Already completed for this period."); return@launch }
        val s = settingsState.value
        val dayKey = todayKey()
        val earned = settings.getEarnedToday(dayKey)
        val cap = s.dailyEarnCap
        if (earned >= cap) { onResult("Daily earn cap reached ($cap)."); return@launch }
        val reward = h.coinReward.coerceAtMost((cap - earned).coerceAtLeast(0))
        if (reward <= 0) { onResult("Daily earn cap reached."); return@launch }
        val newStreak = if (h.lastCompletedAt == null) 1 else {
            val last = h.lastCompletedAt
            val oneDay = 24L * 60 * 60 * 1000
            if (h.schedule == "DAILY" && now - last <= 2 * oneDay) h.streak + 1 else if (h.schedule == "WEEKLY") h.streak + 1 else 1
        }
        habitRepo.update(h.copy(lastCompletedAt = now, streak = newStreak))
        walletRepo.earn(reward, "Habit: ${h.title}", "habit:${h.id}:$dayKey")
        settings.recordEarned(reward, dayKey)
        onResult("+$reward")
    }

    fun completeTodo(t: TodoEntity, onResult: (String) -> Unit) = viewModelScope.launch {
        if (t.completedAt != null) { onResult("Already done."); return@launch }
        val s = settingsState.value
        val dayKey = todayKey()
        val earned = settings.getEarnedToday(dayKey)
        val cap = s.dailyEarnCap
        if (earned >= cap) { onResult("Daily earn cap reached ($cap)."); return@launch }
        val reward = t.coinReward.coerceAtMost((cap - earned).coerceAtLeast(0))
        todoRepo.update(t.copy(completedAt = System.currentTimeMillis()))
        if (reward > 0) {
            walletRepo.earn(reward, "To-do: ${t.title}", "todo:${t.id}")
            settings.recordEarned(reward, dayKey)
            onResult("+$reward")
        } else onResult("Done (cap reached, no coins).")
    }
}

@Composable
fun HabitsScreen(vm: HabitsViewModel = hiltViewModel()) {
    val ctx = LocalContext.current
    val habits by vm.habits.collectAsState()
    val todos by vm.todos.collectAsState()
    val balance by vm.balance.collectAsState()
    val s by vm.settingsState.collectAsState()
    val earnedToday by vm.earnedToday.collectAsState()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    var showAddHabit by remember { mutableStateOf(false) }
    var showAddTodo by remember { mutableStateOf(false) }
    var burstTrigger by remember { mutableIntStateOf(0) }
    var burstAmount by remember { mutableIntStateOf(0) }

    fun onReward(msg: String) {
        scope.launch {
            if (msg.startsWith("+")) {
                Sound.coin(ctx)
                burstAmount = msg.removePrefix("+").toIntOrNull() ?: 0
                burstTrigger++
            }
            snackbar.showSnackbar(if (msg.startsWith("+")) "$msg coins earned" else msg)
        }
    }

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            snackbarHost = {
                SnackbarHost(snackbar) { data ->
                    Snackbar(
                        data,
                        containerColor = FrostHi,
                        contentColor = Cream,
                        shape = RoundedCornerShape(16.dp),
                    )
                }
            },
            containerColor = Color.Transparent,
        ) { inner ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(inner).padding(horizontal = 22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp),
            ) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f)) {
                            Text("Habits", style = MaterialTheme.typography.displayMedium, color = Cream)
                            Text("Small promises, paid in coins.", style = MaterialTheme.typography.bodySmall, color = Muted)
                        }
                        CoinPill(balance)
                    }
                }

                item {
                    QuietCard {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Text("EARNED TODAY", style = MaterialTheme.typography.labelSmall, color = Muted)
                            Spacer(Modifier.weight(1f))
                            Text("$earnedToday / ${s.dailyEarnCap}", style = MaterialTheme.typography.titleMedium, color = Gold)
                        }
                        Spacer(Modifier.height(10.dp))
                        val fill by animateFloatAsState(
                            targetValue = (earnedToday.toFloat() / s.dailyEarnCap.coerceAtLeast(1)).coerceIn(0f, 1f),
                            animationSpec = spring(dampingRatio = 0.8f),
                            label = "dailyCap",
                        )
                        Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(Hairline)) {
                            Box(
                                Modifier
                                    .fillMaxWidth(fill)
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .background(Brush.horizontalGradient(listOf(Periwinkle, Gold))),
                            )
                        }
                    }
                }

                item {
                    SectionTitle("Habits", "${habits.size}", action = {
                        TextButton(onClick = { showAddHabit = true }) {
                            Icon(Icons.Filled.Add, contentDescription = null, tint = Gold, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("ADD", style = MaterialTheme.typography.labelSmall, color = Gold)
                        }
                    })
                }

                if (habits.isEmpty()) {
                    item { QuietCard { Text("No habits yet. Add a daily or weekly ritual.", style = MaterialTheme.typography.bodySmall, color = Muted) } }
                } else {
                    items(habits, key = { "h${it.id}" }) { h ->
                        HabitRow(h, onComplete = { vm.completeHabit(h, ::onReward) }, onDelete = { vm.deleteHabit(h.id) })
                    }
                }

                item { Spacer(Modifier.height(6.dp)) }
                item {
                    SectionTitle("To-dos", "${todos.size}", action = {
                        TextButton(onClick = { showAddTodo = true }) {
                            Icon(Icons.Filled.Add, contentDescription = null, tint = Gold, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("ADD", style = MaterialTheme.typography.labelSmall, color = Gold)
                        }
                    })
                }

                if (todos.isEmpty()) {
                    item { QuietCard { Text("No to-dos. Add one thing to finish today.", style = MaterialTheme.typography.bodySmall, color = Muted) } }
                } else {
                    items(todos, key = { "t${it.id}" }) { t ->
                        TodoRow(t, onComplete = { vm.completeTodo(t, ::onReward) }, onDelete = { vm.deleteTodo(t.id) })
                    }
                }
            }
        }
        CoinBurstOverlay(burstTrigger, burstAmount)
    }

    if (showAddHabit) {
        AddItemDialog(title = "New habit", defaultReward = s.habitReward, showSchedule = true,
            onDismiss = { showAddHabit = false },
            onAdd = { title, reward, schedule -> vm.addHabit(title, reward, schedule); showAddHabit = false })
    }
    if (showAddTodo) {
        AddItemDialog(title = "New to-do", defaultReward = s.todoReward, showSchedule = false,
            onDismiss = { showAddTodo = false },
            onAdd = { title, reward, _ -> vm.addTodo(title, reward); showAddTodo = false })
    }
}

@Composable
private fun CheckOrb(done: Boolean, onClick: () -> Unit, color: Color = Sage) {
    val scale by animateFloatAsState(
        targetValue = if (done) 1f else 0.96f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 380f),
        label = "orb",
    )
    Box(
        modifier = Modifier
            .size(46.dp)
            .clip(CircleShape)
            .background(if (done) color.copy(alpha = 0.20f) else FrostHi)
            .border(BorderStroke(1.dp, if (done) color.copy(alpha = 0.65f) else HairlineSolid), CircleShape)
            .clickable(enabled = !done, onClick = onClick)
            .graphicsLayer { scaleX = scale; scaleY = scale },
        contentAlignment = Alignment.Center,
    ) {
        if (done) {
            Icon(Icons.Filled.Check, contentDescription = "Completed", tint = color, modifier = Modifier.size(22.dp))
        } else {
            Box(Modifier.size(9.dp).clip(CircleShape).background(Dim.copy(alpha = 0.5f)))
        }
    }
}

@Composable
private fun HabitRow(h: HabitEntity, onComplete: () -> Unit, onDelete: () -> Unit) {
    val now = System.currentTimeMillis()
    val done = when (h.schedule) {
        "WEEKLY" -> h.lastCompletedAt != null && isSameWeek(h.lastCompletedAt, now)
        else -> h.lastCompletedAt != null && isSameDay(h.lastCompletedAt, now)
    }
    QuietCard(accent = if (done) Sage else null) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            CheckOrb(done, onComplete)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    h.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = if (done) Cream.copy(alpha = 0.78f) else Cream,
                )
                Spacer(Modifier.height(5.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${h.schedule.lowercase().replaceFirstChar { it.uppercase() }} · +${h.coinReward} coins",
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted,
                    )
                    if (h.streak > 0) {
                        Spacer(Modifier.width(8.dp))
                        repeat(minOf(h.streak, 5)) {
                            Box(Modifier.size(5.dp).clip(CircleShape).background(Gold.copy(alpha = 0.85f)))
                            Spacer(Modifier.width(3.dp))
                        }
                    }
                }
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Filled.Close, contentDescription = "Delete", tint = Dim, modifier = Modifier.size(17.dp))
            }
        }
    }
}

@Composable
private fun TodoRow(t: TodoEntity, onComplete: () -> Unit, onDelete: () -> Unit) {
    val done = t.completedAt != null
    QuietCard(accent = if (done) Sage else null) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            CheckOrb(done, onComplete, color = Gold)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    t.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = if (done) Muted else Cream,
                    textDecoration = if (done) TextDecoration.LineThrough else null,
                )
                Spacer(Modifier.height(4.dp))
                Text("+${t.coinReward} coins", style = MaterialTheme.typography.bodySmall, color = if (done) Dim else Gold)
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Filled.Close, contentDescription = "Delete", tint = Dim, modifier = Modifier.size(17.dp))
            }
        }
    }
}

@Composable
private fun AddItemDialog(title: String, defaultReward: Int, showSchedule: Boolean, onDismiss: () -> Unit, onAdd: (String, Int, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var reward by remember { mutableStateOf(defaultReward.toString()) }
    var schedule by remember { mutableStateOf("DAILY") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = FrostHi,
        titleContentColor = Cream,
        textContentColor = Cream,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Title") }, singleLine = true, colors = quietFieldColors())
                OutlinedTextField(value = reward, onValueChange = { if (it.all { c -> c.isDigit() } && it.length <= 3) reward = it }, label = { Text("Coin reward") }, singleLine = true, colors = quietFieldColors())
                if (showSchedule) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = schedule == "DAILY", onClick = { schedule = "DAILY" }, label = { Text("Daily") },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Periwinkle.copy(alpha = 0.2f), selectedLabelColor = Periwinkle))
                        FilterChip(selected = schedule == "WEEKLY", onClick = { schedule = "WEEKLY" }, label = { Text("Weekly") },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Periwinkle.copy(alpha = 0.2f), selectedLabelColor = Periwinkle))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { val r = reward.toIntOrNull() ?: defaultReward; if (name.isNotBlank()) onAdd(name, r.coerceIn(1, 999), schedule) }) {
                Text("Add", color = Gold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = Muted) } }
    )
}
