package ru.moseichuck.spendly.finance

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.web.client.TestRestTemplate
import org.springframework.http.HttpStatus
import ru.moseichuck.spendly.finance.dto.SummaryResponse
import ru.moseichuck.spendly.finance.dto.TransactionRequest
import ru.moseichuck.spendly.finance.dto.TransactionResponse
import ru.moseichuck.spendly.finance.repository.TransactionRepository
import java.math.BigDecimal

class SummaryControllerTest @Autowired constructor(
    private val client: TestRestTemplate,
    private val repository: TransactionRepository
) : BasePostgresTest() {

    @AfterEach
    fun cleanUp() = repository.deleteAll()

    @Test
    fun returnsZerosWithoutTransactions() {
        checkSummary("2026-12", "0", "0", "0")
    }

    @Test
    fun separatesAllTimeBalanceFromMonthlyIncomeAndExpenses() {
        create(8, "1000.05", "2023-02-28")
        create(8, "100.10", "2024-02-01")
        create(9, "0.20", "2024-02-28")
        create(1, "10.11", "2024-02-29")
        create(2, "0.19", "2024-02-01")
        create(3, "250.07", "2024-03-01")

        checkSummary("2024-02", "839.98", "100.30", "10.30")
        checkSummary("2024-03", "839.98", "0", "250.07")
        checkSummary("2024-04", "839.98", "0", "0")
    }

    @Test
    fun recalculatesAfterMovingAndDeletingTransaction() {
        val id = create(1, "50.01", "2026-12-31")
        checkSummary("2026-12", "-50.01", "0", "50.01")

        client.put("/api/transactions/$id", TransactionRequest(8, BigDecimal("70.25"), "2027-01-01"))
        checkSummary("2026-12", "70.25", "0", "0")
        checkSummary("2027-01", "70.25", "70.25", "0")

        client.delete("/api/transactions/$id")
        checkSummary("2027-01", "0", "0", "0")
    }

    @ParameterizedTest
    @ValueSource(strings = ["", "?month=", "?month=2026-1", "?month=2026-13", "?month=2026-01-01", "?month=0000-01"])
    fun rejectsMissingOrInvalidMonth(query: String) {
        assertThat(client.getForEntity("/api/summary$query", String::class.java).statusCode)
            .isEqualTo(HttpStatus.BAD_REQUEST)
    }

    private fun create(categoryId: Long, amount: String, date: String): Long {
        val request = TransactionRequest(categoryId, BigDecimal(amount), date)
        val response = client.postForEntity("/api/transactions", request, TransactionResponse::class.java)
        assertThat(response.statusCode).isEqualTo(HttpStatus.CREATED)
        return requireNotNull(response.body).id
    }

    private fun checkSummary(month: String, balance: String, income: String, expenses: String) {
        val summary = client.getForObject("/api/summary?month=$month", SummaryResponse::class.java)
        assertThat(summary.balance).isEqualByComparingTo(balance)
        assertThat(summary.income).isEqualByComparingTo(income)
        assertThat(summary.expenses).isEqualByComparingTo(expenses)
    }
}
