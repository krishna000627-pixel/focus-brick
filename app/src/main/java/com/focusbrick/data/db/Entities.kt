package com.focusbrick.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "app_rules")
data class AppRuleEntity(
    @PrimaryKey val packageName: String,
    val label: String,
    val mode: String // ALLOWED, BLOCKED, NEUTRAL
)

@Entity(tableName = "focus_sessions")
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    val startAt: Long,
    val endAt: Long? = null,
    val plannedMinutes: Int,
    val completed: Boolean = false,
    val coinsEarned: Int = 0
)

@Entity(tableName = "habits")
data class HabitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val coinReward: Int = 5,
    val schedule: String = "DAILY",
    val lastCompletedAt: Long? = null,
    val streak: Int = 0,
    val archived: Boolean = false
)

@Entity(tableName = "todos")
data class TodoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val coinReward: Int = 5,
    val completedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "ledger")
data class LedgerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ts: Long = System.currentTimeMillis(),
    val amount: Int,
    val reason: String,
    val refId: String? = null
)

@Entity(tableName = "enforcement_log")
data class EnforcementLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ts: Long = System.currentTimeMillis(),
    val event: String,
    val detail: String = ""
)
