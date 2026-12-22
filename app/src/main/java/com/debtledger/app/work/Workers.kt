package com.debtledger.app.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.debtledger.app.R
import com.debtledger.app.data.backup.BackupService
import com.debtledger.app.data.local.AppDatabase
import com.debtledger.app.data.local.Language
import com.debtledger.app.data.local.PartyType
import com.debtledger.app.data.prefs.PrefsStore
import com.debtledger.app.data.prefs.SummaryMode
import com.debtledger.app.data.usecase.isZeroBalance
import com.debtledger.app.ui.util.formatAmount
import com.debtledger.app.util.Locales
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.time.LocalDate
import kotlinx.coroutines.flow.first

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WorkerEntryPoint {
    fun db(): AppDatabase
    fun prefs(): PrefsStore
    fun backup(): BackupService
}

class NotificationWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val ep = EntryPointAccessors.fromApplication(applicationContext, WorkerEntryPoint::class.java)
        val prefs = ep.prefs()
        val s = prefs.notif.first()
        if (!s.anyEnabled || !Notifier.canNotify(applicationContext)) return Result.success()
        val db = ep.db()
        val settings = db.appSettingsDao().get()
        val ctx = Locales.wrap(applicationContext, settings?.language ?: Language.AR)
        val base = settings?.baseCurrency ?: "YER"
        val today = LocalDate.now()

        db.partyDao().observeAllWithBalance().first().forEach { item ->
            val p = item.party
            val bal = item.balance
            val due = p.dueDate
            if (due != null && !due.isAfter(today) && bal > 0 && !isZeroBalance(bal)) {
                if (p.type == PartyType.CUSTOMER && s.dueReminder) {
                    Notifier.notify(
                        ctx, Notifier.CH_REMINDERS, p.id.hashCode(), ctx.getString(R.string.n_due_title),
                        ctx.getString(R.string.n_due_text, p.name, formatAmount(bal), base),
                    )
                }
                if (p.type == PartyType.SUPPLIER && s.supplierDue) {
                    Notifier.notify(
                        ctx, Notifier.CH_REMINDERS, p.id.hashCode(), ctx.getString(R.string.n_sup_title),
                        ctx.getString(R.string.n_due_text, p.name, formatAmount(bal), base),
                    )
                }
            }
            val limit = p.creditLimit
            if (s.limitAlert && p.type == PartyType.CUSTOMER && limit != null && bal > limit) {
                Notifier.notify(
                    ctx, Notifier.CH_REMINDERS, p.id.hashCode() + 1, ctx.getString(R.string.n_limit_title),
                    ctx.getString(R.string.n_limit_text, p.name, formatAmount(bal), formatAmount(limit), base),
                )
            }
        }

        val epochDay = today.toEpochDay()
        val summaryDue = when (s.summary) {
            SummaryMode.OFF -> false
            SummaryMode.DAILY -> s.lastSummaryDay != epochDay
            SummaryMode.WEEKLY -> epochDay - s.lastSummaryDay >= 7
        }
        if (summaryDue) {
            val from = if (s.summary == SummaryMode.DAILY) today else today.minusDays(6)
            val tx = db.transactionDao()
            val debit = tx.observeSum("DEBIT", from.toString(), today.toString(), null).first()
            val credit = tx.observeSum("CREDIT", from.toString(), today.toString(), null).first()
            val balances = tx.observeBalancesByType().first()
            val recv = balances.firstOrNull { it.partyType == PartyType.CUSTOMER }?.balance ?: 0.0
            val pay = balances.firstOrNull { it.partyType == PartyType.SUPPLIER }?.balance ?: 0.0
            Notifier.notify(
                ctx, Notifier.CH_SUMMARY, 7001, ctx.getString(R.string.n_sum_title),
                ctx.getString(R.string.n_sum_text, formatAmount(debit), formatAmount(credit), formatAmount(recv), formatAmount(pay), base),
            )
            prefs.updateNotif { it.copy(lastSummaryDay = epochDay) }
        }
        return Result.success()
    }
}

class BackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val ep = EntryPointAccessors.fromApplication(applicationContext, WorkerEntryPoint::class.java)
        runCatching { ep.backup().runScheduled() }
        return Result.success()
    }
}
