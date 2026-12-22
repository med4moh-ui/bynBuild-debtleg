package com.debtledger.app.ui.theme

import android.content.Context
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val cairoFiles = listOf(
    "Cairo-Regular.ttf" to FontWeight.Normal,
    "Cairo-Medium.ttf" to FontWeight.Medium,
    "Cairo-SemiBold.ttf" to FontWeight.SemiBold,
    "Cairo-Bold.ttf" to FontWeight.Bold,
)

fun loadCairo(context: Context): FontFamily {
    val existing = runCatching { context.assets.list("fonts")?.toSet().orEmpty() }.getOrDefault(emptySet())
    val fonts = cairoFiles.filter { it.first in existing }.map { (file, weight) ->
        Font(path = "fonts/$file", assetManager = context.assets, weight = weight)
    }
    return if (fonts.isEmpty()) FontFamily.Default else FontFamily(fonts)
}

fun appTypography(family: FontFamily): Typography {
    fun s(size: Int, weight: FontWeight, line: Int) =
        TextStyle(fontFamily = family, fontSize = size.sp, fontWeight = weight, lineHeight = line.sp)
    return Typography(
        displayLarge = s(28, FontWeight.Bold, 36),
        headlineMedium = s(22, FontWeight.Bold, 28),
        titleLarge = s(18, FontWeight.Bold, 24),
        titleMedium = s(16, FontWeight.SemiBold, 24),
        bodyLarge = s(15, FontWeight.Medium, 22),
        bodyMedium = s(14, FontWeight.Normal, 20),
        labelLarge = s(13, FontWeight.SemiBold, 18),
        labelSmall = s(11, FontWeight.Medium, 16),
    )
}
