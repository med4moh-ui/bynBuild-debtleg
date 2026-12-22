@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.debtledger.app.ui.parties

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.debtledger.app.R
import com.debtledger.app.data.local.AppSettings
import com.debtledger.app.data.local.Currency
import com.debtledger.app.data.local.CustomPage
import com.debtledger.app.data.local.PartyType
import com.debtledger.app.data.repository.SettingsRepository
import com.debtledger.app.data.usecase.AccountsQuery
import com.debtledger.app.data.usecase.AccountsResult
import com.debtledger.app.data.usecase.AccountsTab
import com.debtledger.app.data.usecase.GetAccountsUseCase
import com.debtledger.app.data.usecase.SortMethod
import com.debtledger.app.ui.components.AppButton
import com.debtledger.app.ui.components.AppChip
import com.debtledger.app.ui.components.CenterDialog
import com.debtledger.app.ui.components.EmptyState
import com.debtledger.app.ui.components.PartyRow
import com.debtledger.app.ui.components.balanceColor
import com.debtledger.app.ui.forms.FormsViewModel
import com.debtledger.app.ui.forms.PartyDialog
import com.debtledger.app.ui.theme.AppShapes
import com.debtledger.app.ui.theme.AppTheme
import com.debtledger.app.ui.theme.Dimens
import com.debtledger.app.ui.theme.Palette
import com.debtledger.app.ui.theme.Spacing
import com.debtledger.app.ui.util.formatAmount
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.math.abs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class PartiesViewModel @Inject constructor(
    getAccounts: GetAccountsUseCase,
    private val settingsRepo: SettingsRepository,
) : ViewModel() {
    val search = MutableStateFlow("")
    val tab = MutableStateFlow<AccountsTab>(AccountsTab.All)
    val onlyBalance = MutableStateFlow(false)

    val result: StateFlow<AccountsResult> =
        getAccounts(combine(search, tab, onlyBalance) { s, t, o -> AccountsQuery(s, t, o) })
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AccountsResult(emptyList(), 0.0, 0.0, 0.0))
    val pages: StateFlow<List<CustomPage>> = settingsRepo.observePages()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val currencies: StateFlow<List<Currency>> = settingsRepo.observeCurrencies()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val settings: StateFlow<AppSettings> = settingsRepo.observeSettings()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    fun saveSort(method: SortMethod) {
        viewModelScope.launch { settingsRepo.saveSettings(settingsRepo.getSettings().copy(accountsSortMethod = method.name)) }
    }
}

private fun SortMethod.labelRes(): Int = when (this) {
    SortMethod.CREATED_ASC -> R.string.sort_created_asc
    SortMethod.CREATED_DESC -> R.string.sort_created_desc
    SortMethod.TX_ASC -> R.string.sort_tx_asc
    SortMethod.TX_DESC -> R.string.sort_tx_desc
    SortMethod.BALANCE_ASC -> R.string.sort_balance_asc
    SortMethod.BALANCE_DESC -> R.string.sort_balance_desc
    SortMethod.NAME -> R.string.sort_name
}

@Composable
private fun SortDialog(current: SortMethod, onSave: (SortMethod) -> Unit, onDismiss: () -> Unit) {
    var selected by remember { mutableStateOf(current) }
    CenterDialog(title = stringResource(R.string.sort_button), onDismiss = onDismiss) {
        SortMethod.entries.forEach { m ->
            Row(
                Modifier.fillMaxWidth().clickable { selected = m },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = selected == m, onClick = { selected = m })
                Text(stringResource(m.labelRes()), style = MaterialTheme.typography.bodyLarge)
            }
        }
        AppButton(stringResource(R.string.save), { onSave(selected) }, Modifier.fillMaxWidth())
    }
}

