package com.debtledger.app.util

import android.content.Context
import android.content.res.Configuration
import com.debtledger.app.data.local.Language
import java.util.Locale

object Locales {
    fun wrap(ctx: Context, language: Language): Context {
        val cfg = Configuration(ctx.resources.configuration)
        cfg.setLocale(Locale(if (language == Language.AR) "ar" else "en"))
        return ctx.createConfigurationContext(cfg)
    }
}
