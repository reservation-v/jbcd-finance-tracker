package ru.moseichuck.spendly.analytics.dto

import java.math.BigDecimal
import java.time.YearMonth

data class MonthlyTotals(
    val month: YearMonth,
    val income: BigDecimal,
    val expenses: BigDecimal
)
