package ru.moseichuck.spendly.finance.repository

import ru.moseichuck.spendly.finance.entity.CategoryType
import java.math.BigDecimal

interface TransactionTotals {
    val type: CategoryType
    val total: BigDecimal
    val monthly: BigDecimal
}