@Composable
fun PartiesScreen(
    onOpenLedger: (String) -> Unit,
    vm: PartiesViewModel = hiltViewModel(),
    forms: FormsViewModel = hiltViewModel(),
) {
    val result by vm.result.collectAsStateWithLifecycle()
    val pages by vm.pages.collectAsStateWithLifecycle()
    val currencies by vm.currencies.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val search by vm.search.collectAsStateWithLifecycle()
    val tab by vm.tab.collectAsStateWithLifecycle()
    val onlyBalance by vm.onlyBalance.collectAsStateWithLifecycle()
    var showSort by remember { mutableStateOf(false) }
    var showParty by remember { mutableStateOf(false) }
    val colors = AppTheme.colors

    val allLabel = stringResource(R.string.tab_all)
    val tabs = buildList<Pair<AccountsTab, String>> {
        add(AccountsTab.All to allLabel)
        pages.forEach { p ->
            val t = when (p.id) {
                "customers" -> AccountsTab.Customers
                "suppliers" -> AccountsTab.Suppliers
                else -> AccountsTab.Page(p.id)
            }
            add(t to p.title)
        }
    }
    val currencyName = currencies.firstOrNull { it.code == settings.baseCurrency }?.name ?: settings.baseCurrency

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            OutlinedTextField(
                value = search,
                onValueChange = { vm.search.value = it },
                placeholder = { Text(stringResource(R.string.search_hint), style = MaterialTheme.typography.bodyMedium) },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                singleLine = true,
                shape = AppShapes.Input,
                textStyle = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.fillMaxWidth().padding(horizontal = Dimens.screenMargin, vertical = Spacing.sm),
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = Dimens.screenMargin),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                items(tabs) { entry -> AppChip(entry.second, tab == entry.first, { vm.tab.value = entry.first }) }
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = Dimens.screenMargin),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.currency_label, currencyName), style = MaterialTheme.typography.labelLarge)
                    Text(
                        stringResource(R.string.accounts_count, result.items.size),
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = { showSort = true }) {
                    Icon(Icons.Rounded.Sort, null, Modifier.padding(end = Spacing.xs))
                    Text(stringResource(R.string.sort_button), style = MaterialTheme.typography.labelLarge)
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = Dimens.screenMargin),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.only_balance), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Switch(checked = onlyBalance, onCheckedChange = { vm.onlyBalance.value = it })
            }
            if (result.items.isEmpty()) {
                EmptyState(
                    icon = Icons.Rounded.Groups,
                    text = stringResource(if (search.isBlank() && tab == AccountsTab.All && !onlyBalance) R.string.empty_accounts else R.string.empty_filtered),
                    modifier = Modifier.weight(1f),
                    actionLabel = stringResource(R.string.add_account),
                    onAction = { showParty = true },
                )
            } else {
                LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 80.dp)) {
                    items(result.items, key = { it.party.id }) { item ->
                        val sign = if (abs(item.balance) < 0.005) 0.0 else item.balance
                        PartyRow(
                            name = item.party.name,
                            badge = item.accountNo.toString(),
                            balanceText = formatAmount(abs(item.balance)),
                            balanceSign = sign,
                            onClick = { onOpenLedger(item.party.id) },
                        )
                    }
                }
            }
            Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = Dimens.elevation) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = Dimens.screenMargin, vertical = Spacing.md),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    FooterCell(stringResource(R.string.footer_taken), formatAmount(result.totalDebit), colors.debt)
                    FooterCell(stringResource(R.string.footer_given), formatAmount(result.totalCredit), colors.credit)
                    FooterCell(stringResource(R.string.footer_net), formatAmount(abs(result.net)), balanceColor(result.net))
                }
            }
        }
        if (result.items.isNotEmpty()) {
            FloatingActionButton(
                onClick = { showParty = true },
                containerColor = Palette.PrimaryVariant,
                contentColor = Palette.OnPrimary,
                shape = AppShapes.Button,
                modifier = Modifier.align(Alignment.BottomEnd).padding(Dimens.screenMargin).padding(bottom = 56.dp),
            ) { Icon(Icons.Rounded.Add, stringResource(R.string.add_account)) }
        }
    }

    if (showSort) {
        SortDialog(
            current = SortMethod.from(settings.accountsSortMethod),
            onSave = { vm.saveSort(it); showSort = false },
            onDismiss = { showSort = false },
        )
    }
    if (showParty) {
        PartyDialog(
            vm = forms, editing = null,
            defaultType = if (tab == AccountsTab.Suppliers) PartyType.SUPPLIER else PartyType.CUSTOMER,
            onDismiss = { showParty = false },
        )
    }
}

@Composable
private fun FooterCell(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelLarge, color = color)
    }
}
