package com.focusbrick.domain.model

enum class AppMode { ALLOWED, BLOCKED, NEUTRAL }

enum class FocusType { FOCUS, SHORT_BREAK, LONG_BREAK }

data class AppRule(
    val packageName: String,
    val label: String,
    val mode: AppMode = AppMode.BLOCKED
)

data class FocusSession(
    val id: Long = 0,
    val type: FocusType,
    val startAt: Long,
    val endAt: Long? = null,
    val plannedMinutes: Int,
    val completed: Boolean = false,
    val coinsEarned: Int = 0
)

data class Habit(
    val id: Long = 0,
    val title: String,
    val coinReward: Int = 5,
    val schedule: String = "DAILY", // DAILY or WEEKLY
    val lastCompletedAt: Long? = null,
    val streak: Int = 0
)

data class Todo(
    val id: Long = 0,
    val title: String,
    val coinReward: Int = 5,
    val completedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

data class LedgerEntry(
    val id: Long = 0,
    val ts: Long = System.currentTimeMillis(),
    val amount: Int, // + earn, - spend
    val reason: String,
    val refId: String? = null
)

data class SettingsState(
    val strictMode: Boolean = true,
    val dumbMode: Boolean = true,
    val focusMinutes: Int = 25,
    val shortBreakMinutes: Int = 5,
    val longBreakMinutes: Int = 15,
    val sessionsBeforeLongBreak: Int = 4,
    val habitReward: Int = 5,
    val todoReward: Int = 5,
    val focusReward: Int = 10,
    val unlockCostPer10Min: Int = 10,
    val dailyEarnCap: Int = 60,
    val pinHash: String = "", // empty = no pin set
    val onboardingDone: Boolean = false,
    val settingsWindowUntil: Long = 0L, // temporary PIN-unlocked settings window
    val emergencyExitUntil: Long = 0L
)
