package com.debtledger.app

import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.debtledger.app.data.local.ThemeMode
import com.debtledger.app.ui.AppRoot
import com.debtledger.app.ui.MainViewModel
import com.debtledger.app.ui.lock.LockScreen
import com.debtledger.app.ui.theme.DebtLedgerTheme
import com.debtledger.app.ui.theme.Palette
import com.debtledger.app.ui.util.LocalActivity
import com.debtledger.app.util.Locales
import com.debtledger.app.widget.WidgetUpdater
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()
    private var stoppedAt = 0L

    override fun onStop() {
        super.onStop()
        stoppedAt = SystemClock.elapsedRealtime()
        WidgetUpdater.refresh(applicationContext)
    }

    override fun onStart() {
        super.onStart()
        if (stoppedAt != 0L && SystemClock.elapsedRealtime() - stoppedAt > 30_000L) viewModel.lockNow()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val s by viewModel.settings.collectAsStateWithLifecycle()
            val locked by viewModel.locked.collectAsStateWithLifecycle()
            val dark = when (s.themeMode) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            val accent = remember(s.accentColor) {
                runCatching { Color(android.graphics.Color.parseColor(s.accentColor)) }.getOrDefault(Palette.Primary)
            }
            val baseContext = LocalContext.current
            val localized = remember(baseContext, s.language) { Locales.wrap(baseContext, s.language) }
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalActivity provides this@MainActivity,
                LocalContext provides localized,
                LocalConfiguration provides localized.resources.configuration,
                LocalDensity provides Density(density.density, density.fontScale * s.fontScale),
            ) {
                DebtLedgerTheme(darkTheme = dark, rtl = s.language == com.debtledger.app.data.local.Language.AR, accent = accent) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        when (locked) {
                            null -> Unit
                            true -> LockScreen(onSubmit = { viewModel.tryUnlock(it) })
                            false -> AppRoot()
                        }
                    }
                }
            }
        }
    }
}
