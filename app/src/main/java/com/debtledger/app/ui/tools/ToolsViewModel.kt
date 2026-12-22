package com.debtledger.app.ui.tools

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.debtledger.app.R
import com.debtledger.app.data.backup.BackupService
import com.debtledger.app.data.importer.ImportResult
import com.debtledger.app.data.importer.ImportService
import com.debtledger.app.data.local.BackupSettings
import com.debtledger.app.data.local.CustomPage
import com.debtledger.app.data.prefs.NotifSettings
import com.debtledger.app.data.prefs.PrefsStore
import com.debtledger.app.data.repository.SettingsRepository
import com.debtledger.app.data.usecase.AccountsTab
import com.debtledger.app.export.ExportService
import com.debtledger.app.work.Scheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class ToolsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val export: ExportService,
    private val backup: BackupService,
    private val importer: ImportService,
    private val prefs: PrefsStore,
    private val settingsRepo: SettingsRepository,
) : ViewModel() {

    private fun <T> Flow<T>.state(initial: T): StateFlow<T> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)

    val backupSettings: StateFlow<BackupSettings> = settingsRepo.observeBackup().state(BackupSettings())
    val notif: StateFlow<NotifSettings> = prefs.notif.state(NotifSettings())
    val lockEnabled: StateFlow<Boolean> = prefs.lockEnabled.state(false)
    val pages: StateFlow<List<CustomPage>> = settingsRepo.observePages().state(emptyList())

    fun updateBackup(transform: (BackupSettings) -> BackupSettings) {
        viewModelScope.launch {
            val n = transform(settingsRepo.getBackup())
            settingsRepo.saveBackup(n)
            Scheduler.syncBackup(context, n)
        }
    }

    fun updateNotif(transform: (NotifSettings) -> NotifSettings) {
        viewModelScope.launch {
            prefs.updateNotif(transform)
            Scheduler.syncNotifications(context, prefs.notif.first())
        }
    }

    suspend fun backupNow(): File = backup.runNow()
    suspend fun restore(uri: Uri) = backup.restore(uri)

    suspend fun ledgerPdf(partyId: String): File = export.ledgerPdf(partyId)
    suspend fun pdfToPng(pdf: File): File = export.pdfToPng(pdf)
    suspend fun partiesPdf(tab: AccountsTab): File = export.partiesPdf(tab)
    suspend fun dashboardPdf(): File = export.dashboardPdf()
    suspend fun statsPdf(from: LocalDate, to: LocalDate): File = export.statsPdf(from, to)
    suspend fun transactionsCsv(): File = export.transactionsCsv()
    suspend fun partiesCsv(): File = export.partiesCsv()
    suspend fun dbCopy(): File = backup.dbCopy()
    suspend fun fullExport(): File = backup.createBackup()

    suspend fun importFile(uri: Uri): ImportResult = importer.import(uri)
    suspend fun restoreDb(uri: Uri) = backup.restoreRawDb(uri)

    suspend fun setPin(current: String?, new: String, confirm: String): Int? {
        if (lockEnabled.value && !prefs.verifyPin(current.orEmpty())) return R.string.pin_wrong
        if (new.length < 4 || !new.all { it.isDigit() }) return R.string.pin_short
        if (new != confirm) return R.string.pin_mismatch
        prefs.setPin(new)
        return null
    }

    suspend fun disableLock(current: String): Int? {
        if (!prefs.verifyPin(current)) return R.string.pin_wrong
        prefs.clearPin()
        return null
    }
}
