package com.debtledger.app.data.repository

import com.debtledger.app.R
import com.debtledger.app.data.local.AppSettings
import com.debtledger.app.data.local.AppSettingsDao
import com.debtledger.app.data.local.BackupSettings
import com.debtledger.app.data.local.BackupSettingsDao
import com.debtledger.app.data.local.Currency
import com.debtledger.app.data.local.CurrencyDao
import com.debtledger.app.data.local.CustomPage
import com.debtledger.app.data.local.CustomPageDao
import com.debtledger.app.data.local.ExchangeRate
import com.debtledger.app.data.local.ExchangeRateDao
import com.debtledger.app.data.local.InventoryDao
import com.debtledger.app.data.local.InventorySnapshot
import com.debtledger.app.data.local.ItemRow
import com.debtledger.app.data.local.LedgerTransaction
import com.debtledger.app.data.local.MessageTemplate
import com.debtledger.app.data.local.MessageTemplateDao
import com.debtledger.app.data.local.MonthlyRow
import com.debtledger.app.data.local.Party
import com.debtledger.app.data.local.PartyDao
import com.debtledger.app.data.local.PartyType
import com.debtledger.app.data.local.PartyWithBalance
import com.debtledger.app.data.local.QuickChip
import com.debtledger.app.data.local.QuickChipDao
import com.debtledger.app.data.local.StatsTotals
import com.debtledger.app.data.local.TransactionDao
import com.debtledger.app.data.local.TransactionWithParty
import com.debtledger.app.data.local.TypeCurrencyBalance
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class Totals(val receivable: Double, val payable: Double)

private const val MIN_DATE = "0000-01-01"
private const val MAX_DATE = "9999-12-31"

@Singleton
class PartyRepository @Inject constructor(private val dao: PartyDao) {
    fun observeAll(): Flow<List<PartyWithBalance>> = dao.observeAllWithBalance()
    fun observeOne(id: String): Flow<PartyWithBalance?> = dao.observeOneWithBalance(id)
    suspend fun get(id: String): Party? = dao.get(id)
    suspend fun save(party: Party) = dao.upsert(party)
    suspend fun delete(party: Party) = dao.delete(party)
}

@Singleton
class TransactionRepository @Inject constructor(private val dao: TransactionDao) {
    suspend fun save(tx: LedgerTransaction) = dao.upsert(tx)
    suspend fun delete(id: String) = dao.delete(id)
    suspend fun get(id: String): LedgerTransaction? = dao.get(id)
    suspend fun getAll(): List<LedgerTransaction> = dao.getAll()
    fun observeByParty(partyId: String): Flow<List<LedgerTransaction>> = dao.observeByParty(partyId)

    fun observeRecent(from: LocalDate?, to: LocalDate?, limit: Int): Flow<List<TransactionWithParty>> =
        dao.observeRecent(from?.toString() ?: MIN_DATE, to?.toString() ?: MAX_DATE, limit)

    fun observeSum(direction: com.debtledger.app.data.local.Direction, from: LocalDate?, to: LocalDate?, type: PartyType?): Flow<Double> =
        dao.observeSum(direction.name, from?.toString() ?: MIN_DATE, to?.toString() ?: MAX_DATE, type?.name)

    fun observeTotals(): Flow<Totals> = dao.observeBalancesByType().map { list ->
        Totals(
            receivable = list.firstOrNull { it.partyType == PartyType.CUSTOMER }?.balance ?: 0.0,
            payable = list.firstOrNull { it.partyType == PartyType.SUPPLIER }?.balance ?: 0.0,
        )
    }

    fun observeCurrencyBalances(): Flow<List<TypeCurrencyBalance>> = dao.observeBalancesByTypeAndCurrency()

    fun observeStats(from: LocalDate?, to: LocalDate?, type: PartyType?, partyId: String?, currency: String?): Flow<StatsTotals> =
        dao.observeStats(from?.toString() ?: MIN_DATE, to?.toString() ?: MAX_DATE, type?.name, partyId, currency)

    fun observeMonthly(from: LocalDate?, to: LocalDate?, type: PartyType?, partyId: String?, currency: String?): Flow<List<MonthlyRow>> =
        dao.observeMonthly(from?.toString() ?: MIN_DATE, to?.toString() ?: MAX_DATE, type?.name, partyId, currency)

    fun observeItems(from: LocalDate?, to: LocalDate?, type: PartyType?, partyId: String?, currency: String?): Flow<List<ItemRow>> =
        dao.observeItems(from?.toString() ?: MIN_DATE, to?.toString() ?: MAX_DATE, type?.name, partyId, currency)
}

