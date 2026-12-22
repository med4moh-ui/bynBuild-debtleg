@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.debtledger.app.ui.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.debtledger.app.R
import com.debtledger.app.data.local.ItemRow
import com.debtledger.app.data.local.MonthlyRow
import com.debtledger.app.data.local.Party
import com.debtledger.app.data.local.PartyType
import com.debtledger.app.data.local.StatsTotals
import com.debtledger.app.data.repository.PartyRepository
import com.debtledger.app.data.repository.SettingsRepository
import com.debtledger.app.data.repository.TransactionRepository
import com.debtledger.app.ui.components.EmptyState
import com.debtledger.app.ui.components.KpiCard
import com.debtledger.app.ui.components.balanceColor
import com.debtledger.app.ui.forms.DropdownField
import com.debtledger.app.ui.theme.AppShapes
import com.debtledger.app.ui.theme.AppTheme
import com.debtledger.app.ui.theme.Dimens
import com.debtledger.app.ui.theme.Palette
import com.debtledger.app.ui.theme.Spacing
import com.debtledger.app.ui.util.formatAmount
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlin.math.abs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

enum class StatsScope { ALL, CUSTOMERS, SUPPLIERS, PARTY }

data class StatsFilter(
    val scope: StatsScope = StatsScope.ALL,
    val partyId: String? = null,
    val months: Int = 1,
    val currency: String? = null,
) {
    val from: LocalDate? get() = if (months == 0) null else LocalDate.now().minusMonths(months.toLong())
    val to: LocalDate? get() = if (months == 0) null else LocalDate.now()
    val type: PartyType? get() = when (scope) {
        StatsScope.CUSTOMERS -> PartyType.CUSTOMER
        StatsScope.SUPPLIERS -> PartyType.SUPPLIER
        else -> null
    }
    val party: String? get() = if (scope == StatsScope.PARTY) partyId else null
}

