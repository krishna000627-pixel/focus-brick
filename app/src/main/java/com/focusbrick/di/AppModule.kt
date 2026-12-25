package com.focusbrick.di

import android.content.Context
import androidx.room.Room
import com.focusbrick.data.db.*
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides @Singleton
    fun db(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, "focusbrick.db")
            .fallbackToDestructiveMigration()
            .build()

    @Provides fun appRuleDao(db: AppDatabase): AppRuleDao = db.appRuleDao()
    @Provides fun focusDao(db: AppDatabase): FocusSessionDao = db.focusSessionDao()
    @Provides fun habitDao(db: AppDatabase): HabitDao = db.habitDao()
    @Provides fun todoDao(db: AppDatabase): TodoDao = db.todoDao()
    @Provides fun ledgerDao(db: AppDatabase): LedgerDao = db.ledgerDao()
    @Provides fun logDao(db: AppDatabase): EnforcementLogDao = db.enforcementLogDao()
}
