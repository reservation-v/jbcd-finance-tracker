package ru.moseichuck.spendly.finance.service

import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import ru.moseichuck.spendly.finance.dto.SummaryResponse
import ru.moseichuck.spendly.finance.entity.CategoryType
import ru.moseichuck.spendly.finance.repository.TransactionRepository
import java.math.BigDecimal
import java.time.YearMonth

@Service
class SummaryService(private val repository: TransactionRepository) {

    @Transactional(readOnly = true)
    fun getSummary(month: YearMonth): SummaryResponse {
        if (month.year !in 1..9999) throw ResponseStatusException(HttpStatus.BAD_REQUEST)

        val totals = repository.getTotals(month.atDay(1), month.atEndOfMonth()).associateBy { it.type }
        val income = totals[CategoryType.INCOME]
        val expenses = totals[CategoryType.EXPENSE]
        return SummaryResponse(
            balance = (income?.total ?: BigDecimal.ZERO) - (expenses?.total ?: BigDecimal.ZERO),
            income = income?.monthly ?: BigDecimal.ZERO,
            expenses = expenses?.monthly ?: BigDecimal.ZERO
        )
    }
}
