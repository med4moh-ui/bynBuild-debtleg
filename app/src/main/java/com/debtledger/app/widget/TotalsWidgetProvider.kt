package com.debtledger.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.debtledger.app.MainActivity
import com.debtledger.app.R
import com.debtledger.app.data.local.AppSettings
import com.debtledger.app.data.local.PartyType
import com.debtledger.app.ui.util.formatAmount
import com.debtledger.app.util.Locales
import com.debtledger.app.work.WorkerEntryPoint
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class TotalsWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                WidgetUpdater.render(context.applicationContext, manager, appWidgetIds)
            } finally {
                pending.finish()
            }
        }
    }
}

object WidgetUpdater {
    suspend fun render(ctx: Context, manager: AppWidgetManager, ids: IntArray) {
        val ep = EntryPointAccessors.fromApplication(ctx, WorkerEntryPoint::class.java)
        val db = ep.db()
        val settings = db.appSettingsDao().get() ?: AppSettings()
        val balances = db.transactionDao().observeBalancesByType().first()
        val recv = balances.firstOrNull { it.partyType == PartyType.CUSTOMER }?.balance ?: 0.0
        val pay = balances.firstOrNull { it.partyType == PartyType.SUPPLIER }?.balance ?: 0.0
        val c = Locales.wrap(ctx, settings.language)
        val open = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        ids.forEach { id ->
            val v = RemoteViews(ctx.packageName, R.layout.widget_totals)
            v.setTextViewText(R.id.w_title, settings.shopName.ifBlank { c.getString(R.string.app_name) })
            v.setTextViewText(R.id.w_recv_label, c.getString(R.string.kpi_receivable))
            v.setTextViewText(R.id.w_recv, formatAmount(recv) + " " + settings.baseCurrency)
            v.setTextViewText(R.id.w_pay_label, c.getString(R.string.kpi_payable))
            v.setTextViewText(R.id.w_pay, formatAmount(pay) + " " + settings.baseCurrency)
            v.setOnClickPendingIntent(R.id.w_root, open)
            manager.updateAppWidget(id, v)
        }
    }

    fun refresh(ctx: Context) {
        val m = AppWidgetManager.getInstance(ctx)
        val ids = m.getAppWidgetIds(ComponentName(ctx, TotalsWidgetProvider::class.java))
        if (ids.isEmpty()) return
        CoroutineScope(Dispatchers.IO).launch { runCatching { render(ctx.applicationContext, m, ids) } }
    }
}
