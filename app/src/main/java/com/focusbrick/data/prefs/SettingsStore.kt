package com.focusbrick.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.focusbrick.data.repo.todayKey
import com.focusbrick.domain.model.SettingsState
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore by preferencesDataStore("settings")

@Singleton
class SettingsStore @Inject constructor(@ApplicationContext private val context: Context) {
    private object K {
        val STRICT = booleanPreferencesKey("strict_mode")
        val DUMB = booleanPreferencesKey("dumb_mode")
        val FOCUS_MIN = intPreferencesKey("focus_min")
        val SHORT_MIN = intPreferencesKey("short_break_min")
        val LONG_MIN = intPreferencesKey("long_break_min")
        val SESSIONS_BEFORE_LONG = intPreferencesKey("sessions_before_long")
        val HABIT_REWARD = intPreferencesKey("habit_reward")
        val TODO_REWARD = intPreferencesKey("todo_reward")
        val FOCUS_REWARD = intPreferencesKey("focus_reward")
        val UNLOCK_COST = intPreferencesKey("unlock_cost_10m")
        val DAILY_CAP = intPreferencesKey("daily_earn_cap")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val ONBOARDING = booleanPreferencesKey("onboarding_done")
        val SETTINGS_WINDOW_UNTIL = longPreferencesKey("settings_window_until")
        val EMERGENCY_UNTIL = longPreferencesKey("emergency_exit_until")
        // runtime focus state
        val FOCUS_ACTIVE = booleanPreferencesKey("focus_active")
        val FOCUS_END_AT = longPreferencesKey("focus_end_at")
        val FOCUS_TYPE = stringPreferencesKey("focus_type")
        val FOCUS_SESSION_ID = longPreferencesKey("focus_session_id")
        val BLOCKED_PKG_TEMP_UNLOCK_UNTIL = longPreferencesKey("temp_unlock_until")
        val TEMP_UNLOCK_PKG = stringPreferencesKey("temp_unlock_pkg")
        val EARNED_TODAY = intPreferencesKey("earned_today")
        val EARNED_DAY = stringPreferencesKey("earned_day")
    }

    val earnedToday: Flow<Int> = context.dataStore.data.map { p ->
        if ((p[K.EARNED_DAY] ?: "") == todayKey()) (p[K.EARNED_TODAY] ?: 0) else 0
    }

    val flow: Flow<SettingsState> = context.dataStore.data.map { p ->
        SettingsState(
            strictMode = p[K.STRICT] ?: true,
            dumbMode = p[K.DUMB] ?: true,
            focusMinutes = p[K.FOCUS_MIN] ?: 25,
            shortBreakMinutes = p[K.SHORT_MIN] ?: 5,
            longBreakMinutes = p[K.LONG_MIN] ?: 15,
            sessionsBeforeLongBreak = p[K.SESSIONS_BEFORE_LONG] ?: 4,
            habitReward = p[K.HABIT_REWARD] ?: 5,
            todoReward = p[K.TODO_REWARD] ?: 5,
            focusReward = p[K.FOCUS_REWARD] ?: 10,
            unlockCostPer10Min = p[K.UNLOCK_COST] ?: 10,
            dailyEarnCap = p[K.DAILY_CAP] ?: 60,
            pinHash = p[K.PIN_HASH] ?: "",
            onboardingDone = p[K.ONBOARDING] ?: false,
            settingsWindowUntil = p[K.SETTINGS_WINDOW_UNTIL] ?: 0L,
            emergencyExitUntil = p[K.EMERGENCY_UNTIL] ?: 0L,
        )
    }

