package com.debtledger.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection

val LocalAppColors = staticCompositionLocalOf { LightAppColors }

object AppTheme {
    val colors: AppColors
        @Composable @ReadOnlyComposable get() = LocalAppColors.current
}

@Composable
fun DebtLedgerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    rtl: Boolean = true,
    accent: Color = Palette.Primary,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val family = remember { loadCairo(context) }
    val scheme = if (darkTheme) {
        darkColorScheme(
            primary = accent, onPrimary = Palette.OnPrimary, secondary = Palette.PrimaryVariant,
            background = Palette.DBackground, surface = Palette.DSurface,
            surfaceVariant = Palette.DSurfaceVariant, onSurface = Palette.DOnSurface,
            onSurfaceVariant = Palette.DOnSurfaceVariant, outline = Palette.DOutline,
            outlineVariant = Palette.DOutline, error = Palette.Debt,
        )
    } else {
        lightColorScheme(
            primary = accent, onPrimary = Palette.OnPrimary, secondary = Palette.PrimaryVariant,
            background = Palette.LBackground, surface = Palette.LSurface,
            surfaceVariant = Palette.LSurfaceVariant, onSurface = Palette.LOnSurface,
            onSurfaceVariant = Palette.LOnSurfaceVariant, outline = Palette.LOutline,
            outlineVariant = Palette.LOutline, error = Palette.Debt,
        )
    }
    CompositionLocalProvider(
        LocalAppColors provides (if (darkTheme) DarkAppColors else LightAppColors),
        LocalLayoutDirection provides (if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr),
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = appTypography(family),
            shapes = MaterialShapes,
            content = content,
        )
    }
}
