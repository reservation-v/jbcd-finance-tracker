package ru.moseichuck.spendly.analytics.dto

import java.math.BigDecimal
import java.time.LocalDate

data class Transaction(
    val category: Category,
    val amount: BigDecimal,
    val transactionDate: LocalDate
)