@Singleton
class SettingsRepository @Inject constructor(
    private val appDao: AppSettingsDao,
    private val backupDao: BackupSettingsDao,
    private val pageDao: CustomPageDao,
    private val partyDao: PartyDao,
    private val chipDao: QuickChipDao,
    private val templateDao: MessageTemplateDao,
    private val currencyDao: CurrencyDao,
    private val rateDao: ExchangeRateDao,
) {
    fun observeSettings(): Flow<AppSettings> = appDao.observe().map { it ?: AppSettings() }
    suspend fun getSettings(): AppSettings = appDao.get() ?: AppSettings()
    suspend fun saveSettings(settings: AppSettings) = appDao.upsert(settings.copy(id = 1))

    fun observeBackup(): Flow<BackupSettings> = backupDao.observe().map { it ?: BackupSettings() }
    suspend fun getBackup(): BackupSettings = backupDao.get() ?: BackupSettings()
    suspend fun saveBackup(settings: BackupSettings) = backupDao.upsert(settings.copy(id = 1))

    fun observePages(): Flow<List<CustomPage>> = pageDao.observeAll()

    suspend fun addPage(title: String) {
        if (title.isBlank()) throw ValidationException(R.string.err_name_empty)
        pageDao.upsert(
            CustomPage(UUID.randomUUID().toString(), title.trim(), pageDao.maxOrder() + 1, false, System.currentTimeMillis())
        )
    }

    suspend fun renamePage(id: String, title: String) {
        if (title.isBlank()) throw ValidationException(R.string.err_name_empty)
        val page = pageDao.get(id) ?: return
        pageDao.upsert(page.copy(title = title.trim()))
    }

    suspend fun deletePage(id: String) {
        val page = pageDao.get(id) ?: return
        if (page.isDefault) throw ValidationException(R.string.err_page_default)
        pageDao.delete(page)
    }

    suspend fun reorderPages(orderedIds: List<String>) {
        val pages = orderedIds.mapIndexedNotNull { index, id -> pageDao.get(id)?.copy(sortOrder = index) }
        if (pages.isNotEmpty()) pageDao.upsertAll(pages)
    }

    suspend fun movePartiesToPage(partyIds: List<String>, pageId: String?) {
        if (partyIds.isNotEmpty()) partyDao.movePartiesToPage(partyIds, pageId)
    }

    fun observeChips(): Flow<List<QuickChip>> = chipDao.observeAll()

    suspend fun addChip(label: String) {
        if (label.isBlank()) throw ValidationException(R.string.err_name_empty)
        chipDao.insert(QuickChip(label = label.trim(), sortOrder = chipDao.maxOrder() + 1))
    }

    suspend fun deleteChip(chip: QuickChip) = chipDao.delete(chip)

    suspend fun reorderChips(chips: List<QuickChip>) =
        chipDao.upsertAll(chips.mapIndexed { index, chip -> chip.copy(sortOrder = index) })

    suspend fun renameChip(chip: QuickChip, label: String) {
        if (label.isBlank()) throw ValidationException(R.string.err_name_empty)
        chipDao.upsertAll(listOf(chip.copy(label = label.trim())))
    }

    suspend fun useChip(label: String) = chipDao.incrementUsage(label)

    fun observeTemplates(): Flow<List<MessageTemplate>> = templateDao.observeAll()
    suspend fun saveTemplate(template: MessageTemplate) {
        if (template.title.isBlank() || template.body.isBlank()) throw ValidationException(R.string.err_name_empty)
        templateDao.upsert(template)
    }
    suspend fun deleteTemplate(template: MessageTemplate) = templateDao.delete(template)

    fun observeCurrencies(): Flow<List<Currency>> = currencyDao.observeAll()
    fun observeRates(): Flow<List<ExchangeRate>> = rateDao.observeLatest()

    suspend fun addCurrency(code: String, name: String, symbol: String) {
        val c = code.trim().uppercase()
        if (c.isBlank() || name.isBlank()) throw ValidationException(R.string.err_code_empty)
        currencyDao.upsert(Currency(c, name.trim(), symbol.trim().ifBlank { c }))
    }

    suspend fun deleteCurrency(code: String) {
        val currency = currencyDao.get(code) ?: return
        if (currency.isBaseCurrency || currencyDao.usageCount(code) > 0) {
            throw ValidationException(R.string.err_currency_in_use)
        }
        currencyDao.delete(currency)
    }

    suspend fun updateRate(code: String, rateToBase: Double) {
        if (rateToBase <= 0.0 || rateToBase.isNaN() || rateToBase.isInfinite()) {
            throw ValidationException(R.string.err_rate_invalid)
        }
        rateDao.insert(ExchangeRate(currencyCode = code, rateToBase = rateToBase, updatedAt = System.currentTimeMillis()))
    }

    suspend fun latestRate(code: String): Double? = rateDao.latestRate(code)
}

@Singleton
class InventoryRepository @Inject constructor(private val dao: InventoryDao) {
    fun observeAll(): Flow<List<InventorySnapshot>> = dao.observeAll()
    suspend fun save(snapshot: InventorySnapshot) = dao.insert(snapshot)
    suspend fun delete(snapshot: InventorySnapshot) = dao.delete(snapshot)
}
