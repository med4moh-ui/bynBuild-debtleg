@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.debtledger.app.ui.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.debtledger.app.R
import com.debtledger.app.data.local.AppSettings
import com.debtledger.app.data.local.Direction
import com.debtledger.app.data.local.PartyType
import com.debtledger.app.data.local.TransactionWithParty
import com.debtledger.app.data.repository.SettingsRepository
import com.debtledger.app.data.repository.Totals
import com.debtledger.app.data.repository.TransactionRepository
import com.debtledger.app.ui.components.AppButton
import com.debtledger.app.ui.components.ButtonKind
import com.debtledger.app.ui.components.KpiCard
import com.debtledger.app.ui.components.PeriodSelector
import com.debtledger.app.ui.forms.FormsViewModel
import com.debtledger.app.ui.forms.PartyDialog
import com.debtledger.app.ui.forms.TransactionDialog
import com.debtledger.app.ui.theme.AppShapes
import com.debtledger.app.ui.theme.AppTheme
import com.debtledger.app.ui.theme.Dimens
import com.debtledger.app.ui.theme.Spacing
import com.debtledger.app.ui.util.Period
import com.debtledger.app.ui.util.PeriodSel
import com.debtledger.app.ui.util.formatAmount
import com.debtledger.app.ui.util.periodSel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val txRepo: TransactionRepository,
    settingsRepo: SettingsRepository,
) : ViewModel() {
    val settings: StateFlow<AppSettings> = settingsRepo.observeSettings()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())
    val totals: StateFlow<Totals> = txRepo.observeTotals()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Totals(0.0, 0.0))

    val debtSel = MutableStateFlow(periodSel(Period.MONTH))
    val paymentSel = MutableStateFlow(periodSel(Period.MONTH))
    val recentSel = MutableStateFlow(periodSel(Period.WEEK))

    val debt: StateFlow<Double> = debtSel
        .flatMapLatest { txRepo.observeSum(Direction.DEBIT, it.from, it.to, PartyType.CUSTOMER) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0.0)
    val payment: StateFlow<Double> = paymentSel
        .flatMapLatest { txRepo.observeSum(Direction.CREDIT, it.from, it.to, PartyType.CUSTOMER) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0.0)
    val recent: StateFlow<List<TransactionWithParty>> = recentSel
        .flatMapLatest { txRepo.observeRecent(it.from, it.to, 10) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

@Composable
private fun StatCard(title: String, value: String, color: Color, sel: PeriodSel, onChange: (PeriodSel) -> Unit) {
    Surface(shape = AppShapes.Card, color = MaterialTheme.colorScheme.surface, shadowElevation = Dimens.elevation) {
        Column(Modifier.fillMaxWidth().padding(Dimens.cardPadding), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(value, style = MaterialTheme.typography.titleLarge, color = color)
            }
            PeriodSelector(sel, onChange)
        }
    }
}

