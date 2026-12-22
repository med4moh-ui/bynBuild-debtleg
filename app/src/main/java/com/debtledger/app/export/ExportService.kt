package com.debtledger.app.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.debtledger.app.R
import com.debtledger.app.data.local.AppDatabase
import com.debtledger.app.data.local.AppSettings
import com.debtledger.app.data.local.Direction
import com.debtledger.app.data.local.PartyType
import com.debtledger.app.data.repository.PartyRepository
import com.debtledger.app.data.repository.TransactionRepository
import com.debtledger.app.data.usecase.AccountsTab
import com.debtledger.app.data.usecase.isZeroBalance
import com.debtledger.app.data.usecase.roundMoney
import com.debtledger.app.ui.util.formatAmount
import com.debtledger.app.util.Locales
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

@Singleton
class ExportService @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val db: AppDatabase,
    private val txRepo: TransactionRepository,
    private val partyRepo: PartyRepository,
) {
    private class Env(val ctx: Context, val settings: AppSettings)

    private val debt = 0xFFDC2626.toInt()
    private val debtBg = 0xFFFEF2F2.toInt()
    private val credit = 0xFF059669.toInt()
    private val creditBg = 0xFFECFDF5.toInt()
    private val gray = 0xFF64748B.toInt()

    private suspend fun env(): Env {
        val s = db.appSettingsDao().get() ?: AppSettings()
        return Env(Locales.wrap(appContext, s.language), s)
    }

    private fun outFile(name: String): File {
        val dir = File(appContext.cacheDir, "exports").apply { mkdirs() }
        return File(dir, name)
    }

    private fun safe(name: String) = name.replace(Regex("[^\\p{L}\\p{N}_-]+"), "_").take(40)

    private fun builder(env: Env, title: String): PdfBuilder {
        val logo = env.settings.shopLogoPath?.let { path ->
            runCatching {
                val bmp = BitmapFactory.decodeFile(path)
                Bitmap.createScaledBitmap(bmp, 72, 72, true)
            }.getOrNull()
        }
        return PdfBuilder(
            appContext, env.settings.shopName.ifBlank { env.ctx.getString(R.string.app_name) },
            logo, title, env.ctx.getString(R.string.pdf_date, LocalDate.now().toString()),
        )
    }

    private fun balanceColor(v: Double) = if (isZeroBalance(v)) gray else if (v > 0) debt else credit

    suspend fun ledgerPdf(partyId: String): File = withContext(Dispatchers.IO) {
        val env = env()
        val c = env.ctx
        val base = env.settings.baseCurrency
        val party = db.partyDao().get(partyId) ?: throw IllegalArgumentException("party")
        val txs = db.transactionDao().observeByParty(partyId).first()
        val b = builder(env, c.getString(R.string.pdf_ledger_title, party.name))
        var running = 0.0
        var debit = 0.0
        var creditSum = 0.0
        val rows = txs.map { tx ->
            val isDebit = tx.direction == Direction.DEBIT
            if (isDebit) { running += tx.baseAmount; debit += tx.baseAmount } else { running -= tx.baseAmount; creditSum += tx.baseAmount }
            val amount = if (tx.originalCurrency == base) formatAmount(tx.totalAmount)
            else formatAmount(tx.totalAmount) + " " + tx.originalCurrency + " = " + formatAmount(tx.baseAmount)
            val r = roundMoney(running)
            listOf(
                PdfCell(tx.txDate.toString(), gray),
                PdfCell(amount, if (isDebit) debt else credit, if (isDebit) debtBg else creditBg),
                PdfCell(tx.description),
                PdfCell(formatAmount(abs(r)), balanceColor(r), if (isZeroBalance(r)) null else if (r > 0) debtBg else creditBg),
            )
        }
        b.table(
            listOf(c.getString(R.string.col_date), c.getString(R.string.col_amount), c.getString(R.string.col_details), c.getString(R.string.col_balance)),
            rows, listOf(1.1f, 1.7f, 1.8f, 1.1f),
        )
        b.heading(c.getString(R.string.pdf_totals))
        b.keyValue(c.getString(R.string.footer_taken), formatAmount(debit) + " " + base, debt)
        b.keyValue(c.getString(R.string.footer_given), formatAmount(creditSum) + " " + base, credit)
        b.keyValue(c.getString(R.string.footer_net), formatAmount(abs(running)) + " " + base, balanceColor(running))
        outFile("ledger_" + safe(party.name) + "_" + LocalDate.now() + ".pdf").also { b.save(it) }
    }

    suspend fun partiesPdf(tab: AccountsTab): File = withContext(Dispatchers.IO) {
        val env = env()
        val c = env.ctx
        val base = env.settings.baseCurrency
        val title = when (tab) {
            AccountsTab.Customers -> c.getString(R.string.pdf_parties_customers)
            AccountsTab.Suppliers -> c.getString(R.string.pdf_parties_suppliers)
            is AccountsTab.Page -> db.customPageDao().get(tab.id)?.title ?: c.getString(R.string.pdf_parties_title)
            AccountsTab.All -> c.getString(R.string.pdf_parties_title)
        }
        val items = partyRepo.observeAll().first().filter { item ->
            when (tab) {
                AccountsTab.All -> true
                AccountsTab.Customers -> item.party.type == PartyType.CUSTOMER
                AccountsTab.Suppliers -> item.party.type == PartyType.SUPPLIER
                is AccountsTab.Page -> item.party.pageId == tab.id
            }
        }.sortedBy { it.party.name.lowercase() }
        val b = builder(env, title)
        val rows = items.mapIndexed { i, item ->
            val bal = item.balance
            listOf(
                PdfCell((i + 1).toString(), gray),
                PdfCell(item.party.name),
                PdfCell(item.party.phone.orEmpty(), gray),
                PdfCell(c.getString(if (item.party.type == PartyType.CUSTOMER) R.string.type_customer else R.string.type_supplier), gray),
                PdfCell(formatAmount(abs(bal)) + " " + base, balanceColor(bal), if (isZeroBalance(bal)) null else if (bal > 0) debtBg else creditBg),
            )
        }
        b.table(
            listOf(c.getString(R.string.col_no), c.getString(R.string.col_name), c.getString(R.string.col_phone), c.getString(R.string.col_type), c.getString(R.string.col_balance)),
            rows, listOf(0.5f, 2f, 1.4f, 1f, 1.6f),
        )
        b.heading(c.getString(R.string.pdf_totals))
        b.keyValue(c.getString(R.string.footer_taken), formatAmount(items.filter { it.balance > 0 }.sumOf { it.balance }) + " " + base, debt)
        b.keyValue(c.getString(R.string.footer_given), formatAmount(items.filter { it.balance < 0 }.sumOf { -it.balance }) + " " + base, credit)
        outFile("accounts_" + safe(title) + "_" + LocalDate.now() + ".pdf").also { b.save(it) }
    }

    suspend fun dashboardPdf(): File = withContext(Dispatchers.IO) {
        val env = env()
        val c = env.ctx
        val base = env.settings.baseCurrency
        val totals = txRepo.observeTotals().first()
        val recent = txRepo.observeRecent(null, null, 10).first()
        val b = builder(env, c.getString(R.string.pdf_dashboard_title))
        b.heading(c.getString(R.string.pdf_totals))
        b.keyValue(c.getString(R.string.kpi_receivable), formatAmount(totals.receivable) + " " + base, credit)
        b.keyValue(c.getString(R.string.kpi_payable), formatAmount(totals.payable) + " " + base, debt)
        b.heading(c.getString(R.string.recent_title))
        b.table(
            listOf(c.getString(R.string.col_date), c.getString(R.string.col_party), c.getString(R.string.col_op), c.getString(R.string.col_amount)),
            recent.map { r ->
                val d = r.tx.direction == Direction.DEBIT
                listOf(
                    PdfCell(r.tx.txDate.toString(), gray), PdfCell(r.partyName),
                    PdfCell(c.getString(if (d) R.string.op_debit else R.string.op_credit), if (d) debt else credit),
                    PdfCell(formatAmount(r.tx.totalAmount) + " " + r.tx.originalCurrency, if (d) debt else credit, if (d) debtBg else creditBg),
                )
            },
            listOf(1.2f, 2f, 1f, 1.8f),
        )
        outFile("dashboard_" + LocalDate.now() + ".pdf").also { b.save(it) }
    }

    suspend fun statsPdf(from: LocalDate, to: LocalDate): File = withContext(Dispatchers.IO) {
        val env = env()
        val c = env.ctx
        val base = env.settings.baseCurrency
        val totals = txRepo.observeStats(from, to, null, null, null).first()
        val monthly = txRepo.observeMonthly(from, to, null, null, null).first()
        val items = txRepo.observeItems(from, to, null, null, null).first()
        val txs = txRepo.observeRecent(from, to, 1000).first()
        val b = builder(env, c.getString(R.string.pdf_stats_title, from.toString(), to.toString()))
        b.heading(c.getString(R.string.pdf_totals))
        b.keyValue(c.getString(R.string.stats_debts), formatAmount(totals.debit) + " " + base, debt)
        b.keyValue(c.getString(R.string.stats_payments), formatAmount(totals.credit) + " " + base, credit)
        b.keyValue(c.getString(R.string.stats_net), formatAmount(totals.debit - totals.credit) + " " + base)
        b.keyValue(c.getString(R.string.stats_count), totals.count.toString())
        if (items.isNotEmpty()) {
            b.heading(c.getString(R.string.pdf_items))
            val sum = items.sumOf { it.total }
            b.table(
                listOf(c.getString(R.string.col_item), c.getString(R.string.col_amount), "%"),
                items.map { PdfCell(it.item).let { n -> listOf(n, PdfCell(formatAmount(it.total), debt), PdfCell(formatAmount(if (sum > 0) it.total / sum * 100 else 0.0) + "%", gray)) } },
                listOf(2.5f, 1.5f, 1f),
            )
        }
        if (monthly.isNotEmpty()) {
            b.heading(c.getString(R.string.stats_monthly))
            b.table(
                listOf(c.getString(R.string.col_month), c.getString(R.string.col_debts), c.getString(R.string.col_payments), c.getString(R.string.col_net)),
                monthly.map { m ->
                    val net = m.debit - m.credit
                    listOf(PdfCell(m.month), PdfCell(formatAmount(m.debit), debt), PdfCell(formatAmount(m.credit), credit), PdfCell(formatAmount(abs(net)), balanceColor(net)))
                },
                listOf(1.2f, 1.4f, 1.4f, 1.4f),
            )
        }
        if (txs.isNotEmpty()) {
            b.heading(c.getString(R.string.pdf_transactions))
            b.table(
                listOf(c.getString(R.string.col_date), c.getString(R.string.col_party), c.getString(R.string.col_op), c.getString(R.string.col_amount), c.getString(R.string.col_details)),
                txs.map { r ->
                    val d = r.tx.direction == Direction.DEBIT
                    listOf(
                        PdfCell(r.tx.txDate.toString(), gray), PdfCell(r.partyName),
                        PdfCell(c.getString(if (d) R.string.op_debit else R.string.op_credit), if (d) debt else credit),
                        PdfCell(formatAmount(r.tx.totalAmount) + " " + r.tx.originalCurrency, if (d) debt else credit, if (d) debtBg else creditBg),
                        PdfCell(r.tx.description),
                    )
                },
                listOf(1.1f, 1.5f, 0.8f, 1.6f, 1.6f),
            )
        }
        outFile("stats_" + from + "_" + to + ".pdf").also { b.save(it) }
    }

    private fun csv(values: List<String>) = values.joinToString(",") { "\"" + it.replace("\"", "\"\"") + "\"" }

    suspend fun transactionsCsv(): File = withContext(Dispatchers.IO) {
        val names = partyRepo.observeAll().first().associate { it.party.id to it.party }
        val out = outFile("transactions_" + LocalDate.now() + ".csv")
        out.bufferedWriter(Charsets.UTF_8).use { w ->
            w.write("\uFEFF")
            w.write(csv(listOf("date", "account", "account_type", "direction", "currency", "unit_amount", "quantity", "total", "rate", "base_amount", "description")) + "\n")
            db.transactionDao().getAll().forEach { t ->
                val p = names[t.partyId]
                w.write(
                    csv(
                        listOf(
                            t.txDate.toString(), p?.name.orEmpty(), p?.type?.name.orEmpty(), t.direction.name, t.originalCurrency,
                            t.originalAmount.toString(), t.quantity?.toString().orEmpty(), t.totalAmount.toString(),
                            t.exchangeRateUsed.toString(), t.baseAmount.toString(), t.description,
                        )
                    ) + "\n"
                )
            }
        }
        out
    }

    suspend fun partiesCsv(): File = withContext(Dispatchers.IO) {
        val out = outFile("accounts_" + LocalDate.now() + ".csv")
        out.bufferedWriter(Charsets.UTF_8).use { w ->
            w.write("\uFEFF")
            w.write(csv(listOf("name", "type", "phone", "note", "balance_base", "credit_limit", "due_date")) + "\n")
            partyRepo.observeAll().first().sortedBy { it.party.name.lowercase() }.forEach { i ->
                val p = i.party
                w.write(csv(listOf(p.name, p.type.name, p.phone.orEmpty(), p.note.orEmpty(), i.balance.toString(), p.creditLimit?.toString().orEmpty(), p.dueDate?.toString().orEmpty())) + "\n")
            }
        }
        out
    }

    suspend fun pdfToPng(pdf: File): File = withContext(Dispatchers.IO) {
        ParcelFileDescriptor.open(pdf, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
            PdfRenderer(fd).use { renderer ->
                val count = minOf(renderer.pageCount, 6)
                val pages = (0 until count).map { i ->
                    renderer.openPage(i).use { p ->
                        val bmp = Bitmap.createBitmap(p.width * 2, p.height * 2, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        p.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bmp
                    }
                }
                val total = Bitmap.createBitmap(pages[0].width, pages.sumOf { it.height }, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(total)
                var top = 0f
                pages.forEach { canvas.drawBitmap(it, 0f, top, null); top += it.height; it.recycle() }
                val out = File(pdf.parentFile, pdf.nameWithoutExtension + ".png")
                out.outputStream().use { total.compress(Bitmap.CompressFormat.PNG, 100, it) }
                total.recycle()
                out
            }
        }
    }
}
