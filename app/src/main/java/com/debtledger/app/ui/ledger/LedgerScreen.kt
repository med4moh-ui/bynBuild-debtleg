package com.debtledger.app.ui.ledger

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.debtledger.app.R
import com.debtledger.app.data.local.Direction
import com.debtledger.app.data.local.LedgerTransaction
import com.debtledger.app.data.local.PartyType
import com.debtledger.app.data.repository.SettingsRepository
import com.debtledger.app.data.usecase.GetLedgerUseCase
import com.debtledger.app.data.usecase.LedgerState
import com.debtledger.app.data.usecase.isZeroBalance
import com.debtledger.app.export.MessageSender
import com.debtledger.app.export.Shares
import com.debtledger.app.ui.components.AppButton
import com.debtledger.app.ui.components.ButtonKind
import com.debtledger.app.ui.components.EmptyState
import com.debtledger.app.ui.components.LedgerHeader
import com.debtledger.app.ui.components.TransactionRow
import com.debtledger.app.ui.components.balanceColor
import com.debtledger.app.ui.forms.AppTextField
import com.debtledger.app.ui.forms.FormsViewModel
import com.debtledger.app.ui.forms.PartyDialog
import com.debtledger.app.ui.forms.TransactionDialog
import com.debtledger.app.ui.theme.AppTheme
import com.debtledger.app.ui.theme.Dimens
import com.debtledger.app.ui.theme.Spacing
import com.debtledger.app.ui.tools.ToolsViewModel
import com.debtledger.app.ui.util.LocalActivity
import com.debtledger.app.ui.util.formatAmount
import com.debtledger.app.ui.util.formatDateTime
import com.debtledger.app.ui.util.plainNumber
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.abs
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class LedgerViewModel @Inject constructor(
    handle: SavedStateHandle,
    getLedger: GetLedgerUseCase,
    settingsRepo: SettingsRepository,
) : ViewModel() {
    private val partyId: String = checkNotNull(handle["partyId"])
    val state: StateFlow<LedgerState> = getLedger(partyId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LedgerState(null, emptyList(), 0.0, 0.0, 0.0))
    val baseCurrency: StateFlow<String> = settingsRepo.observeSettings().map { it.baseCurrency }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "YER")
}

private data class TxDialogState(val direction: Direction, val editing: LedgerTransaction?)

@Composable
private fun SummaryCell(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelLarge, color = color)
    }
}

