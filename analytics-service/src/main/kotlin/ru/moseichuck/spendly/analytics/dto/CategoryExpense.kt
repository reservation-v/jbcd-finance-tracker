package ru.moseichuck.spendly.analytics.dto

import java.math.BigDecimal

data class CategoryExpense(
    val category: Category,
    val amount: BigDecimal,
    val percentage: BigDecimal
)
