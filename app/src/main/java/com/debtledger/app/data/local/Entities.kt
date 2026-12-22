package com.debtledger.app.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate

@Entity(tableName = "currencies")
data class Currency(
    @PrimaryKey val code: String,
    val name: String,
    val symbol: String,
    @ColumnInfo(name = "is_default") val isDefault: Boolean = false,
    @ColumnInfo(name = "is_base_currency") val isBaseCurrency: Boolean = false,
)

@Entity(
    tableName = "exchange_rates",
    foreignKeys = [ForeignKey(Currency::class, ["code"], ["currency_code"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("currency_code")],
)
data class ExchangeRate(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "currency_code") val currencyCode: String,
    @ColumnInfo(name = "rate_to_base") val rateToBase: Double,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(tableName = "custom_pages")
data class CustomPage(
    @PrimaryKey val id: String,
    val title: String,
    @ColumnInfo(name = "sort_order") val sortOrder: Int,
    @ColumnInfo(name = "is_default") val isDefault: Boolean = false,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

@Entity(
    tableName = "parties",
    foreignKeys = [ForeignKey(CustomPage::class, ["id"], ["page_id"], onDelete = ForeignKey.SET_NULL)],
    indices = [Index("page_id")],
)
data class Party(
    @PrimaryKey val id: String,
    val name: String,
    val type: PartyType,
    val phone: String? = null,
    val note: String? = null,
    @ColumnInfo(name = "page_id") val pageId: String? = null,
    @ColumnInfo(name = "credit_limit") val creditLimit: Double? = null,
    @ColumnInfo(name = "due_date") val dueDate: LocalDate? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

@Entity(
    tableName = "transactions",
    foreignKeys = [ForeignKey(Party::class, ["id"], ["party_id"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("party_id"), Index("tx_date"), Index("original_currency")],
)
data class LedgerTransaction(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "party_id") val partyId: String,
    val direction: Direction,
    @ColumnInfo(name = "original_currency") val originalCurrency: String,
    @ColumnInfo(name = "original_amount") val originalAmount: Double,
    val quantity: Int? = null,
    @ColumnInfo(name = "total_amount") val totalAmount: Double,
    @ColumnInfo(name = "exchange_rate_used") val exchangeRateUsed: Double,
    @ColumnInfo(name = "base_amount") val baseAmount: Double,
    @ColumnInfo(name = "tx_date") val txDate: LocalDate,
    val description: String = "",
    @ColumnInfo(name = "receipt_image_path") val receiptImagePath: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

@Entity(tableName = "quick_chips", indices = [Index(value = ["label"], unique = true)])
data class QuickChip(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    @ColumnInfo(name = "usage_count") val usageCount: Int = 0,
    @ColumnInfo(name = "sort_order") val sortOrder: Int = 0,
)

@Entity(tableName = "backup_settings")
data class BackupSettings(
    @PrimaryKey val id: Int = 1,
    val enabled: Boolean = false,
    val frequency: BackupFrequency = BackupFrequency.DAILY,
    @ColumnInfo(name = "time_of_day") val timeOfDay: String = "02:00",
    @ColumnInfo(name = "max_backups") val maxBackups: Int = 5,
    @ColumnInfo(name = "last_backup_at") val lastBackupAt: Long? = null,
    val locations: String = "LOCAL",
)

@Entity(tableName = "app_settings")
data class AppSettings(
    @PrimaryKey val id: Int = 1,
    @ColumnInfo(name = "shop_name") val shopName: String = "",
    @ColumnInfo(name = "shop_logo_path") val shopLogoPath: String? = null,
    @ColumnInfo(name = "shop_phone") val shopPhone: String? = null,
    @ColumnInfo(name = "shop_email") val shopEmail: String? = null,
    @ColumnInfo(name = "base_currency") val baseCurrency: String = "YER",
    val language: Language = Language.AR,
    @ColumnInfo(name = "auto_message_enabled") val autoMessageEnabled: Boolean = false,
    @ColumnInfo(name = "theme_mode") val themeMode: ThemeMode = ThemeMode.SYSTEM,
    @ColumnInfo(name = "font_scale") val fontScale: Float = 1.0f,
    @ColumnInfo(name = "accent_color") val accentColor: String = "#059669",
    @ColumnInfo(name = "invoice_template") val invoiceTemplate: Int = 1,
    @ColumnInfo(name = "dashboard_widgets") val dashboardWidgets: String = "TOTALS,QUICK_ACTIONS,DEBT_STAT,PAYMENT_STAT,RECENT",
    @ColumnInfo(name = "accounts_sort_method") val accountsSortMethod: String = "CREATED_DESC",
)

@Entity(tableName = "message_templates")
data class MessageTemplate(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val body: String,
)

@Entity(tableName = "inventory_snapshots")
data class InventorySnapshot(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "snapshot_date") val snapshotDate: LocalDate,
    @ColumnInfo(name = "cash_in_vault") val cashInVault: Double,
    @ColumnInfo(name = "goods_value") val goodsValue: Double,
    @ColumnInfo(name = "total_receivables_base") val totalReceivablesBase: Double,
    @ColumnInfo(name = "total_payables_base") val totalPayablesBase: Double,
    val difference: Double,
    val note: String? = null,
)
