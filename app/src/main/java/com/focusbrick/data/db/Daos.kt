package com.focusbrick.data.db

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface AppRuleDao {
    @Query("SELECT * FROM app_rules ORDER BY label COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<AppRuleEntity>>

    @Query("SELECT * FROM app_rules WHERE mode = 'ALLOWED' ORDER BY label COLLATE NOCASE ASC")
    fun observeAllowed(): Flow<List<AppRuleEntity>>

    @Query("SELECT * FROM app_rules WHERE packageName = :pkg LIMIT 1")
    suspend fun get(pkg: String): AppRuleEntity?

    @Query("SELECT mode FROM app_rules WHERE packageName = :pkg LIMIT 1")
    suspend fun getMode(pkg: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rule: AppRuleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(rules: List<AppRuleEntity>)

    @Query("DELETE FROM app_rules WHERE packageName = :pkg")
    suspend fun delete(pkg: String)
}

@Dao
interface FocusSessionDao {
    @Query("SELECT * FROM focus_sessions ORDER BY startAt DESC LIMIT 100")
    fun observeRecent(): Flow<List<FocusSessionEntity>>

    @Insert
    suspend fun insert(session: FocusSessionEntity): Long

    @Query("UPDATE focus_sessions SET endAt = :endAt, completed = :completed, coinsEarned = :coins WHERE id = :id")
    suspend fun finish(id: Long, endAt: Long, completed: Boolean, coins: Int)

    @Query("SELECT * FROM focus_sessions WHERE id = :id LIMIT 1")
    suspend fun get(id: Long): FocusSessionEntity?
}

@Dao
interface HabitDao {
    @Query("SELECT * FROM habits WHERE archived = 0 ORDER BY id DESC")
    fun observeAll(): Flow<List<HabitEntity>>

    @Insert
    suspend fun insert(habit: HabitEntity): Long

    @Update
    suspend fun update(habit: HabitEntity)

    @Query("SELECT * FROM habits WHERE id = :id LIMIT 1")
    suspend fun get(id: Long): HabitEntity?

    @Query("DELETE FROM habits WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface TodoDao {
    @Query("SELECT * FROM todos ORDER BY completedAt IS NOT NULL ASC, createdAt DESC")
    fun observeAll(): Flow<List<TodoEntity>>

    @Insert
    suspend fun insert(todo: TodoEntity): Long

    @Update
    suspend fun update(todo: TodoEntity)

    @Query("SELECT * FROM todos WHERE id = :id LIMIT 1")
    suspend fun get(id: Long): TodoEntity?

    @Query("DELETE FROM todos WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface LedgerDao {
    @Query("SELECT * FROM ledger ORDER BY ts DESC LIMIT 200")
    fun observeRecent(): Flow<List<LedgerEntity>>

    @Query("SELECT COALESCE(SUM(amount), 0) FROM ledger")
    fun observeBalance(): Flow<Int>

    @Query("SELECT COALESCE(SUM(amount), 0) FROM ledger")
    suspend fun getBalance(): Int

    @Insert
    suspend fun insert(entry: LedgerEntity): Long
}

@Dao
interface EnforcementLogDao {
    @Query("SELECT * FROM enforcement_log ORDER BY ts DESC LIMIT 200")
    fun observeRecent(): Flow<List<EnforcementLogEntity>>

    @Insert
    suspend fun insert(entry: EnforcementLogEntity)

    @Query("DELETE FROM enforcement_log WHERE ts < :beforeTs")
    suspend fun prune(beforeTs: Long)
}
