package ru.moseichuck.spendly.finance.dto

import java.math.BigDecimal
import java.time.LocalDate

data class TransactionResponse(
    val id: Long,
    val category: CategoryResponse,
    val amount: BigDecimal,
    val transactionDate: LocalDate,
    val description: String?
)
