package com.debtledger.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.debtledger.app.R
import com.debtledger.app.data.local.AppSettings
import com.debtledger.app.data.local.Currency
import com.debtledger.app.data.local.CustomPage
import com.debtledger.app.data.local.ExchangeRate
import com.debtledger.app.data.local.InventorySnapshot
import com.debtledger.app.data.local.MessageTemplate
import com.debtledger.app.data.local.Party
import com.debtledger.app.data.local.PartyType
import com.debtledger.app.data.local.QuickChip
import com.debtledger.app.data.repository.InventoryRepository
import com.debtledger.app.data.repository.PartyRepository
import com.debtledger.app.data.repository.SettingsRepository
import com.debtledger.app.data.repository.TransactionRepository
import com.debtledger.app.data.repository.ValidationException
import com.debtledger.app.data.usecase.InventoryTotals
import com.debtledger.app.data.usecase.InventoryUseCase
import com.debtledger.app.data.usecase.SeedDefaultsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CurrencyBalance(val currency: String, val receivable: Double, val payable: Double)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repo: SettingsRepository,
    partyRepo: PartyRepository,
    txRepo: TransactionRepository,
    private val inventory: InventoryUseCase,
    private val inventoryRepo: InventoryRepository,
    private val seed: SeedDefaultsUseCase,
) : ViewModel() {

    private fun <T> Flow<T>.state(initial: T): StateFlow<T> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)

    val settings: StateFlow<AppSettings> = repo.observeSettings().state(AppSettings())
    val pages: StateFlow<List<CustomPage>> = repo.observePages().state(emptyList())
    val chips: StateFlow<List<QuickChip>> = repo.observeChips().state(emptyList())
    val currencies: StateFlow<List<Currency>> = repo.observeCurrencies().state(emptyList())
    val rates: StateFlow<Map<String, Double>> = repo.observeRates()
        .map { l: List<ExchangeRate> -> l.associate { it.currencyCode to it.rateToBase } }.state(emptyMap())
    val templates: StateFlow<List<MessageTemplate>> = repo.observeTemplates().state(emptyList())
    val parties: StateFlow<List<Party>> = partyRepo.observeAll()
        .map { l -> l.map { it.party }.sortedBy { it.name.lowercase() } }.state(emptyList())
    val balances: StateFlow<List<CurrencyBalance>> = txRepo.observeCurrencyBalances().map { list ->
        list.groupBy { it.currency }.map { (c, l) ->
            CurrencyBalance(
                c,
                l.firstOrNull { it.partyType == PartyType.CUSTOMER }?.balance ?: 0.0,
                l.firstOrNull { it.partyType == PartyType.SUPPLIER }?.balance ?: 0.0,
            )
        }.sortedBy { it.currency }
    }.state(emptyList())
    val snapshots: StateFlow<List<InventorySnapshot>> = inventoryRepo.observeAll().state(emptyList())
    val invTotals: StateFlow<InventoryTotals> = inventory.observeTotals().state(InventoryTotals(0.0, 0.0))

    private val channel = Channel<Int>(Channel.BUFFERED)
    val messages: Flow<Int> = channel.receiveAsFlow()

    private fun launchSafe(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: ValidationException) {
                channel.send(e.messageRes)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                channel.send(R.string.err_generic)
            }
        }
    }

    fun update(transform: (AppSettings) -> AppSettings) = launchSafe { repo.saveSettings(transform(repo.getSettings())) }

    fun addPage(title: String) = launchSafe { repo.addPage(title) }
    fun renamePage(id: String, title: String) = launchSafe { repo.renamePage(id, title) }
    fun deletePage(id: String) = launchSafe { repo.deletePage(id) }
    fun reorderPages(ids: List<String>) = launchSafe { repo.reorderPages(ids) }
    fun setPageMembers(pageId: String, selected: Set<String>, previous: Set<String>) = launchSafe {
        repo.movePartiesToPage(selected.toList(), pageId)
        repo.movePartiesToPage((previous - selected).toList(), null)
    }

    fun addChip(label: String) = launchSafe { repo.addChip(label) }
    fun renameChip(chip: QuickChip, label: String) = launchSafe { repo.renameChip(chip, label) }
    fun deleteChip(chip: QuickChip) = launchSafe { repo.deleteChip(chip) }
    fun reorderChips(list: List<QuickChip>) = launchSafe { repo.reorderChips(list) }

    fun addCurrency(code: String, name: String, symbol: String, rate: Double?) = launchSafe {
        if (rate == null || rate <= 0.0) throw ValidationException(R.string.err_rate_invalid)
        repo.addCurrency(code, name, symbol)
        repo.updateRate(code.trim().uppercase(), rate)
    }
    fun updateRate(code: String, rate: Double?) = launchSafe {
        if (rate == null) throw ValidationException(R.string.err_rate_invalid)
        repo.updateRate(code, rate)
    }
    fun deleteCurrency(code: String) = launchSafe { repo.deleteCurrency(code) }

    fun saveTemplate(template: MessageTemplate) = launchSafe { repo.saveTemplate(template) }
    fun deleteTemplate(template: MessageTemplate) = launchSafe { repo.deleteTemplate(template) }

    fun saveSnapshot(cash: Double, goods: Double, note: String?) = launchSafe {
        inventory.saveSnapshot(cash, goods, invTotals.value, note)
        channel.send(R.string.msg_saved)
    }
    fun deleteSnapshot(s: InventorySnapshot) = launchSafe { inventoryRepo.delete(s) }
    fun difference(cash: Double, goods: Double): Double = inventory.difference(cash, goods, invTotals.value)

    fun resetAll() = launchSafe {
        seed.reset()
        channel.send(R.string.msg_reset_done)
    }
}
