package com.focusbrick.ui.habits

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
        val earnedToday = settings.getEarnedToday(dayKey)
        val cap = s.dailyEarnCap
        if (earnedToday >= cap) { onResult("Daily earn cap reached ($cap)."); return@launch }
        val reward = h.coinReward.coerceAtMost((cap - earnedToday).coerceAtLeast(0))
        if (reward <= 0) { onResult("Daily earn cap reached."); return@launch }
        val newStreak = if (h.lastCompletedAt == null) 1 else {
            val last = h.lastCompletedAt
            val oneDay = 24L * 60 * 60 * 1000
            if (h.schedule == "DAILY" && now - last <= 2 * oneDay) h.streak + 1 else if (h.schedule == "WEEKLY") h.streak + 1 else 1
        }
        habitRepo.update(h.copy(lastCompletedAt = now, streak = newStreak))
        walletRepo.earn(reward, "Habit: ${h.title}", "habit:${h.id}:$dayKey")
        settings.recordEarned(reward, dayKey)
        onResult("+$reward coins")
    }

    fun completeTodo(t: TodoEntity, onResult: (String) -> Unit) = viewModelScope.launch {
        if (t.completedAt != null) { onResult("Already done."); return@launch }
        val s = settingsState.value
        val dayKey = todayKey()
        val earnedToday = settings.getEarnedToday(dayKey)
        val cap = s.dailyEarnCap
        if (earnedToday >= cap) { onResult("Daily earn cap reached ($cap)."); return@launch }
        val reward = t.coinReward.coerceAtMost((cap - earnedToday).coerceAtLeast(0))
        todoRepo.update(t.copy(completedAt = System.currentTimeMillis()))
        if (reward > 0) {
            walletRepo.earn(reward, "To-do: ${t.title}", "todo:${t.id}")
            settings.recordEarned(reward, dayKey)
            onResult("+$reward coins")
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
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    var showAddHabit by remember { mutableStateOf(false) }
    var showAddTodo by remember { mutableStateOf(false) }

    Scaffold(snackbarHost = { SnackbarHost(snackbar) }, containerColor = MaterialTheme.colorScheme.background) { inner ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(inner).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Habits & To-dos", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        Text("Complete tasks to earn coins. No double-claims.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                        Text("$balance 🪙", modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), fontWeight = FontWeight.Bold)
                    }
                }
            }

            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Habits", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    TextButton(onClick = { showAddHabit = true }) { Icon(Icons.Default.Add, null); Spacer(Modifier.width(4.dp)); Text("Add") }
                }
            }

            if (habits.isEmpty()) {
                item { EmptyCard("No habits yet. Add one you want to build.") }
            } else {
                items(habits, key = { "h${it.id}" }) { h ->
                    HabitRow(h, onComplete = {
                        vm.completeHabit(h) { msg -> scope.launch { if (msg.startsWith("+")) Sound.coin(ctx); snackbar.showSnackbar(msg) } }
                    }, onDelete = { vm.deleteHabit(h.id) })
                }
            }

            item {
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("To-dos", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    TextButton(onClick = { showAddTodo = true }) { Icon(Icons.Default.Add, null); Spacer(Modifier.width(4.dp)); Text("Add") }
                }
            }

            if (todos.isEmpty()) {
                item { EmptyCard("No to-dos. Add something you need to get done.") }
            } else {
                items(todos, key = { "t${it.id}" }) { t ->
                    TodoRow(t, onComplete = {
                        vm.completeTodo(t) { msg -> scope.launch { if (msg.startsWith("+")) Sound.coin(ctx); snackbar.showSnackbar(msg) } }
                    }, onDelete = { vm.deleteTodo(t.id) })
                }
            }
        }
    }

    if (showAddHabit) {
        AddItemDialog(
            title = "New habit",
            defaultReward = s.habitReward,
            showSchedule = true,
            onDismiss = { showAddHabit = false },
            onAdd = { title, reward, schedule -> vm.addHabit(title, reward, schedule); showAddHabit = false }
        )
    }
    if (showAddTodo) {
        AddItemDialog(
            title = "New to-do",
            defaultReward = s.todoReward,
            showSchedule = false,
            onDismiss = { showAddTodo = false },
            onAdd = { title, reward, _ -> vm.addTodo(title, reward); showAddTodo = false }
        )
    }
}

@Composable
private fun HabitRow(h: HabitEntity, onComplete: () -> Unit, onDelete: () -> Unit) {
    val now = System.currentTimeMillis()
    val done = when (h.schedule) {
        "WEEKLY" -> h.lastCompletedAt != null && isSameWeek(h.lastCompletedAt, now)
        else -> h.lastCompletedAt != null && isSameDay(h.lastCompletedAt, now)
    }
    Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(h.title, fontWeight = FontWeight.Medium)
                Text("${h.schedule.lowercase().replaceFirstChar { it.uppercase() }} · +${h.coinReward} coins · streak ${h.streak}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
            FilledTonalButton(onClick = onComplete, enabled = !done) {
                Icon(Icons.Default.Check, null)
                Spacer(Modifier.width(4.dp))
                Text(if (done) "Done" else "Do")
            }
        }
    }
}

@Composable
private fun TodoRow(t: TodoEntity, onComplete: () -> Unit, onDelete: () -> Unit) {
    val done = t.completedAt != null
    Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(t.title, fontWeight = FontWeight.Medium, textDecoration = if (done) TextDecoration.LineThrough else null)
                Text("+${t.coinReward} coins", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
            if (!done) {
                FilledTonalButton(onClick = onComplete) { Text("Done") }
            } else {
                Text("Done", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun EmptyCard(text: String) {
    Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f))) {
        Text(text, modifier = Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun AddItemDialog(title: String, defaultReward: Int, showSchedule: Boolean, onDismiss: () -> Unit, onAdd: (String, Int, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var reward by remember { mutableStateOf(defaultReward.toString()) }
    var schedule by remember { mutableStateOf("DAILY") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Title") }, singleLine = true)
                OutlinedTextField(value = reward, onValueChange = { if (it.all { c -> c.isDigit() } && it.length <= 3) reward = it }, label = { Text("Coin reward") }, singleLine = true)
                if (showSchedule) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = schedule == "DAILY", onClick = { schedule = "DAILY" }, label = { Text("Daily") })
                        FilterChip(selected = schedule == "WEEKLY", onClick = { schedule = "WEEKLY" }, label = { Text("Weekly") })
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { val r = reward.toIntOrNull() ?: defaultReward; if (name.isNotBlank()) onAdd(name, r.coerceIn(1, 999), schedule) }) { Text("Add") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
