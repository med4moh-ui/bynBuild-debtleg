package com.debtledger.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        Currency::class, ExchangeRate::class, CustomPage::class, Party::class,
        LedgerTransaction::class, QuickChip::class, BackupSettings::class,
        AppSettings::class, MessageTemplate::class, InventorySnapshot::class,
    ],
    version = 1,
    exportSchema = false,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun currencyDao(): CurrencyDao
    abstract fun exchangeRateDao(): ExchangeRateDao
    abstract fun customPageDao(): CustomPageDao
    abstract fun partyDao(): PartyDao
    abstract fun transactionDao(): TransactionDao
    abstract fun quickChipDao(): QuickChipDao
    abstract fun appSettingsDao(): AppSettingsDao
    abstract fun backupSettingsDao(): BackupSettingsDao
    abstract fun messageTemplateDao(): MessageTemplateDao
    abstract fun inventoryDao(): InventoryDao
}
