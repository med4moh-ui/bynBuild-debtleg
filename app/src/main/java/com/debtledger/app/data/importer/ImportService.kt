package com.debtledger.app.data.importer

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.debtledger.app.data.local.AppDatabase
import com.debtledger.app.data.local.AppSettings
import com.debtledger.app.data.local.Currency
import com.debtledger.app.data.local.Direction
import com.debtledger.app.data.local.ExchangeRate
import com.debtledger.app.data.local.LedgerTransaction
import com.debtledger.app.data.local.Party
import com.debtledger.app.data.local.PartyType
import com.debtledger.app.data.usecase.roundMoney
import com.debtledger.app.ui.util.parseNumber
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ImportResult(val imported: Int, val skipped: Int)

@Singleton
class ImportService @Inject constructor(
    @ApplicationContext private val ctx: Context,
    private val db: AppDatabase,
) {
    private fun norm(s: String) = s.trim().lowercase().replace(Regex("[\\s_()]+"), "")

    private val debitWords = setOf("DEBIT", "دين", "عليه", "علينا", "فاتورة", "+")
    private val creditWords = setOf("CREDIT", "سداد", "له", "لنا", "دفعة", "قبض", "-")

    private fun parseDate(raw: String): LocalDate? {
        val t = raw.trim()
        if (t.isEmpty()) return null
        runCatching { return LocalDate.parse(t.take(10)) }
        for (f in listOf("dd/MM/yyyy", "d/M/yyyy", "dd-MM-yyyy", "yyyy/MM/dd", "MM/dd/yyyy")) {
            runCatching { return LocalDate.parse(t.take(10), DateTimeFormatter.ofPattern(f, Locale.US)) }
        }
        t.toDoubleOrNull()?.let { if (it in 20000.0..80000.0) return LocalDate.of(1899, 12, 30).plusDays(it.toLong()) }
        return null
    }

    private fun parseType(raw: String): PartyType? {
        val s = raw.trim().uppercase()
        return when {
            s.isEmpty() -> null
            s.contains("SUPPLIER") || s.contains("مورد") -> PartyType.SUPPLIER
            else -> PartyType.CUSTOMER
        }
    }

    suspend fun import(uri: Uri): ImportResult = withContext(Dispatchers.IO) {
        val rows = TableReader.read(ctx, uri)
        if (rows.size < 2) return@withContext ImportResult(0, 0)
        val header = rows[0].map { norm(it) }
        fun idx(vararg names: String): Int {
            val set = names.map { norm(it) }
            return header.indexOfFirst { it in set }
        }
        val iDate = idx("date", "التاريخ")
        val iAccount = idx("account", "accountname", "name", "party", "الحساب", "الاسم", "اسم الحساب", "اسم العميل")
        val iType = idx("accounttype", "account_type", "type", "النوع", "نوع الحساب")
        val iDir = idx("direction", "الاتجاه", "نوع الحركة", "العملية")
        val iCur = idx("currency", "العملة")
        val iUnit = idx("unit_amount", "unitamount", "amount", "المبلغ", "السعر")
        val iQty = idx("quantity", "qty", "العدد", "الكمية")
        val iRate = idx("rate", "exchange_rate", "سعر الصرف")
        val iDesc = idx("description", "details", "التفاصيل", "الوصف", "البيان")
        val iPhone = idx("phone", "الهاتف", "رقم الهاتف")
        val iNote = idx("note", "ملاحظة")
        val iLimit = idx("credit_limit", "creditlimit", "سقف الدين")
        val iDue = idx("due_date", "duedate", "موعد السداد")
        if (iAccount < 0) return@withContext ImportResult(0, rows.size - 1)
        val isTx = iDate >= 0 && iUnit >= 0 && iDir >= 0

        fun cell(r: List<String>, i: Int) = if (i >= 0) r.getOrNull(i).orEmpty().trim() else ""

        var imported = 0
        var skipped = 0
        db.withTransaction {
            val base = (db.appSettingsDao().get() ?: AppSettings()).baseCurrency
            val parties = db.partyDao().observeAllWithBalanceOnce().toMutableList()
            fun findParty(name: String, type: PartyType?): Party? =
                parties.firstOrNull { it.name.equals(name, true) && (type == null || it.type == type) }
                    ?: parties.firstOrNull { it.name.equals(name, true) }
            suspend fun ensureParty(name: String, type: PartyType?, r: List<String>): Party {
                findParty(name, type)?.let { return it }
                val p = Party(
                    id = UUID.randomUUID().toString(), name = name, type = type ?: PartyType.CUSTOMER,
                    phone = cell(r, iPhone).ifBlank { null }, note = cell(r, iNote).ifBlank { null },
                    creditLimit = parseNumber(cell(r, iLimit))?.takeIf { it > 0 },
                    dueDate = parseDate(cell(r, iDue)),
                    createdAt = System.currentTimeMillis() + imported + skipped,
                )
                db.partyDao().upsert(p)
                parties.add(p)
                return p
            }

            rows.drop(1).forEachIndexed { n, r ->
                val name = cell(r, iAccount)
                if (name.isEmpty()) { skipped++; return@forEachIndexed }
                if (!isTx) {
                    val before = parties.size
                    ensureParty(name, parseType(cell(r, iType)), r)
                    if (parties.size > before) imported++ else skipped++
                    return@forEachIndexed
                }
                val date = parseDate(cell(r, iDate))
                val unit = parseNumber(cell(r, iUnit))
                val dirWord = cell(r, iDir).uppercase()
                val direction = when (dirWord) {
                    in debitWords -> Direction.DEBIT
                    in creditWords -> Direction.CREDIT
                    else -> null
                }
                if (date == null || unit == null || unit <= 0.0 || direction == null) { skipped++; return@forEachIndexed }
                val currency = cell(r, iCur).uppercase().ifBlank { base }
                val rowRate = parseNumber(cell(r, iRate))?.takeIf { it > 0 }
                if (db.currencyDao().get(currency) == null) {
                    db.currencyDao().upsert(Currency(currency, currency, currency))
                }
                val rate = if (currency == base) 1.0 else rowRate ?: db.exchangeRateDao().latestRate(currency)
                if (rate == null) { skipped++; return@forEachIndexed }
                if (currency != base && db.exchangeRateDao().latestRate(currency) == null) {
                    db.exchangeRateDao().insert(ExchangeRate(currencyCode = currency, rateToBase = rate, updatedAt = System.currentTimeMillis()))
                }
                val party = ensureParty(name, parseType(cell(r, iType)), r)
                val qty = parseNumber(cell(r, iQty))?.toInt()?.takeIf { it >= 1 }
                val total = roundMoney(unit * (qty ?: 1))
                db.transactionDao().upsert(
                    LedgerTransaction(
                        id = UUID.randomUUID().toString(), partyId = party.id, direction = direction,
                        originalCurrency = currency, originalAmount = unit, quantity = qty, totalAmount = total,
                        exchangeRateUsed = rate, baseAmount = roundMoney(total * rate), txDate = date,
                        description = cell(r, iDesc), receiptImagePath = null,
                        createdAt = System.currentTimeMillis() + n,
                    )
                )
                imported++
            }
        }
        ImportResult(imported, skipped)
    }
}
