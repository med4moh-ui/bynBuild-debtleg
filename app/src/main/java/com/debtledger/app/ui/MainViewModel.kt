package com.debtledger.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.debtledger.app.data.local.AppSettings
import com.debtledger.app.data.prefs.PrefsStore
import com.debtledger.app.data.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class MainViewModel @Inject constructor(
    settingsRepo: SettingsRepository,
    private val prefs: PrefsStore,
) : ViewModel() {
    val settings: StateFlow<AppSettings> = settingsRepo.observeSettings()
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    private val unlocked = MutableStateFlow(false)
    private val lockEnabled = MutableStateFlow<Boolean?>(null)

    /** null = لم يُحمَّل بعد، true = اعرض شاشة القفل. */
    val locked: StateFlow<Boolean?> = combine(lockEnabled, unlocked) { enabled, open -> enabled?.let { it && !open } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        viewModelScope.launch {
            prefs.lockEnabled.collect { enabled ->
                lockEnabled.value = enabled
                if (!enabled) unlocked.value = true
            }
        }
    }

    suspend fun tryUnlock(pin: String): Boolean {
        val ok = prefs.verifyPin(pin)
        if (ok) unlocked.value = true
        return ok
    }

    fun lockNow() {
        unlocked.value = false
    }
}
