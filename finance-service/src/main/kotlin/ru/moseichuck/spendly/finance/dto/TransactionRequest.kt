package ru.moseichuck.spendly.finance.dto

import jakarta.validation.constraints.Digits
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Positive
import java.math.BigDecimal

data class TransactionRequest(
    @field:Positive
    val categoryId: Long,
    @field:Positive
    @field:Digits(integer = 13, fraction = 2)
    val amount: BigDecimal,
    val transactionDate: String,
    @field:Pattern(regexp = """[^\x00]{0,255}""")
    val description: String? = null
)
