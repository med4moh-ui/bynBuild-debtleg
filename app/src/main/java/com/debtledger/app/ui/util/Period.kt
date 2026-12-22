package com.debtledger.app.ui.util

import java.time.LocalDate

enum class Period { DAY, WEEK, MONTH, CUSTOM }

data class PeriodSel(val period: Period, val from: LocalDate, val to: LocalDate)

fun periodSel(period: Period, today: LocalDate = LocalDate.now()): PeriodSel = when (period) {
    Period.DAY -> PeriodSel(period, today, today)
    Period.WEEK -> PeriodSel(period, today.minusDays(6), today)
    Period.MONTH, Period.CUSTOM -> PeriodSel(period, today.withDayOfMonth(1), today)
}
