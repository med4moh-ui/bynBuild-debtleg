package com.debtledger.app.ui.settings

import android.Manifest
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.debtledger.app.R
import com.debtledger.app.data.local.BackupFrequency
import com.debtledger.app.data.prefs.SummaryMode
import com.debtledger.app.data.usecase.AccountsTab
import com.debtledger.app.export.Shares
import com.debtledger.app.ui.components.AppButton
import com.debtledger.app.ui.components.ButtonKind
import com.debtledger.app.ui.components.CenterDialog
import com.debtledger.app.ui.components.ConfirmDialog
import com.debtledger.app.ui.components.PeriodSelector
import com.debtledger.app.ui.forms.DateField
import com.debtledger.app.ui.forms.DropdownField
import com.debtledger.app.ui.theme.AppShapes
import com.debtledger.app.ui.theme.AppTheme
import com.debtledger.app.ui.theme.Dimens
import com.debtledger.app.ui.theme.Spacing
import com.debtledger.app.ui.tools.ToolsViewModel
import com.debtledger.app.ui.util.LocalActivity
import com.debtledger.app.ui.util.PeriodSel
import com.debtledger.app.ui.util.Period
import com.debtledger.app.ui.util.periodSel
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.launch

@Composable
private fun ToolsCard(content: @Composable () -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = AppShapes.Card, color = MaterialTheme.colorScheme.surface, shadowElevation = Dimens.elevation) {
        Column(Modifier.padding(Dimens.cardPadding), verticalArrangement = Arrangement.spacedBy(Spacing.md)) { content() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupSection(vm: ToolsViewModel = hiltViewModel()) {
    val b by vm.backupSettings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = LocalActivity.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var lastFile by remember { mutableStateOf<File?>(null) }
    var showTime by remember { mutableStateOf(false) }
    var pendingUri by remember { mutableStateOf<Uri?>(null) }
    var restored by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { pendingUri = it }
    val lastText = b.lastBackupAt?.let {
        stringResource(
            R.string.bk_last,
            Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.US)),
        )
    } ?: stringResource(R.string.bk_never)

    ToolsCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.bk_enable), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Switch(b.enabled, { v -> vm.updateBackup { it.copy(enabled = v) } })
        }
        DropdownField(
            stringResource(R.string.bk_frequency),
            stringResource(if (b.frequency == BackupFrequency.DAILY) R.string.bk_daily else R.string.bk_weekly),
            listOf(BackupFrequency.DAILY.name to stringResource(R.string.bk_daily), BackupFrequency.WEEKLY.name to stringResource(R.string.bk_weekly)),
            { v -> vm.updateBackup { it.copy(frequency = BackupFrequency.valueOf(v)) } }, Modifier.fillMaxWidth(),
        )
        DateField(stringResource(R.string.bk_time), b.timeOfDay, { showTime = true }, Modifier.fillMaxWidth())
        DropdownField(
            stringResource(R.string.bk_max), b.maxBackups.toString(),
            listOf(1, 3, 5, 10, 20).map { it.toString() to it.toString() },
            { v -> vm.updateBackup { it.copy(maxBackups = v.toInt()) } }, Modifier.fillMaxWidth(),
        )
        Text(stringResource(R.string.bk_location), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(lastText, style = MaterialTheme.typography.labelLarge)
        AppButton(
            stringResource(if (busy) R.string.bk_busy else R.string.bk_now),
            {
                busy = true
                scope.launch {
                    try {
                        val f = vm.backupNow()
                        lastFile = f
                        Toast.makeText(context, context.getString(R.string.bk_done, f.name), Toast.LENGTH_LONG).show()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Toast.makeText(context, R.string.err_generic, Toast.LENGTH_LONG).show()
                    } finally {
                        busy = false
                    }
                }
            },
            Modifier.fillMaxWidth(), enabled = !busy,
        )
        lastFile?.let { f ->
            AppButton(stringResource(R.string.bk_share), { activity?.let { Shares.share(it, f, "application/zip") } }, Modifier.fillMaxWidth(), ButtonKind.Outline)
        }
        AppButton(
            stringResource(R.string.bk_restore), { picker.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
            Modifier.fillMaxWidth(), ButtonKind.Outline,
        )
    }

    if (showTime) {
        val parts = b.timeOfDay.split(":")
        val state = rememberTimePickerState(parts.getOrNull(0)?.toIntOrNull() ?: 2, parts.getOrNull(1)?.toIntOrNull() ?: 0, true)
        CenterDialog(stringResource(R.string.bk_time), { showTime = false }) {
            TimePicker(state)
            AppButton(stringResource(R.string.save), {
                val t = String.format(Locale.US, "%02d:%02d", state.hour, state.minute)
                vm.updateBackup { it.copy(timeOfDay = t) }
                showTime = false
            }, Modifier.fillMaxWidth())
        }
    }
    pendingUri?.let { uri ->
        ConfirmDialog(
            stringResource(R.string.bk_restore), stringResource(R.string.bk_restore_confirm),
            stringResource(R.string.bk_restore), stringResource(R.string.cancel),
            {
                pendingUri = null
                scope.launch {
                    try {
                        vm.restore(uri)
                        restored = true
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Toast.makeText(context, R.string.bk_restore_invalid, Toast.LENGTH_LONG).show()
                    }
                }
            },
            { pendingUri = null }, destructive = true,
        )
    }
    if (restored) {
        CenterDialog(stringResource(R.string.bk_restore), { }) {
            Text(stringResource(R.string.bk_restored), style = MaterialTheme.typography.bodyMedium)
            AppButton(stringResource(R.string.ok), {
                activity?.finishAndRemoveTask()
                Runtime.getRuntime().exit(0)
            }, Modifier.fillMaxWidth())
        }
    }
}