@Composable
fun LedgerScreen(
    onBack: () -> Unit,
    vm: LedgerViewModel = hiltViewModel(),
    forms: FormsViewModel = hiltViewModel(),
    tools: ToolsViewModel = hiltViewModel(),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val base by vm.baseCurrency.collectAsStateWithLifecycle()
    val party = state.party?.party
    val colors = AppTheme.colors
    val context = LocalContext.current
    val activity = LocalActivity.current
    val scope = rememberCoroutineScope()
    var txDialog by remember { mutableStateOf<TxDialogState?>(null) }
    var showEdit by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var searching by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val isCustomer = party?.type != PartyType.SUPPLIER

    val shown = remember(state.rows, query) {
        val q = query.trim()
        val all = state.rows.asReversed()
        if (q.isEmpty()) all else all.filter {
            it.tx.description.contains(q, true) || plainNumber(it.tx.totalAmount).contains(q) || it.tx.txDate.toString().contains(q)
        }
    }

    fun export(kind: String) {
        val p = party ?: return
        val act = activity ?: return
        if (busy) return
        busy = true
        scope.launch {
            try {
                val pdf = tools.ledgerPdf(p.id)
                when (kind) {
                    "pdf" -> Shares.share(act, pdf, "application/pdf")
                    "wa" -> Shares.share(act, pdf, "application/pdf", "com.whatsapp")
                    "png" -> Shares.share(act, tools.pdfToPng(pdf), "image/png")
                    "print" -> Shares.print(act, pdf, p.name)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Toast.makeText(context, R.string.err_generic, Toast.LENGTH_LONG).show()
            } finally {
                busy = false
            }
        }
    }

    fun remind() {
        val p = party ?: return
        val act = activity ?: return
        scope.launch {
            val msg = forms.composeAutoMessage(p.id, "", force = true)
            if (msg != null) MessageSender.open(act, msg.phone, msg.text)
            else Toast.makeText(context, R.string.msg_no_template, Toast.LENGTH_LONG).show()
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = Spacing.sm, vertical = Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back)) }
            Text(
                party?.name.orEmpty(), style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            IconButton(onClick = { searching = !searching; if (!searching) query = "" }) {
                Icon(Icons.Rounded.Search, stringResource(R.string.ledger_search))
            }
            IconButton(onClick = { showEdit = true }, enabled = party != null) {
                Icon(Icons.Rounded.Edit, stringResource(R.string.edit))
            }
            Box {
                IconButton(onClick = { menu = true }, enabled = party != null) {
                    Icon(Icons.Rounded.MoreVert, stringResource(R.string.more))
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.ledger_menu_pdf)) }, onClick = { menu = false; export("pdf") })
                    DropdownMenuItem(text = { Text(stringResource(R.string.ledger_menu_whatsapp)) }, onClick = { menu = false; export("wa") })
                    DropdownMenuItem(text = { Text(stringResource(R.string.ledger_menu_png)) }, onClick = { menu = false; export("png") })
                    DropdownMenuItem(text = { Text(stringResource(R.string.ledger_menu_print)) }, onClick = { menu = false; export("print") })
                    DropdownMenuItem(text = { Text(stringResource(R.string.ledger_menu_remind)) }, onClick = { menu = false; remind() })
                }
            }
        }
        if (searching) {
            AppTextField(
                query, { query = it }, stringResource(R.string.ledger_search_hint),
                Modifier.fillMaxWidth().padding(horizontal = Dimens.screenMargin, vertical = Spacing.xs),
            )
        }
        LedgerHeader()
        if (shown.isEmpty()) {
            EmptyState(Icons.Rounded.ReceiptLong, stringResource(R.string.ledger_empty), Modifier.weight(1f))
        } else {
            LazyColumn(Modifier.weight(1f)) {
                items(shown, key = { it.tx.id }) { row ->
                    val tx = row.tx
                    val sign = if (isZeroBalance(row.runningBalance)) 0.0 else row.runningBalance
                    val amountText = if (tx.originalCurrency == base) {
                        formatAmount(tx.totalAmount)
                    } else {
                        formatAmount(tx.totalAmount) + " " + tx.originalCurrency + "\n= " + formatAmount(tx.baseAmount)
                    }
                    TransactionRow(
                        dateText = formatDateTime(tx.txDate, tx.createdAt),
                        amountText = amountText,
                        isDebit = tx.direction == Direction.DEBIT,
                        details = tx.description,
                        balanceText = formatAmount(abs(row.runningBalance)),
                        balanceSign = sign,
                        hasAttachment = tx.receiptImagePath != null,
                        onClick = { txDialog = TxDialogState(tx.direction, tx) },
                    )
                }
            }
        }
        Surface(color = MaterialTheme.colorScheme.surfaceVariant) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = Dimens.screenMargin, vertical = Spacing.sm),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                SummaryCell(stringResource(R.string.footer_taken), formatAmount(state.totalDebit), colors.debt)
                SummaryCell(stringResource(R.string.footer_given), formatAmount(state.totalCredit), colors.credit)
                SummaryCell(stringResource(R.string.footer_net), formatAmount(abs(state.balance)), balanceColor(state.balance))
            }
        }
        Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = Dimens.elevation) {
            Row(
                Modifier.fillMaxWidth().padding(Dimens.screenMargin),
                horizontalArrangement = Arrangement.spacedBy(Dimens.cardGap),
            ) {
                AppButton(
                    stringResource(if (isCustomer) R.string.ledger_debit_customer else R.string.ledger_debit_supplier),
                    { txDialog = TxDialogState(Direction.DEBIT, null) },
                    Modifier.weight(1f), ButtonKind.Debt, enabled = party != null,
                )
                AppButton(
                    stringResource(if (isCustomer) R.string.ledger_credit_customer else R.string.ledger_credit_supplier),
                    { txDialog = TxDialogState(Direction.CREDIT, null) },
                    Modifier.weight(1f), ButtonKind.Credit, enabled = party != null,
                )
            }
        }
    }

    txDialog?.let { d ->
        TransactionDialog(forms, party?.id, d.direction, d.editing) { txDialog = null }
    }
    if (showEdit && party != null) {
        PartyDialog(forms, party, party.type, { showEdit = false }, onDeleted = onBack)
    }
}
