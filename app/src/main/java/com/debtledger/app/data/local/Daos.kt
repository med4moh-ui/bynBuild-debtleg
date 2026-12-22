package com.debtledger.app.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

const val PARTY_SELECT = "SELECT p.*, p.rowid AS account_no, " +
    "COALESCE(SUM(CASE WHEN t.direction = 'DEBIT' THEN t.base_amount ELSE -t.base_amount END), 0.0) AS balance, " +
    "MAX(t.created_at) AS last_tx_at " +
    "FROM parties p LEFT JOIN transactions t ON t.party_id = p.id "

const val STATS_FROM = " FROM transactions t JOIN parties p ON p.id = t.party_id " +
    "WHERE t.tx_date BETWEEN :from AND :to " +
    "AND (:partyType IS NULL OR p.type = :partyType) " +
    "AND (:partyId IS NULL OR p.id = :partyId) " +
    "AND (:currency IS NULL OR t.original_currency = :currency) "

const val AMT = "(CASE WHEN :currency IS NULL THEN t.base_amount ELSE t.total_amount END)"

@Dao
interface CurrencyDao {
    @Query("SELECT * FROM currencies ORDER BY is_base_currency DESC, code")
    fun observeAll(): Flow<List<Currency>>

    @Query("SELECT * FROM currencies WHERE code = :code")
    suspend fun get(code: String): Currency?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(currency: Currency)

    @Upsert
    suspend fun upsert(currency: Currency)

    @Delete
    suspend fun delete(currency: Currency)

    @Query("SELECT COUNT(*) FROM transactions WHERE original_currency = :code")
    suspend fun usageCount(code: String): Int
}

@Dao
interface ExchangeRateDao {
    @Insert
    suspend fun insert(rate: ExchangeRate)

    @Query("SELECT rate_to_base FROM exchange_rates WHERE currency_code = :code ORDER BY updated_at DESC, id DESC LIMIT 1")
    suspend fun latestRate(code: String): Double?

    @Query("SELECT * FROM exchange_rates WHERE id IN (SELECT MAX(id) FROM exchange_rates GROUP BY currency_code)")
    fun observeLatest(): Flow<List<ExchangeRate>>
}

@Dao
interface CustomPageDao {
    @Query("SELECT * FROM custom_pages ORDER BY sort_order, created_at")
    fun observeAll(): Flow<List<CustomPage>>

    @Query("SELECT * FROM custom_pages WHERE id = :id")
    suspend fun get(id: String): CustomPage?

    @Query("SELECT COALESCE(MAX(sort_order), -1) FROM custom_pages")
    suspend fun maxOrder(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(page: CustomPage)

    @Upsert
    suspend fun upsert(page: CustomPage)

    @Upsert
    suspend fun upsertAll(pages: List<CustomPage>)

    @Delete
    suspend fun delete(page: CustomPage)
}

@Dao
interface PartyDao {
    @Upsert
    suspend fun upsert(party: Party)

    @Delete
    suspend fun delete(party: Party)

    @Query("SELECT * FROM parties WHERE id = :id")
    suspend fun get(id: String): Party?

    @Query(PARTY_SELECT + "GROUP BY p.id")
    fun observeAllWithBalance(): Flow<List<PartyWithBalance>>

    @Query(PARTY_SELECT + "WHERE p.id = :id GROUP BY p.id")
    fun observeOneWithBalance(id: String): Flow<PartyWithBalance?>

    @Query("SELECT * FROM parties")
    suspend fun observeAllWithBalanceOnce(): List<Party>

    @Query("UPDATE parties SET page_id = :pageId WHERE id IN (:ids)")
    suspend fun movePartiesToPage(ids: List<String>, pageId: String?)
}

@Dao
interface TransactionDao {
    @Upsert
    suspend fun upsert(tx: LedgerTransaction)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun delete(id: String)

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun get(id: String): LedgerTransaction?

    @Query("SELECT * FROM transactions ORDER BY tx_date, created_at")
    suspend fun getAll(): List<LedgerTransaction>

    @Query("SELECT * FROM transactions WHERE party_id = :partyId ORDER BY tx_date ASC, created_at ASC")
    fun observeByParty(partyId: String): Flow<List<LedgerTransaction>>

    @Query(
        "SELECT t.*, p.name AS party_name, p.type AS party_type FROM transactions t " +
            "JOIN parties p ON p.id = t.party_id WHERE t.tx_date BETWEEN :from AND :to " +
            "ORDER BY t.tx_date DESC, t.created_at DESC LIMIT :limit"
    )
    fun observeRecent(from: String, to: String, limit: Int): Flow<List<TransactionWithParty>>

    @Query(
        "SELECT COALESCE(SUM(t.base_amount), 0.0) FROM transactions t JOIN parties p ON p.id = t.party_id " +
            "WHERE t.direction = :direction AND t.tx_date BETWEEN :from AND :to " +
            "AND (:partyType IS NULL OR p.type = :partyType)"
    )
    fun observeSum(direction: String, from: String, to: String, partyType: String?): Flow<Double>

