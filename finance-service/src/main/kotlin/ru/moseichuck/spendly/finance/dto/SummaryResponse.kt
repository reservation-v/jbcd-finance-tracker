package ru.moseichuck.spendly.finance.dto

import java.math.BigDecimal

data class SummaryResponse(
    val balance: BigDecimal,
    val income: BigDecimal,
    val expenses: BigDecimal
)
