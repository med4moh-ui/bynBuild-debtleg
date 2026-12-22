package com.debtledger.app.data.usecase

import com.debtledger.app.R
import com.debtledger.app.data.local.AppDatabase
import com.debtledger.app.data.local.AppSettings
import com.debtledger.app.data.local.BackupSettings
import com.debtledger.app.data.local.Currency
import com.debtledger.app.data.local.CustomPage
import com.debtledger.app.data.local.Direction
import com.debtledger.app.data.local.ExchangeRate
import com.debtledger.app.data.local.InventorySnapshot
import com.debtledger.app.data.local.LedgerTransaction
import com.debtledger.app.data.local.MessageTemplate
import com.debtledger.app.data.local.Party
import com.debtledger.app.data.local.PartyType
import com.debtledger.app.data.local.PartyWithBalance
import com.debtledger.app.data.local.QuickChip
import com.debtledger.app.data.repository.InventoryRepository
import com.debtledger.app.data.repository.PartyRepository
import com.debtledger.app.data.repository.SettingsRepository
import com.debtledger.app.data.repository.TransactionRepository
import com.debtledger.app.data.repository.ValidationException
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlin.math.round
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

fun roundMoney(value: Double): Double = round(value * 100.0) / 100.0
fun isZeroBalance(value: Double): Boolean = abs(value) < 0.005

data class TransactionInput(
    val id: String? = null,
    val partyId: String,
    val direction: Direction,
    val currency: String,
    val unitAmount: Double,
    val quantity: Int?,
    val rateOverride: Double?,
    val date: LocalDate,
    val description: String,
    val receiptPath: String?,
)

class SaveTransactionUseCase @Inject constructor(
    private val txRepo: TransactionRepository,
    private val partyRepo: PartyRepository,
    private val settingsRepo: SettingsRepository,
) {
    suspend operator fun invoke(input: TransactionInput): LedgerTransaction {
        if (input.partyId.isBlank() || partyRepo.get(input.partyId) == null) throw ValidationException(R.string.err_party_missing)
        if (input.unitAmount.isNaN() || input.unitAmount <= 0.0) throw ValidationException(R.string.err_amount_invalid)
        if (input.quantity != null && input.quantity < 1) throw ValidationException(R.string.err_quantity_invalid)
        val base = settingsRepo.getSettings().baseCurrency
        val rate = input.rateOverride
            ?: if (input.currency == base) 1.0 else settingsRepo.latestRate(input.currency)
            ?: throw ValidationException(R.string.err_rate_missing)
        if (rate <= 0.0 || rate.isNaN()) throw ValidationException(R.string.err_rate_invalid)
        val total = roundMoney(input.unitAmount * (input.quantity ?: 1))
        val existing = input.id?.let { txRepo.get(it) }
        val tx = LedgerTransaction(
            id = existing?.id ?: UUID.randomUUID().toString(),
            partyId = input.partyId,
            direction = input.direction,
            originalCurrency = input.currency,
            originalAmount = input.unitAmount,
            quantity = input.quantity,
            totalAmount = total,
            exchangeRateUsed = rate,
            baseAmount = roundMoney(total * rate),
            txDate = input.date,
            description = input.description.trim(),
            receiptImagePath = input.receiptPath,
            createdAt = existing?.createdAt ?: System.currentTimeMillis(),
        )
        txRepo.save(tx)
        return tx
    }
}

data class PartyInput(
    val id: String? = null,
    val name: String,
    val type: PartyType,
    val phone: String?,
    val note: String?,
    val pageId: String?,
    val creditLimit: Double?,
    val dueDate: LocalDate?,
)

class SavePartyUseCase @Inject constructor(private val partyRepo: PartyRepository) {
    suspend operator fun invoke(input: PartyInput): Party {
        if (input.name.isBlank()) throw ValidationException(R.string.err_name_empty)
        if (input.creditLimit != null && input.creditLimit <= 0.0) throw ValidationException(R.string.err_amount_invalid)
        val existing = input.id?.let { partyRepo.get(it) }
        val party = Party(
            id = existing?.id ?: UUID.randomUUID().toString(),
            name = input.name.trim(),
            type = input.type,
            phone = input.phone?.trim()?.ifBlank { null },
            note = input.note?.trim()?.ifBlank { null },
            pageId = input.pageId,
            creditLimit = input.creditLimit,
            dueDate = input.dueDate,
            createdAt = existing?.createdAt ?: System.currentTimeMillis(),
        )
        partyRepo.save(party)
        return party
    }
}

enum class SortMethod {
    CREATED_ASC, CREATED_DESC, TX_ASC, TX_DESC, BALANCE_ASC, BALANCE_DESC, NAME;

    companion object {
        fun from(value: String): SortMethod = entries.firstOrNull { it.name == value } ?: CREATED_DESC
    }
}

sealed interface AccountsTab {
    data object All : AccountsTab
    data object Customers : AccountsTab
    data object Suppliers : AccountsTab
    data class Page(val id: String) : AccountsTab
}

data class AccountsQuery(
    val search: String = "",
    val tab: AccountsTab = AccountsTab.All,
    val onlyWithBalance: Boolean = false,
)

data class AccountsResult(
    val items: List<PartyWithBalance>,
    val totalDebit: Double,
    val totalCredit: Double,
    val net: Double,
)