@Composable
fun ExportSection(vm: ToolsViewModel = hiltViewModel()) {
    val pages by vm.pages.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = LocalActivity.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var range by remember { mutableStateOf(periodSel(Period.MONTH)) }

    fun run(mime: String, block: suspend () -> File) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                val f = block()
                activity?.let { Shares.share(it, f, mime) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Toast.makeText(context, R.string.err_generic, Toast.LENGTH_LONG).show()
            } finally {
                busy = false
            }
        }
    }

    val pdf = "application/pdf"
    ToolsCard {
        AppButton(stringResource(R.string.ex_accounts), { run(pdf) { vm.partiesPdf(AccountsTab.All) } }, Modifier.fillMaxWidth(), ButtonKind.Outline, enabled = !busy)
        AppButton(stringResource(R.string.ex_customers), { run(pdf) { vm.partiesPdf(AccountsTab.Customers) } }, Modifier.fillMaxWidth(), ButtonKind.Outline, enabled = !busy)
        AppButton(stringResource(R.string.ex_suppliers), { run(pdf) { vm.partiesPdf(AccountsTab.Suppliers) } }, Modifier.fillMaxWidth(), ButtonKind.Outline, enabled = !busy)
        pages.filter { !it.isDefault }.forEach { page ->
            AppButton(
                stringResource(R.string.ex_page, page.title),
                { run(pdf) { vm.partiesPdf(AccountsTab.Page(page.id)) } }, Modifier.fillMaxWidth(), ButtonKind.Outline, enabled = !busy,
            )
        }
        AppButton(stringResource(R.string.ex_dashboard), { run(pdf) { vm.dashboardPdf() } }, Modifier.fillMaxWidth(), ButtonKind.Outline, enabled = !busy)
    }
    ToolsCard {
        Text(stringResource(R.string.ex_stats_period), style = MaterialTheme.typography.labelLarge)
        PeriodSelector(range, { range = it })
        Text(range.from.toString() + "  →  " + range.to.toString(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        AppButton(stringResource(R.string.ex_stats), { run(pdf) { vm.statsPdf(range.from, range.to) } }, Modifier.fillMaxWidth(), enabled = !busy)
    }
    ToolsCard {
        AppButton(stringResource(R.string.ex_csv_tx), { run("text/csv") { vm.transactionsCsv() } }, Modifier.fillMaxWidth(), ButtonKind.Outline, enabled = !busy)
        AppButton(stringResource(R.string.ex_csv_parties), { run("text/csv") { vm.partiesCsv() } }, Modifier.fillMaxWidth(), ButtonKind.Outline, enabled = !busy)
        AppButton(stringResource(R.string.ex_db), { run("application/octet-stream") { vm.dbCopy() } }, Modifier.fillMaxWidth(), ButtonKind.Outline, enabled = !busy)
        AppButton(stringResource(R.string.ex_full), { run("application/zip") { vm.fullExport() } }, Modifier.fillMaxWidth(), enabled = !busy)
    }
}

@Composable
fun NotificationsSection(vm: ToolsViewModel = hiltViewModel()) {
    val n by vm.notif.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) Toast.makeText(context, R.string.nt_perm_denied, Toast.LENGTH_LONG).show()
    }
    fun ask() {
        if (Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    @Composable
    fun SwitchRow(label: Int, checked: Boolean, onChange: (Boolean) -> Unit) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(label), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Switch(checked, { v -> if (v) ask(); onChange(v) })
        }
    }

    ToolsCard {
        SwitchRow(R.string.nt_due, n.dueReminder) { v -> vm.updateNotif { it.copy(dueReminder = v) } }
        SwitchRow(R.string.nt_limit, n.limitAlert) { v -> vm.updateNotif { it.copy(limitAlert = v) } }
        SwitchRow(R.string.nt_supplier, n.supplierDue) { v -> vm.updateNotif { it.copy(supplierDue = v) } }
        val labels = mapOf(
            SummaryMode.OFF to stringResource(R.string.nt_off),
            SummaryMode.DAILY to stringResource(R.string.bk_daily),
            SummaryMode.WEEKLY to stringResource(R.string.bk_weekly),
        )
        DropdownField(
            stringResource(R.string.nt_summary), labels.getValue(n.summary),
            labels.map { it.key.name to it.value },
            { v -> if (v != SummaryMode.OFF.name) ask(); vm.updateNotif { it.copy(summary = SummaryMode.valueOf(v)) } },
            Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun PinField(value: String, onChange: (String) -> Unit, label: String) {
    OutlinedTextField(
        value = value,
        onValueChange = { if (it.length <= 8) onChange(it.filter { c -> c.isDigit() }) },
        label = { Text(label) },
        singleLine = true,
        shape = AppShapes.Input,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
fun LockSection(vm: ToolsViewModel = hiltViewModel()) {
    val enabled by vm.lockEnabled.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var showSet by remember { mutableStateOf(false) }
    var showDisable by remember { mutableStateOf(false) }

    ToolsCard {
        Text(stringResource(if (enabled) R.string.lock_on else R.string.lock_off), style = MaterialTheme.typography.bodyLarge)
        AppButton(stringResource(if (enabled) R.string.lock_change else R.string.lock_enable), { showSet = true }, Modifier.fillMaxWidth())
        if (enabled) {
            AppButton(stringResource(R.string.lock_disable), { showDisable = true }, Modifier.fillMaxWidth(), ButtonKind.Debt)
        }
    }

    if (showSet) {
        var current by remember { mutableStateOf("") }
        var pin by remember { mutableStateOf("") }
        var confirm by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<Int?>(null) }
        CenterDialog(stringResource(R.string.set_lock), { showSet = false }) {
            if (enabled) PinField(current, { current = it }, stringResource(R.string.pin_current))
            PinField(pin, { pin = it }, stringResource(R.string.pin_new))
            PinField(confirm, { confirm = it }, stringResource(R.string.pin_confirm))
            err?.let { Text(stringResource(it), style = MaterialTheme.typography.labelLarge, color = AppTheme.colors.debt) }
            AppButton(stringResource(R.string.save), {
                scope.launch {
                    val e = vm.setPin(current, pin, confirm)
                    if (e == null) showSet = false else err = e
                }
            }, Modifier.fillMaxWidth())
        }
    }
    if (showDisable) {
        var current by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<Int?>(null) }
        CenterDialog(stringResource(R.string.lock_disable), { showDisable = false }) {
            PinField(current, { current = it }, stringResource(R.string.pin_current))
            err?.let { Text(stringResource(it), style = MaterialTheme.typography.labelLarge, color = AppTheme.colors.debt) }
            AppButton(stringResource(R.string.lock_disable), {
                scope.launch {
                    val e = vm.disableLock(current)
                    if (e == null) showDisable = false else err = e
                }
            }, Modifier.fillMaxWidth(), ButtonKind.Debt)
        }
    }
}

@Composable
fun ImportSection(vm: ToolsViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val scope = rememberCoroutineScope()
    var fileUri by remember { mutableStateOf<Uri?>(null) }
    var dbUri by remember { mutableStateOf<Uri?>(null) }
    var busy by remember { mutableStateOf(false) }
    var restored by remember { mutableStateOf(false) }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { fileUri = it }
    val dbPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { dbUri = it }

    ToolsCard {
        Text(stringResource(R.string.im_hint), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        AppButton(stringResource(R.string.im_file), { filePicker.launch(arrayOf("*/*")) }, Modifier.fillMaxWidth(), enabled = !busy)
        AppButton(stringResource(R.string.im_db), { dbPicker.launch(arrayOf("*/*")) }, Modifier.fillMaxWidth(), ButtonKind.Outline, enabled = !busy)
    }

    fileUri?.let { uri ->
        ConfirmDialog(
            stringResource(R.string.im_file), stringResource(R.string.im_confirm),
            stringResource(R.string.ok), stringResource(R.string.cancel),
            {
                fileUri = null
                busy = true
                scope.launch {
                    try {
                        val r = vm.importFile(uri)
                        Toast.makeText(context, context.getString(R.string.im_result, r.imported, r.skipped), Toast.LENGTH_LONG).show()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Toast.makeText(context, R.string.im_failed, Toast.LENGTH_LONG).show()
                    } finally {
                        busy = false
                    }
                }
            },
            { fileUri = null },
        )
    }
    dbUri?.let { uri ->
        ConfirmDialog(
            stringResource(R.string.im_db), stringResource(R.string.im_db_confirm),
            stringResource(R.string.ok), stringResource(R.string.cancel),
            {
                dbUri = null
                scope.launch {
                    try {
                        vm.restoreDb(uri)
                        restored = true
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Toast.makeText(context, R.string.bk_restore_invalid, Toast.LENGTH_LONG).show()
                    }
                }
            },
            { dbUri = null }, destructive = true,
        )
    }
    if (restored) {
        CenterDialog(stringResource(R.string.im_db), { }) {
            Text(stringResource(R.string.bk_restored), style = MaterialTheme.typography.bodyMedium)
            AppButton(stringResource(R.string.ok), {
                activity?.finishAndRemoveTask()
                Runtime.getRuntime().exit(0)
            }, Modifier.fillMaxWidth())
        }
    }
}
