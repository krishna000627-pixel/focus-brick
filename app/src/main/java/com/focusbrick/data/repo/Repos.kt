package com.focusbrick.data.repo

import com.focusbrick.data.db.*
import com.focusbrick.domain.model.AppMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

fun todayKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
fun isSameDay(a: Long, b: Long): Boolean {
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    return fmt.format(Date(a)) == fmt.format(Date(b))
}
fun isSameWeek(a: Long, b: Long): Boolean {
    val fmt = SimpleDateFormat("YYYY-ww", Locale.US)
    return fmt.format(Date(a)) == fmt.format(Date(b))
}

@Singleton
class AppRuleRepo @Inject constructor(private val dao: AppRuleDao) {
    fun observeAll() = dao.observeAll()
    fun observeAllowed() = dao.observeAllowed()
    suspend fun get(pkg: String) = dao.get(pkg)
    suspend fun getMode(pkg: String): AppMode = when (dao.getMode(pkg)) {
        "ALLOWED" -> AppMode.ALLOWED
        "NEUTRAL" -> AppMode.NEUTRAL
        else -> AppMode.BLOCKED // default-deny
    }
    suspend fun setMode(pkg: String, label: String, mode: AppMode) =
        dao.upsert(AppRuleEntity(pkg, label, mode.name))
    suspend fun upsertAll(rules: List<AppRuleEntity>) = dao.upsertAll(rules)
}

@Singleton
class FocusRepo @Inject constructor(private val dao: FocusSessionDao) {
    fun observeRecent() = dao.observeRecent()
    suspend fun start(type: String, plannedMinutes: Int): Long =
        dao.insert(FocusSessionEntity(type = type, startAt = System.currentTimeMillis(), plannedMinutes = plannedMinutes))
    suspend fun finish(id: Long, completed: Boolean, coins: Int) =
        dao.finish(id, System.currentTimeMillis(), completed, coins)
    suspend fun get(id: Long) = dao.get(id)
}

@Singleton
class HabitRepo @Inject constructor(private val dao: HabitDao) {
    fun observeAll() = dao.observeAll()
    suspend fun add(title: String, reward: Int, schedule: String) = dao.insert(HabitEntity(title = title, coinReward = reward, schedule = schedule))
    suspend fun update(h: HabitEntity) = dao.update(h)
    suspend fun get(id: Long) = dao.get(id)
    suspend fun delete(id: Long) = dao.delete(id)
}

@Singleton
class TodoRepo @Inject constructor(private val dao: TodoDao) {
    fun observeAll() = dao.observeAll()
    suspend fun add(title: String, reward: Int) = dao.insert(TodoEntity(title = title, coinReward = reward))
    suspend fun update(t: TodoEntity) = dao.update(t)
    suspend fun get(id: Long) = dao.get(id)
    suspend fun delete(id: Long) = dao.delete(id)
}

@Singleton
class WalletRepo @Inject constructor(private val dao: LedgerDao) {
    fun observeBalance(): Flow<Int> = dao.observeBalance()
    fun observeLedger() = dao.observeRecent()
    suspend fun getBalance(): Int = dao.getBalance()
    suspend fun earn(amount: Int, reason: String, refId: String? = null) {
        if (amount <= 0) return
        dao.insert(LedgerEntity(amount = amount, reason = reason, refId = refId))
    }
    suspend fun spend(amount: Int, reason: String, refId: String? = null): Boolean {
        if (amount <= 0) return false
        val bal = dao.getBalance()
        if (bal < amount) return false
        dao.insert(LedgerEntity(amount = -amount, reason = reason, refId = refId))
        return true
    }
}

@Singleton
class LogRepo @Inject constructor(private val dao: EnforcementLogDao) {
    fun observeRecent() = dao.observeRecent()
    suspend fun log(event: String, detail: String = "") = dao.insert(EnforcementLogEntity(event = event, detail = detail))
}
