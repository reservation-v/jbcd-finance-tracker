package ru.moseichuck.spendly.analytics.service

import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.web.server.ResponseStatusException
import ru.moseichuck.spendly.analytics.client.FinanceClient
import ru.moseichuck.spendly.analytics.dto.CategoryExpense
import ru.moseichuck.spendly.analytics.dto.CategoryType
import ru.moseichuck.spendly.analytics.dto.MonthlyTotals
import ru.moseichuck.spendly.analytics.dto.Transaction
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.YearMonth

@Service
class AnalyticsService(private val financeClient: FinanceClient) {

    fun getCategoryExpenses(month: YearMonth): List<CategoryExpense> {
        validateMonth(month)
        val expenses = financeClient.getTransactions(month.atDay(1), month.atEndOfMonth())
            .filter { it.category.type == CategoryType.EXPENSE }
            .groupBy { it.category }
            .mapValues { (_, entries) -> entries.sumOf { it.amount } }

        val total = expenses.values.sumOf { it }
        return expenses.map { (category, amount) ->
            val percentage = amount.multiply(BigDecimal(100)).divide(total, 2, RoundingMode.HALF_UP)
            CategoryExpense(category, amount, percentage)
        }.sortedByDescending { it.amount }
    }

    fun getMonthlyTotals(month: YearMonth): List<MonthlyTotals> {
        validateMonth(month)
        val firstMonth = month.minusMonths(5)
        val firstDay = maxOf(firstMonth.atDay(1), LocalDate.of(1, 1, 1))
        val byMonth = financeClient.getTransactions(firstDay, month.atEndOfMonth())
            .groupBy { YearMonth.from(it.transactionDate) }
        return List(6) { index ->
            val current = firstMonth.plusMonths(index.toLong())
            val entries = byMonth[current].orEmpty()
            MonthlyTotals(
                month = current,
                income = entries.filter { it.category.type == CategoryType.INCOME }.sumOf { it.amount },
                expenses = entries.filter { it.category.type == CategoryType.EXPENSE }.sumOf { it.amount }
            )
        }
    }

    private fun validateMonth(month: YearMonth) {
        if (month.year !in 1..9999) throw ResponseStatusException(HttpStatus.BAD_REQUEST)
    }
}
