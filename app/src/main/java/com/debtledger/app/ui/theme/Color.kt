package com.debtledger.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

object Palette {
    val Primary = Color(0xFF059669)
    val PrimaryVariant = Color(0xFF047857)
    val OnPrimary = Color(0xFFFFFFFF)
    val Debt = Color(0xFFDC2626)
    val DebtSurface = Color(0xFFFEF2F2)
    val Credit = Color(0xFF059669)
    val CreditSurface = Color(0xFFECFDF5)
    val Warning = Color(0xFFF59E0B)
    val WarningSurface = Color(0xFFFFFBEB)
    val Info = Color(0xFF2563EB)
    val InfoSurface = Color(0xFFEFF6FF)

    val LBackground = Color(0xFFF8FAFC)
    val LSurface = Color(0xFFFFFFFF)
    val LSurfaceVariant = Color(0xFFF1F5F9)
    val LOnSurface = Color(0xFF0F172A)
    val LOnSurfaceVariant = Color(0xFF64748B)
    val LOutline = Color(0xFFE2E8F0)

    val DBackground = Color(0xFF0B1220)
    val DSurface = Color(0xFF111C2E)
    val DSurfaceVariant = Color(0xFF1E293B)
    val DOnSurface = Color(0xFFF1F5F9)
    val DOnSurfaceVariant = Color(0xFF94A3B8)
    val DOutline = Color(0xFF334155)
}

@Immutable
class AppColors(
    val debt: Color,
    val debtSurface: Color,
    val credit: Color,
    val creditSurface: Color,
    val warning: Color,
    val warningSurface: Color,
    val info: Color,
    val infoSurface: Color,
    val neutral: Color,
    val neutralSurface: Color,
)

val LightAppColors = AppColors(
    debt = Palette.Debt, debtSurface = Palette.DebtSurface,
    credit = Palette.Credit, creditSurface = Palette.CreditSurface,
    warning = Palette.Warning, warningSurface = Palette.WarningSurface,
    info = Palette.Info, infoSurface = Palette.InfoSurface,
    neutral = Palette.LOnSurfaceVariant, neutralSurface = Palette.LSurfaceVariant,
)

val DarkAppColors = AppColors(
    debt = Palette.Debt, debtSurface = Palette.Debt.copy(alpha = 0.16f),
    credit = Palette.Credit, creditSurface = Palette.Credit.copy(alpha = 0.16f),
    warning = Palette.Warning, warningSurface = Palette.Warning.copy(alpha = 0.16f),
    info = Palette.Info, infoSurface = Palette.Info.copy(alpha = 0.16f),
    neutral = Palette.DOnSurfaceVariant, neutralSurface = Palette.DSurfaceVariant,
)