@Composable
private fun RecentRow(item: TransactionWithParty, onClick: () -> Unit) {
    val colors = AppTheme.colors
    val isDebit = item.tx.direction == Direction.DEBIT
    val tone = if (isDebit) colors.debt else colors.credit
    Row(
        Modifier.fillMaxWidth().heightIn(min = Dimens.rowHeight).clickable(onClick = onClick)
            .padding(horizontal = Dimens.cardPadding, vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(item.partyName, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val op = stringResource(if (isDebit) R.string.op_debit else R.string.op_credit)
            val desc = item.tx.description.ifBlank { op }
            Text(
                if (item.tx.description.isBlank()) op else op + " - " + desc,
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Box(Modifier.background(if (isDebit) colors.debtSurface else colors.creditSurface, RoundedCornerShape(8.dp)).padding(horizontal = Spacing.sm, vertical = Spacing.xs)) {
                Text(
                    formatAmount(item.tx.totalAmount) + " " + item.tx.originalCurrency,
                    style = MaterialTheme.typography.labelLarge, color = tone,
                )
            }
            Text(item.tx.txDate.toString(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun DashboardScreen(
    onOpenLedger: (String) -> Unit,
    vm: DashboardViewModel = hiltViewModel(),
    forms: FormsViewModel = hiltViewModel(),
) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val totals by vm.totals.collectAsStateWithLifecycle()
    val debt by vm.debt.collectAsStateWithLifecycle()
    val payment by vm.payment.collectAsStateWithLifecycle()
    val recent by vm.recent.collectAsStateWithLifecycle()
    val debtSel by vm.debtSel.collectAsStateWithLifecycle()
    val paymentSel by vm.paymentSel.collectAsStateWithLifecycle()
    val recentSel by vm.recentSel.collectAsStateWithLifecycle()
    val widgets = remember(settings.dashboardWidgets) { settings.dashboardWidgets.split(",").toSet() }
    val colors = AppTheme.colors
    val cur = settings.baseCurrency
    var showTx by remember { mutableStateOf(false) }
    var showParty by remember { mutableStateOf(false) }

    LazyColumn(
        Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(Dimens.screenMargin),
        verticalArrangement = Arrangement.spacedBy(Dimens.sectionGap),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(
                    settings.shopName.ifBlank { stringResource(R.string.app_name) },
                    style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Box(Modifier.background(colors.infoSurface, RoundedCornerShape(10.dp)).padding(horizontal = Spacing.sm, vertical = Spacing.xs)) {
                    Text("SQLite", style = MaterialTheme.typography.labelSmall, color = colors.info)
                }
            }
        }
        if ("TOTALS" in widgets) item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Dimens.cardGap)) {
                KpiCard(stringResource(R.string.kpi_receivable), formatAmount(totals.receivable) + " " + cur, colors.credit, Icons.Rounded.TrendingUp, Modifier.weight(1f))
                KpiCard(stringResource(R.string.kpi_payable), formatAmount(totals.payable) + " " + cur, colors.debt, Icons.Rounded.TrendingDown, Modifier.weight(1f))
            }
        }
        if ("QUICK_ACTIONS" in widgets) item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Dimens.cardGap)) {
                AppButton(stringResource(R.string.btn_quick_entry), { showTx = true }, Modifier.weight(1f), ButtonKind.Primary, Icons.Rounded.Add)
                AppButton(stringResource(R.string.btn_new_party), { showParty = true }, Modifier.weight(1f), ButtonKind.Outline, Icons.Rounded.Groups)
            }
        }
        if ("DEBT_STAT" in widgets) item {
            StatCard(stringResource(R.string.stat_debt), formatAmount(debt) + " " + cur, colors.debt, debtSel) { vm.debtSel.value = it }
        }
        if ("PAYMENT_STAT" in widgets) item {
            StatCard(stringResource(R.string.stat_payment), formatAmount(payment) + " " + cur, colors.credit, paymentSel) { vm.paymentSel.value = it }
        }
        if ("RECENT" in widgets) item {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.cardGap)) {
                Text(stringResource(R.string.recent_title), style = MaterialTheme.typography.titleLarge)
                PeriodSelector(recentSel) { vm.recentSel.value = it }
                Surface(shape = AppShapes.Card, color = MaterialTheme.colorScheme.surface, shadowElevation = Dimens.elevation) {
                    Column(Modifier.fillMaxWidth()) {
                        if (recent.isEmpty()) {
                            Text(
                                stringResource(R.string.recent_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(Dimens.cardPadding),
                            )
                        }
                        recent.forEachIndexed { i, item ->
                            RecentRow(item) { onOpenLedger(item.tx.partyId) }
                            if (i < recent.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outline, thickness = 0.5.dp)
                        }
                    }
                }
            }
        }
    }

    if (showTx) TransactionDialog(forms, null, Direction.DEBIT, null) { showTx = false }
    if (showParty) PartyDialog(forms, null, PartyType.CUSTOMER, { showParty = false })
}