    @Query(
        "SELECT p.type AS party_type, " +
            "SUM(CASE WHEN t.direction = 'DEBIT' THEN t.base_amount ELSE -t.base_amount END) AS balance " +
            "FROM transactions t JOIN parties p ON p.id = t.party_id GROUP BY p.type"
    )
    fun observeBalancesByType(): Flow<List<TypeBalance>>

    @Query(
        "SELECT p.type AS party_type, t.original_currency AS currency, " +
            "SUM(CASE WHEN t.direction = 'DEBIT' THEN t.total_amount ELSE -t.total_amount END) AS balance " +
            "FROM transactions t JOIN parties p ON p.id = t.party_id GROUP BY p.type, t.original_currency"
    )
    fun observeBalancesByTypeAndCurrency(): Flow<List<TypeCurrencyBalance>>

    @Query(
        "SELECT COALESCE(SUM(CASE WHEN t.direction = 'DEBIT' THEN " + AMT + " ELSE 0 END), 0.0) AS debit, " +
            "COALESCE(SUM(CASE WHEN t.direction = 'CREDIT' THEN " + AMT + " ELSE 0 END), 0.0) AS credit, " +
            "COUNT(*) AS cnt" + STATS_FROM
    )
    fun observeStats(from: String, to: String, partyType: String?, partyId: String?, currency: String?): Flow<StatsTotals>

    @Query(
        "SELECT substr(t.tx_date, 1, 7) AS month, " +
            "COALESCE(SUM(CASE WHEN t.direction = 'DEBIT' THEN " + AMT + " ELSE 0 END), 0.0) AS debit, " +
            "COALESCE(SUM(CASE WHEN t.direction = 'CREDIT' THEN " + AMT + " ELSE 0 END), 0.0) AS credit" +
            STATS_FROM + "GROUP BY month ORDER BY month DESC"
    )
    fun observeMonthly(from: String, to: String, partyType: String?, partyId: String?, currency: String?): Flow<List<MonthlyRow>>

    @Query(
        "SELECT t.description AS item, SUM(" + AMT + ") AS total, COUNT(*) AS cnt" + STATS_FROM +
            "AND t.direction = 'DEBIT' AND TRIM(t.description) != '' GROUP BY t.description ORDER BY total DESC"
    )
    fun observeItems(from: String, to: String, partyType: String?, partyId: String?, currency: String?): Flow<List<ItemRow>>
}

@Dao
interface QuickChipDao {
    @Query("SELECT * FROM quick_chips ORDER BY sort_order, id")
    fun observeAll(): Flow<List<QuickChip>>

    @Query("SELECT COUNT(*) FROM quick_chips")
    suspend fun count(): Int

    @Query("SELECT COALESCE(MAX(sort_order), -1) FROM quick_chips")
    suspend fun maxOrder(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(chip: QuickChip): Long

    @Upsert
    suspend fun upsertAll(chips: List<QuickChip>)

    @Delete
    suspend fun delete(chip: QuickChip)

    @Query("UPDATE quick_chips SET usage_count = usage_count + 1 WHERE label = :label")
    suspend fun incrementUsage(label: String)
}

@Dao
interface AppSettingsDao {
    @Query("SELECT * FROM app_settings WHERE id = 1")
    fun observe(): Flow<AppSettings?>

    @Query("SELECT * FROM app_settings WHERE id = 1")
    suspend fun get(): AppSettings?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(settings: AppSettings)

    @Upsert
    suspend fun upsert(settings: AppSettings)
}

@Dao
interface BackupSettingsDao {
    @Query("SELECT * FROM backup_settings WHERE id = 1")
    fun observe(): Flow<BackupSettings?>

    @Query("SELECT * FROM backup_settings WHERE id = 1")
    suspend fun get(): BackupSettings?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(settings: BackupSettings)

    @Upsert
    suspend fun upsert(settings: BackupSettings)
}

@Dao
interface MessageTemplateDao {
    @Query("SELECT * FROM message_templates ORDER BY id")
    fun observeAll(): Flow<List<MessageTemplate>>

    @Query("SELECT COUNT(*) FROM message_templates")
    suspend fun count(): Int

    @Upsert
    suspend fun upsert(template: MessageTemplate)

    @Delete
    suspend fun delete(template: MessageTemplate)
}

@Dao
interface InventoryDao {
    @Query("SELECT * FROM inventory_snapshots ORDER BY snapshot_date DESC, id DESC")
    fun observeAll(): Flow<List<InventorySnapshot>>

    @Insert
    suspend fun insert(snapshot: InventorySnapshot)

    @Delete
    suspend fun delete(snapshot: InventorySnapshot)
}