@HiltViewModel
class StatsViewModel @Inject constructor(
    private val txRepo: TransactionRepository,
    partyRepo: PartyRepository,
    settingsRepo: SettingsRepository,
) : ViewModel() {
    val filter = MutableStateFlow(StatsFilter())

    val parties: StateFlow<List<Party>> = partyRepo.observeAll()
        .map { l -> l.map { it.party }.sortedBy { it.name.lowercase() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val currencies = settingsRepo.observeCurrencies()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val baseCurrency: StateFlow<String> = settingsRepo.observeSettings().map { it.baseCurrency }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "YER")

    val totals: StateFlow<StatsTotals> = filter
        .flatMapLatest { txRepo.observeStats(it.from, it.to, it.type, it.party, it.currency) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatsTotals(0.0, 0.0, 0))
    val monthly: StateFlow<List<MonthlyRow>> = filter
        .flatMapLatest { txRepo.observeMonthly(it.from, it.to, it.type, it.party, it.currency) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val items: StateFlow<List<ItemRow>> = filter
        .flatMapLatest { txRepo.observeItems(it.from, it.to, it.type, it.party, it.currency) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

@Composable
private fun DarkKpi(title: String, value: String, modifier: Modifier) {
    Surface(modifier, shape = AppShapes.Card, color = Palette.LOnSurface, shadowElevation = Dimens.elevation) {
        Column(Modifier.padding(Dimens.cardPadding), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.75f))
            Text(value, style = MaterialTheme.typography.titleLarge, color = Color.White, maxLines = 1)
        }
    }
}

@Composable
private fun TableCell(text: String, modifier: Modifier, color: Color = MaterialTheme.colorScheme.onSurface, header: Boolean = false) {
    Text(
        text, modifier,
        style = if (header) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodyMedium,
        color = color, textAlign = TextAlign.Center, maxLines = 1,
    )
}

@Composable
fun StatsScreen(vm: StatsViewModel = hiltViewModel()) {
    val filter by vm.filter.collectAsStateWithLifecycle()
    val totals by vm.totals.collectAsStateWithLifecycle()
    val monthly by vm.monthly.collectAsStateWithLifecycle()
    val items by vm.items.collectAsStateWithLifecycle()
    val parties by vm.parties.collectAsStateWithLifecycle()
    val currencies by vm.currencies.collectAsStateWithLifecycle()
    val base by vm.baseCurrency.collectAsStateWithLifecycle()
    val colors = AppTheme.colors
    val cur = filter.currency ?: base

    val scopeOptions = listOf(
        StatsScope.ALL.name to stringResource(R.string.scope_all),
        StatsScope.CUSTOMERS.name to stringResource(R.string.scope_customers),
        StatsScope.SUPPLIERS.name to stringResource(R.string.scope_suppliers),
        StatsScope.PARTY.name to stringResource(R.string.scope_party),
    )
    val periodOptions = listOf(
        "1" to stringResource(R.string.p_1m), "3" to stringResource(R.string.p_3m),
        "6" to stringResource(R.string.p_6m), "12" to stringResource(R.string.p_1y),
        "0" to stringResource(R.string.p_all),
    )
    val currencyAll = stringResource(R.string.currency_all)
    val currencyOptions = listOf("" to currencyAll) + currencies.map { it.code to (it.name + " (" + it.code + ")") }
    val itemsSum = items.sumOf { it.total }
    val maxItem = items.maxOfOrNull { it.total } ?: 0.0

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(Dimens.screenMargin),
        verticalArrangement = Arrangement.spacedBy(Dimens.sectionGap),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.cardGap)) {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    DropdownField(
                        stringResource(R.string.field_scope), scopeOptions.first { it.first == filter.scope.name }.second,
                        scopeOptions, { vm.filter.value = filter.copy(scope = StatsScope.valueOf(it)) }, Modifier.weight(1f),
                    )
                    DropdownField(
                        stringResource(R.string.field_period), periodOptions.firstOrNull { it.first == filter.months.toString() }?.second ?: "",
                        periodOptions, { vm.filter.value = filter.copy(months = it.toInt()) }, Modifier.weight(1f),
                    )
                }
                if (filter.scope == StatsScope.PARTY) {
                    DropdownField(
                        stringResource(R.string.field_account), parties.firstOrNull { it.id == filter.partyId }?.name ?: "",
                        parties.map { it.id to it.name }, { vm.filter.value = filter.copy(partyId = it) }, Modifier.fillMaxWidth(),
                    )
                }
                DropdownField(
                    stringResource(R.string.field_currency), if (filter.currency == null) currencyAll else cur,
                    currencyOptions, { vm.filter.value = filter.copy(currency = it.ifEmpty { null }) }, Modifier.fillMaxWidth(),
                )
            }
        }
        item {
            val net = totals.debit - totals.credit
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.cardGap)) {
                Row(horizontalArrangement = Arrangement.spacedBy(Dimens.cardGap)) {
                    KpiCard(stringResource(R.string.stats_debts), formatAmount(totals.debit) + " " + cur, colors.debt, Icons.Rounded.TrendingDown, Modifier.weight(1f))
                    KpiCard(stringResource(R.string.stats_payments), formatAmount(totals.credit) + " " + cur, colors.credit, Icons.Rounded.TrendingUp, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(Dimens.cardGap)) {
                    DarkKpi(stringResource(R.string.stats_net), formatAmount(net) + " " + cur, Modifier.weight(1f))
                    KpiCard(stringResource(R.string.stats_count), totals.count.toString(), MaterialTheme.colorScheme.onSurface, Icons.Rounded.Receipt, Modifier.weight(1f))
                }
            }
        }
        if (totals.count == 0) {
            item { EmptyState(Icons.Rounded.Receipt, stringResource(R.string.stats_empty)) }
        } else {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.cardGap)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(stringResource(R.string.stats_items), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        Text(stringResource(R.string.stats_items_count, items.size), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Surface(shape = AppShapes.Card, color = MaterialTheme.colorScheme.surface, shadowElevation = Dimens.elevation) {
                        Column(Modifier.fillMaxWidth().padding(Dimens.cardPadding), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                            items.forEach { row ->
                                Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Text(row.item, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f), maxLines = 1)
                                        Text(formatAmount(row.total), style = MaterialTheme.typography.labelLarge, color = colors.debt)
                                        val pct = if (itemsSum > 0) row.total / itemsSum * 100 else 0.0
                                        Text("  " + formatAmount(pct) + "%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    LinearProgressIndicator(
                                        progress = { if (maxItem > 0) (row.total / maxItem).toFloat() else 0f },
                                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                                        color = MaterialTheme.colorScheme.primary,
                                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                    )
                                }
                            }
                            if (items.isEmpty()) {
                                Text(stringResource(R.string.stats_empty), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.cardGap)) {
                    Text(stringResource(R.string.stats_monthly), style = MaterialTheme.typography.titleMedium)
                    Surface(shape = AppShapes.Card, color = MaterialTheme.colorScheme.surface, shadowElevation = Dimens.elevation) {
                        Column(Modifier.fillMaxWidth()) {
                            Row(
                                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant).padding(Spacing.md),
                            ) {
                                val c = MaterialTheme.colorScheme.onSurfaceVariant
                                TableCell(stringResource(R.string.col_month), Modifier.weight(1.2f), c, true)
                                TableCell(stringResource(R.string.col_debts), Modifier.weight(1f), c, true)
                                TableCell(stringResource(R.string.col_payments), Modifier.weight(1f), c, true)
                                TableCell(stringResource(R.string.col_net), Modifier.weight(1f), c, true)
                            }
                            monthly.forEachIndexed { i, m ->
                                Row(Modifier.fillMaxWidth().padding(Spacing.md)) {
                                    val net = m.debit - m.credit
                                    TableCell(m.month, Modifier.weight(1.2f))
                                    TableCell(formatAmount(m.debit), Modifier.weight(1f), colors.debt)
                                    TableCell(formatAmount(m.credit), Modifier.weight(1f), colors.credit)
                                    TableCell(formatAmount(abs(net)), Modifier.weight(1f), balanceColor(net))
                                }
                                if (i < monthly.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outline, thickness = 0.5.dp)
                            }
                        }
                    }
                }
            }
        }
    }
}