class GetAccountsUseCase @Inject constructor(
    private val partyRepo: PartyRepository,
    private val settingsRepo: SettingsRepository,
) {
    operator fun invoke(query: Flow<AccountsQuery>): Flow<AccountsResult> =
        combine(query, partyRepo.observeAll(), settingsRepo.observeSettings()) { q, parties, settings ->
            val filtered = parties.filter { item ->
                val p = item.party
                val tabOk = when (val t = q.tab) {
                    AccountsTab.All -> true
                    AccountsTab.Customers -> p.type == PartyType.CUSTOMER
                    AccountsTab.Suppliers -> p.type == PartyType.SUPPLIER
                    is AccountsTab.Page -> p.pageId == t.id
                }
                val s = q.search.trim()
                val searchOk = s.isEmpty() || p.name.contains(s, true) || (p.phone?.contains(s) == true)
                val balanceOk = !q.onlyWithBalance || !isZeroBalance(item.balance)
                tabOk && searchOk && balanceOk
            }
            val sorted = when (SortMethod.from(settings.accountsSortMethod)) {
                SortMethod.CREATED_ASC -> filtered.sortedBy { it.party.createdAt }
                SortMethod.CREATED_DESC -> filtered.sortedByDescending { it.party.createdAt }
                SortMethod.TX_ASC -> filtered.sortedBy { it.lastTxAt ?: 0L }
                SortMethod.TX_DESC -> filtered.sortedByDescending { it.lastTxAt ?: 0L }
                SortMethod.BALANCE_ASC -> filtered.sortedBy { it.balance }
                SortMethod.BALANCE_DESC -> filtered.sortedByDescending { it.balance }
                SortMethod.NAME -> filtered.sortedBy { it.party.name.lowercase() }
            }
            val debit = sorted.filter { it.balance > 0 }.sumOf { it.balance }
            val credit = sorted.filter { it.balance < 0 }.sumOf { -it.balance }
            AccountsResult(sorted, roundMoney(debit), roundMoney(credit), roundMoney(debit - credit))
        }
}

data class LedgerRow(val tx: LedgerTransaction, val runningBalance: Double)

data class LedgerState(
    val party: PartyWithBalance?,
    val rows: List<LedgerRow>,
    val totalDebit: Double,
    val totalCredit: Double,
    val balance: Double,
)

class GetLedgerUseCase @Inject constructor(
    private val partyRepo: PartyRepository,
    private val txRepo: TransactionRepository,
) {
    operator fun invoke(partyId: String): Flow<LedgerState> =
        combine(partyRepo.observeOne(partyId), txRepo.observeByParty(partyId)) { party, txs ->
            var running = 0.0
            val rows = txs.map { tx ->
                running += if (tx.direction == Direction.DEBIT) tx.baseAmount else -tx.baseAmount
                LedgerRow(tx, roundMoney(running))
            }
            LedgerState(
                party = party,
                rows = rows,
                totalDebit = roundMoney(txs.filter { it.direction == Direction.DEBIT }.sumOf { it.baseAmount }),
                totalCredit = roundMoney(txs.filter { it.direction == Direction.CREDIT }.sumOf { it.baseAmount }),
                balance = roundMoney(running),
            )
        }
}

data class InventoryTotals(val receivables: Double, val payables: Double)

class InventoryUseCase @Inject constructor(
    private val txRepo: TransactionRepository,
    private val inventoryRepo: InventoryRepository,
) {
    fun observeTotals(): Flow<InventoryTotals> =
        txRepo.observeTotals().map { InventoryTotals(it.receivable, it.payable) }

    fun difference(cash: Double, goods: Double, totals: InventoryTotals): Double =
        roundMoney(cash + goods + totals.receivables - totals.payables)

    suspend fun saveSnapshot(cash: Double, goods: Double, totals: InventoryTotals, note: String?) {
        if (cash < 0 || goods < 0) throw ValidationException(R.string.err_amount_invalid)
        inventoryRepo.save(
            InventorySnapshot(
                snapshotDate = LocalDate.now(),
                cashInVault = cash,
                goodsValue = goods,
                totalReceivablesBase = totals.receivables,
                totalPayablesBase = totals.payables,
                difference = difference(cash, goods, totals),
                note = note?.trim()?.ifBlank { null },
            )
        )
    }
}

@Singleton
class SeedDefaultsUseCase @Inject constructor(private val db: AppDatabase) {
    suspend operator fun invoke() {
        db.currencyDao().insertIgnore(Currency("YER", "ريال يمني", "ر.ي", isDefault = true, isBaseCurrency = true))
        if (db.exchangeRateDao().latestRate("YER") == null) {
            db.exchangeRateDao().insert(ExchangeRate(currencyCode = "YER", rateToBase = 1.0, updatedAt = System.currentTimeMillis()))
        }
        val now = System.currentTimeMillis()
        db.customPageDao().insertIgnore(CustomPage("customers", "العملاء", 0, true, now))
        db.customPageDao().insertIgnore(CustomPage("suppliers", "الموردون", 1, true, now))
        db.appSettingsDao().insertIgnore(AppSettings())
        db.backupSettingsDao().insertIgnore(BackupSettings())
        if (db.quickChipDao().count() == 0) {
            listOf("زيت", "دقيق", "سمن", "سكر", "جبن", "دفعة نقدية", "حوّالة").forEachIndexed { i, label ->
                db.quickChipDao().insert(QuickChip(label = label, sortOrder = i))
            }
        }
        if (db.messageTemplateDao().count() == 0) {
            db.messageTemplateDao().upsert(
                MessageTemplate(
                    title = "إشعار حركة",
                    body = "مرحبًا {party}\nمن {shop}\n{details}\nرصيدك الحالي: {balance}",
                )
            )
        }
    }

    suspend fun reset() {
        withContext(Dispatchers.IO) { db.clearAllTables() }
        invoke()
    }
}
