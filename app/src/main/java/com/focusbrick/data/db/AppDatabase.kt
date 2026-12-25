package com.focusbrick.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        AppRuleEntity::class,
        FocusSessionEntity::class,
        HabitEntity::class,
        TodoEntity::class,
        LedgerEntity::class,
        EnforcementLogEntity::class,
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun appRuleDao(): AppRuleDao
    abstract fun focusSessionDao(): FocusSessionDao
    abstract fun habitDao(): HabitDao
    abstract fun todoDao(): TodoDao
    abstract fun ledgerDao(): LedgerDao
    abstract fun enforcementLogDao(): EnforcementLogDao
}
