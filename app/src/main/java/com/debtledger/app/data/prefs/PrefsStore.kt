package com.debtledger.app.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "app_prefs")

enum class SummaryMode { OFF, DAILY, WEEKLY }

data class NotifSettings(
    val dueReminder: Boolean = false,
    val limitAlert: Boolean = false,
    val supplierDue: Boolean = false,
    val summary: SummaryMode = SummaryMode.OFF,
    val lastSummaryDay: Long = 0L,
) {
    val anyEnabled: Boolean get() = dueReminder || limitAlert || supplierDue || summary != SummaryMode.OFF
}

@Singleton
class PrefsStore @Inject constructor(@ApplicationContext private val context: Context) {
    private object K {
        val due = booleanPreferencesKey("n_due")
        val limit = booleanPreferencesKey("n_limit")
        val supplier = booleanPreferencesKey("n_supplier")
        val summary = stringPreferencesKey("n_summary")
        val lastSummary = longPreferencesKey("n_last_summary")
        val pinHash = stringPreferencesKey("pin_hash")
        val pinSalt = stringPreferencesKey("pin_salt")
    }

    private fun Preferences.toNotif() = NotifSettings(
        dueReminder = this[K.due] ?: false,
        limitAlert = this[K.limit] ?: false,
        supplierDue = this[K.supplier] ?: false,
        summary = runCatching { SummaryMode.valueOf(this[K.summary] ?: "OFF") }.getOrDefault(SummaryMode.OFF),
        lastSummaryDay = this[K.lastSummary] ?: 0L,
    )

    val notif: Flow<NotifSettings> = context.dataStore.data.map { it.toNotif() }

    suspend fun updateNotif(transform: (NotifSettings) -> NotifSettings) {
        context.dataStore.edit { p ->
            val n = transform(p.toNotif())
            p[K.due] = n.dueReminder
            p[K.limit] = n.limitAlert
            p[K.supplier] = n.supplierDue
            p[K.summary] = n.summary.name
            p[K.lastSummary] = n.lastSummaryDay
        }
    }

    val lockEnabled: Flow<Boolean> = context.dataStore.data.map { it[K.pinHash] != null }

    private fun hash(salt: String, pin: String): String =
        MessageDigest.getInstance("SHA-256").digest((salt + ":" + pin).toByteArray())
            .joinToString("") { "%02x".format(it) }

    suspend fun setPin(pin: String) {
        val saltBytes = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val salt = Base64.getEncoder().encodeToString(saltBytes)
        context.dataStore.edit { p ->
            p[K.pinSalt] = salt
            p[K.pinHash] = hash(salt, pin)
        }
    }

    suspend fun clearPin() {
        context.dataStore.edit { p ->
            p.remove(K.pinHash)
            p.remove(K.pinSalt)
        }
    }

    suspend fun verifyPin(pin: String): Boolean {
        val p = context.dataStore.data.first()
        val salt = p[K.pinSalt] ?: return false
        return p[K.pinHash] == hash(salt, pin)
    }
}
