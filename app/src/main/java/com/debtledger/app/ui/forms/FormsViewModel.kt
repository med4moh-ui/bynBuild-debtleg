package com.debtledger.app.ui.forms

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.debtledger.app.R
import com.debtledger.app.data.local.AppSettings
import com.debtledger.app.data.local.Currency
import com.debtledger.app.data.local.CustomPage
import com.debtledger.app.data.local.Party
import com.debtledger.app.data.local.QuickChip
import com.debtledger.app.data.repository.PartyRepository
import com.debtledger.app.data.repository.SettingsRepository
import com.debtledger.app.data.repository.TransactionRepository
import com.debtledger.app.data.repository.ValidationException
import com.debtledger.app.data.usecase.PartyInput
import com.debtledger.app.data.usecase.SavePartyUseCase
import com.debtledger.app.data.usecase.SaveTransactionUseCase
import com.debtledger.app.data.usecase.TransactionInput
import android.content.Context
import com.debtledger.app.ui.util.formatAmount
import com.debtledger.app.util.Locales
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import kotlin.math.abs
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class FormsViewModel @Inject constructor(
    private val partyRepo: PartyRepository,
    private val txRepo: TransactionRepository,
    private val settingsRepo: SettingsRepository,
    private val saveTransactionUseCase: SaveTransactionUseCase,
    private val savePartyUseCase: SavePartyUseCase,
    @ApplicationContext private val appContext: Context,
) : ViewModel() {

    private fun <T> Flow<T>.state(initial: T): StateFlow<T> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)

    val parties: StateFlow<List<Party>> = partyRepo.observeAll()
        .map { list -> list.map { it.party }.sortedBy { it.name.lowercase() } }.state(emptyList())
    val currencies: StateFlow<List<Currency>> = settingsRepo.observeCurrencies().state(emptyList())
    val rates: StateFlow<Map<String, Double>> = settingsRepo.observeRates()
        .map { list -> list.associate { it.currencyCode to it.rateToBase } }.state(emptyMap())
    val chips: StateFlow<List<QuickChip>> = settingsRepo.observeChips().state(emptyList())
    val pages: StateFlow<List<CustomPage>> = settingsRepo.observePages().state(emptyList())
    val baseCurrency: StateFlow<String> = settingsRepo.observeSettings().map(AppSettings::baseCurrency).state("YER")

    private suspend fun guard(block: suspend () -> Unit): Int? = try {
        block()
        null
    } catch (e: ValidationException) {
        e.messageRes
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        R.string.err_generic
    }

    suspend fun saveTransaction(input: TransactionInput): Int? = guard { saveTransactionUseCase(input) }
    suspend fun saveParty(input: PartyInput): Int? = guard { savePartyUseCase(input) }
    suspend fun deleteTransaction(id: String): Int? = guard { txRepo.delete(id) }
    suspend fun deleteParty(id: String): Int? = guard { partyRepo.get(id)?.let { partyRepo.delete(it) } }
    data class AutoMessage(val phone: String?, val text: String)

    /** يبني رسالة من أول قالب. force=true يتجاوز مفتاح التفعيل (للتذكير اليدوي). */
    suspend fun composeAutoMessage(partyId: String, details: String, force: Boolean = false): AutoMessage? {
        val s = settingsRepo.getSettings()
        if (!s.autoMessageEnabled && !force) return null
        val template = settingsRepo.observeTemplates().first().firstOrNull() ?: return null
        val item = partyRepo.observeOne(partyId).first() ?: return null
        val c = Locales.wrap(appContext, s.language)
        val dir = when {
            abs(item.balance) < 0.005 -> ""
            item.balance > 0 -> " (" + c.getString(R.string.bal_owes) + ")"
            else -> " (" + c.getString(R.string.bal_has) + ")"
        }
        val balance = formatAmount(abs(item.balance)) + " " + s.baseCurrency + dir
        val text = template.body
            .replace("{shop}", s.shopName.ifBlank { c.getString(R.string.app_name) })
            .replace("{party}", item.party.name)
            .replace("{details}", details)
            .replace("{balance}", balance)
        return AutoMessage(item.party.phone, text)
    }

    fun useChip(label: String) {
        viewModelScope.launch { settingsRepo.useChip(label) }
    }
}
