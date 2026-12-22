package com.debtledger.app.ui.forms

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.debtledger.app.R
import com.debtledger.app.data.local.Party
import com.debtledger.app.data.local.PartyType
import com.debtledger.app.data.usecase.PartyInput
import com.debtledger.app.ui.components.AppButton
import com.debtledger.app.ui.components.AppChip
import com.debtledger.app.ui.components.AppDatePickerDialog
import com.debtledger.app.ui.components.ButtonKind
import com.debtledger.app.ui.components.CenterDialog
import com.debtledger.app.ui.components.ConfirmDialog
import com.debtledger.app.ui.theme.AppTheme
import com.debtledger.app.ui.theme.Spacing
import com.debtledger.app.ui.util.parseNumber
import com.debtledger.app.ui.util.plainNumber
import java.time.LocalDate
import kotlinx.coroutines.launch

@Composable
fun PartyDialog(
    vm: FormsViewModel,
    editing: Party?,
    defaultType: PartyType,
    onDismiss: () -> Unit,
    onDeleted: () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val pages by vm.pages.collectAsStateWithLifecycle()
    var type by rememberSaveable { mutableStateOf(editing?.type ?: defaultType) }
    var name by rememberSaveable { mutableStateOf(editing?.name ?: "") }
    var phone by rememberSaveable { mutableStateOf(editing?.phone ?: "") }
    var note by rememberSaveable { mutableStateOf(editing?.note ?: "") }
    var limit by rememberSaveable { mutableStateOf(editing?.creditLimit?.let(::plainNumber) ?: "") }
    var dueDay by rememberSaveable { mutableLongStateOf(editing?.dueDate?.toEpochDay() ?: -1L) }
    var pageId by rememberSaveable { mutableStateOf(editing?.pageId) }
    var errorRes by remember { mutableStateOf<Int?>(null) }
    var saving by remember { mutableStateOf(false) }
    var showDate by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    val customPages = pages.filter { !it.isDefault }
    val noPage = stringResource(R.string.no_page)

    CenterDialog(
        title = stringResource(if (editing == null) R.string.party_dialog_new else R.string.party_dialog_edit),
        onDismiss = onDismiss,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            AppChip(stringResource(R.string.type_customer), type == PartyType.CUSTOMER, { type = PartyType.CUSTOMER })
            AppChip(stringResource(R.string.type_supplier), type == PartyType.SUPPLIER, { type = PartyType.SUPPLIER })
        }
        AppTextField(name, { name = it }, stringResource(R.string.field_name), Modifier.fillMaxWidth())
        AppTextField(phone, { phone = it }, stringResource(R.string.field_phone), Modifier.fillMaxWidth(), KeyboardType.Phone)
        AppTextField(note, { note = it }, stringResource(R.string.field_note), Modifier.fillMaxWidth())
        AppTextField(limit, { limit = it }, stringResource(R.string.field_credit_limit), Modifier.fillMaxWidth(), KeyboardType.Decimal)
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            DateField(
                stringResource(R.string.field_due_date),
                if (dueDay >= 0) LocalDate.ofEpochDay(dueDay).toString() else "",
                { showDate = true }, Modifier.weight(1f),
            )
            if (dueDay >= 0) {
                TextButton(onClick = { dueDay = -1L }) { Text(stringResource(R.string.clear)) }
            }
        }
        if (customPages.isNotEmpty()) {
            DropdownField(
                label = stringResource(R.string.field_page),
                value = customPages.firstOrNull { it.id == pageId }?.title ?: noPage,
                options = listOf("" to noPage) + customPages.map { it.id to it.title },
                onSelect = { pageId = it.ifEmpty { null } },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        errorRes?.let {
            Text(stringResource(it), style = MaterialTheme.typography.labelLarge, color = AppTheme.colors.debt)
        }
        AppButton(
            text = stringResource(R.string.save),
            onClick = {
                val limitText = limit.trim()
                val limitValue = if (limitText.isEmpty()) null else parseNumber(limitText)
                if (limitText.isNotEmpty() && limitValue == null) { errorRes = R.string.err_amount_invalid; return@AppButton }
                saving = true
                scope.launch {
                    val err = vm.saveParty(
                        PartyInput(
                            id = editing?.id, name = name, type = type, phone = phone, note = note,
                            pageId = pageId, creditLimit = limitValue,
                            dueDate = if (dueDay >= 0) LocalDate.ofEpochDay(dueDay) else null,
                        )
                    )
                    saving = false
                    if (err == null) onDismiss() else errorRes = err
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = !saving,
        )
        if (editing != null) {
            AppButton(stringResource(R.string.delete), { showDelete = true }, Modifier.fillMaxWidth(), ButtonKind.Outline)
        }
    }

    if (showDate) {
        AppDatePickerDialog(
            if (dueDay >= 0) LocalDate.ofEpochDay(dueDay) else LocalDate.now(),
            { dueDay = it.toEpochDay(); showDate = false }, { showDate = false },
        )
    }
    if (showDelete && editing != null) {
        ConfirmDialog(
            title = stringResource(R.string.delete_confirm_title),
            message = stringResource(R.string.delete_party_msg),
            confirmText = stringResource(R.string.delete),
            cancelText = stringResource(R.string.cancel),
            onConfirm = {
                scope.launch {
                    val err = vm.deleteParty(editing.id)
                    showDelete = false
                    if (err == null) { onDismiss(); onDeleted() } else errorRes = err
                }
            },
            onDismiss = { showDelete = false },
            destructive = true,
        )
    }
}