    val focusActive: Flow<Boolean> = context.dataStore.data.map { it[K.FOCUS_ACTIVE] ?: false }
    val focusEndAt: Flow<Long> = context.dataStore.data.map { it[K.FOCUS_END_AT] ?: 0L }
    val focusType: Flow<String> = context.dataStore.data.map { it[K.FOCUS_TYPE] ?: "FOCUS" }
    val focusSessionId: Flow<Long> = context.dataStore.data.map { it[K.FOCUS_SESSION_ID] ?: 0L }
    val tempUnlockUntil: Flow<Long> = context.dataStore.data.map { it[K.BLOCKED_PKG_TEMP_UNLOCK_UNTIL] ?: 0L }
    val tempUnlockPkg: Flow<String> = context.dataStore.data.map { it[K.TEMP_UNLOCK_PKG] ?: "" }

    suspend fun setOnboardingDone(v: Boolean) = context.dataStore.edit { it[K.ONBOARDING] = v }
    suspend fun setStrictMode(v: Boolean) = context.dataStore.edit { it[K.STRICT] = v }
    suspend fun setDumbMode(v: Boolean) = context.dataStore.edit { it[K.DUMB] = v }
    suspend fun setPinHash(hash: String) = context.dataStore.edit { it[K.PIN_HASH] = hash }
    suspend fun setSettingsWindowUntil(ts: Long) = context.dataStore.edit { it[K.SETTINGS_WINDOW_UNTIL] = ts }
    suspend fun setEmergencyExitUntil(ts: Long) = context.dataStore.edit { it[K.EMERGENCY_UNTIL] = ts }

    suspend fun setFocus(active: Boolean, endAt: Long = 0L, type: String = "FOCUS", sessionId: Long = 0L) {
        context.dataStore.edit {
            it[K.FOCUS_ACTIVE] = active
            it[K.FOCUS_END_AT] = endAt
            it[K.FOCUS_TYPE] = type
            it[K.FOCUS_SESSION_ID] = sessionId
        }
    }

    suspend fun setTempUnlock(pkg: String, until: Long) {
        context.dataStore.edit {
            it[K.TEMP_UNLOCK_PKG] = pkg
            it[K.BLOCKED_PKG_TEMP_UNLOCK_UNTIL] = until
        }
    }

    suspend fun clearTempUnlock() = setTempUnlock("", 0L)

    suspend fun updateDurations(focus: Int, shortB: Int, longB: Int, beforeLong: Int) {
        context.dataStore.edit {
            it[K.FOCUS_MIN] = focus; it[K.SHORT_MIN] = shortB; it[K.LONG_MIN] = longB; it[K.SESSIONS_BEFORE_LONG] = beforeLong
        }
    }

    suspend fun updateRewards(habit: Int, todo: Int, focus: Int, unlockCost: Int, cap: Int) {
        context.dataStore.edit {
            it[K.HABIT_REWARD] = habit; it[K.TODO_REWARD] = todo; it[K.FOCUS_REWARD] = focus
            it[K.UNLOCK_COST] = unlockCost; it[K.DAILY_CAP] = cap
        }
    }

    suspend fun recordEarned(amount: Int, dayKey: String): Boolean {
        var allowed = false
        context.dataStore.edit { p ->
            val currentDay = p[K.EARNED_DAY] ?: ""
            val earned = if (currentDay == dayKey) (p[K.EARNED_TODAY] ?: 0) else 0
            val cap = p[K.DAILY_CAP] ?: 60
            if (earned + amount <= cap) {
                p[K.EARNED_DAY] = dayKey
                p[K.EARNED_TODAY] = earned + amount
                allowed = true
            } else {
                // allow partial up to cap
                val remaining = (cap - earned).coerceAtLeast(0)
                if (remaining > 0) {
                    p[K.EARNED_DAY] = dayKey
                    p[K.EARNED_TODAY] = cap
                    allowed = true
                }
            }
        }
        return allowed
    }

    suspend fun getEarnedToday(dayKey: String): Int {
        var v = 0
        context.dataStore.edit { p ->
            val currentDay = p[K.EARNED_DAY] ?: ""
            v = if (currentDay == dayKey) (p[K.EARNED_TODAY] ?: 0) else 0
        }
        return v
    }
}
