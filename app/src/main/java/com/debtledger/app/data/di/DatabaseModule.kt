package com.debtledger.app.data.di

import android.content.Context
import androidx.room.Room
import com.debtledger.app.data.local.AppDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides @Singleton
    fun db(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, "debt_ledger.db").build()

    @Provides fun currencyDao(db: AppDatabase) = db.currencyDao()
    @Provides fun exchangeRateDao(db: AppDatabase) = db.exchangeRateDao()
    @Provides fun customPageDao(db: AppDatabase) = db.customPageDao()
    @Provides fun partyDao(db: AppDatabase) = db.partyDao()
    @Provides fun transactionDao(db: AppDatabase) = db.transactionDao()
    @Provides fun quickChipDao(db: AppDatabase) = db.quickChipDao()
    @Provides fun appSettingsDao(db: AppDatabase) = db.appSettingsDao()
    @Provides fun backupSettingsDao(db: AppDatabase) = db.backupSettingsDao()
    @Provides fun messageTemplateDao(db: AppDatabase) = db.messageTemplateDao()
    @Provides fun inventoryDao(db: AppDatabase) = db.inventoryDao()
}
