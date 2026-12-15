package ru.moseichuck.spendly.analytics

import com.fasterxml.jackson.databind.ObjectMapper
import io.github.resilience4j.circuitbreaker.CircuitBreaker
import io.micrometer.core.instrument.MeterRegistry
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.client.AutoConfigureMockRestServiceServer
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.testcontainers.service.connection.ServiceConnection
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.MediaType
import org.springframework.test.web.client.ExpectedCount.times
import org.springframework.test.web.client.MockRestServiceServer
import org.springframework.test.web.client.match.MockRestRequestMatchers.method
import org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo
import org.springframework.test.web.client.response.MockRestResponseCreators.withServerError
import org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.testcontainers.containers.GenericContainer
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import ru.moseichuck.spendly.analytics.dto.Category
import ru.moseichuck.spendly.analytics.dto.CategoryType
import ru.moseichuck.spendly.analytics.dto.Transaction
import ru.moseichuck.spendly.analytics.dto.TransactionPage
import java.math.BigDecimal
import java.time.LocalDate

@Testcontainers
@SpringBootTest(properties = ["finance.base-url=http://finance-service:8080"])
@AutoConfigureMockMvc
@AutoConfigureMockRestServiceServer
class AnalyticsControllerTest @Autowired constructor(
    private val mvc: MockMvc,
    private val finance: MockRestServiceServer,
    private val mapper: ObjectMapper,
    private val redis: StringRedisTemplate,
    private val circuitBreaker: CircuitBreaker,
    private val metrics: MeterRegistry
) {

    companion object {
        @Container
        @ServiceConnection(name = "redis")
        @JvmField
        val redisContainer = GenericContainer<Nothing>("redis:8.6.0").apply { addExposedPort(6379) }
    }

    private val food = Category(1, "Продукты", CategoryType.EXPENSE, "#23A885")
    private val transport = Category(2, "Транспорт", CategoryType.EXPENSE, "#437CE5")
    private val salary = Category(8, "Зарплата", CategoryType.INCOME, "#23A885")

    @AfterEach
    fun cleanUp() {
        circuitBreaker.reset()
        finance.verify()
        finance.reset()
        redis.delete(redis.keys("*"))
    }

    @Test
    fun groupsExpensesAcrossPagesAndRetriesOnlyTheFailedPage() {
        val first = listOf(
            transaction(food, "0.10", "2024-02-29"),
            transaction(salary, "500.00", "2024-02-20"),
            transaction(transport, "0.25", "2024-02-10")
        )
        val second = listOf(transaction(food, "0.35", "2024-02-01"))
        expectRevision()
        expectPage("2024-02-01", "2024-02-29", first, 0, 2)
        finance.expect(requestTo(pageUrl("2024-02-01", "2024-02-29", 1))).andRespond(withServerError())
        expectPage("2024-02-01", "2024-02-29", second, 1, 2)

        mvc.get("/api/analytics/categories?month=2024-02").andExpect {
            status { isOk() }
            jsonPath("$.length()") { value(2) }
            jsonPath("$[0].category.name") { value("Продукты") }
            jsonPath("$[0].category.color") { value("#23A885") }
            jsonPath("$[0].amount") { value(0.45) }
            jsonPath("$[0].percentage") { value(64.29) }
            jsonPath("$[1].category.id") { value(2) }
            jsonPath("$[1].percentage") { value(35.71) }
        }
    }

    @Test
    fun cachesEmptyListWhenOnlyIncomeExists() {
        expectRevision()
        expectPage("2026-07-01", "2026-07-31", listOf(transaction(salary, "150", "2026-07-12")))
        expectRevision()

        repeat(2) {
            mvc.get("/api/analytics/categories?month=2026-07").andExpect {
                status { isOk() }
                content { json("[]") }
            }
        }
    }

    @Test
    fun sumsSixMonthsAcrossYearBoundaryAndFillsGaps() {
        val first = listOf(
            transaction(transport, "2.15", "2027-01-31"),
            transaction(food, "0.15", "2027-01-01")
        )
        val second = listOf(
            transaction(salary, "70.50", "2027-01-01"),
            transaction(salary, "90.20", "2026-08-01")
        )
        expectRevision()
        expectPage("2026-08-01", "2027-01-31", first, 0, 2)
        expectPage("2026-08-01", "2027-01-31", second, 1, 2)

        mvc.get("/api/analytics/monthly?month=2027-01").andExpect {
            status { isOk() }
            jsonPath("$.length()") { value(6) }
            jsonPath("$[0].month") { value("2026-08") }
            jsonPath("$[0].income") { value(90.20) }
            jsonPath("$[4].month") { value("2026-12") }
            jsonPath("$[4].income") { value(0) }
            jsonPath("$[4].expenses") { value(0) }
            jsonPath("$[5].month") { value("2027-01") }
            jsonPath("$[5].income") { value(70.50) }
            jsonPath("$[5].expenses") { value(2.30) }
        }
    }

    @Test
    fun returnsSixZeroMonthsForEmptyPeriod() {
        expectRevision()
        expectPage("2026-01-01", "2026-06-30", emptyList(), totalPages = 0)

        mvc.get("/api/analytics/monthly?month=2026-06").andExpect {
            status { isOk() }
            jsonPath("$.length()") { value(6) }
            for (index in 0..5) {
                jsonPath("$[$index].month") { value("2026-0${index + 1}") }
                jsonPath("$[$index].income") { value(0) }
                jsonPath("$[$index].expenses") { value(0) }
            }
        }
    }

    @ParameterizedTest
    @ValueSource(strings = [
        "", "?month=0000-01", "?month=2026-13", "?month=2026-1", "?month=2026-01-01", "?month=-999999999-01"
    ])
    fun rejectsInvalidMonthBeforeCallingFinance(query: String) {
        for (report in listOf("categories", "monthly")) {
            mvc.get("/api/analytics/$report$query").andExpect { status { isBadRequest() } }
        }
    }

    @ParameterizedTest
    @ValueSource(strings = ["http://localhost:8080", "http://127.0.0.1:8080"])
    fun allowsRequestsFromSpendly(origin: String) {
        expectRevision()
        expectPage("2026-12-01", "2026-12-31", emptyList(), totalPages = 0)

        mvc.get("/api/analytics/categories?month=2026-12") {
            header(HttpHeaders.ORIGIN, origin)
        }.andExpect {
            status { isOk() }
            header { string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, origin) }
        }
    }

    @Test
    fun rejectsOtherOrigins() {
        mvc.get("/api/analytics/monthly?month=2026-12") {
            header(HttpHeaders.ORIGIN, "http://localhost:3000")
        }.andExpect {
            status { isForbidden() }
            header { doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN) }
        }
    }

    @Test
    fun doesNotReturnPartialReportWhenSecondPageFails() {
        expectRevision()
        expectPage("2026-12-01", "2026-12-31", listOf(transaction(food, "5", "2026-12-31")), 0, 2)
        finance.expect(times(3), requestTo(pageUrl("2026-12-01", "2026-12-31", 1))).andRespond(withServerError())

        mvc.get("/api/analytics/categories?month=2026-12").andExpect { status { isServiceUnavailable() } }
        assertThat(redis.hasKey("categories:2026-12:1")).isFalse()
    }

    @Test
    fun tracksRetriesAndRejectedCallsWhenFinanceIsUnavailable() {
        val retries = metrics.get("spendly.finance.retries").counter()
        val rejected = metrics.get("spendly.finance.rejected").counter()
        val state = metrics.get("spendly.finance.circuit.state").gauge()
        val initialRetries = retries.count()
        val initialRejected = rejected.count()
        finance.expect(times(12), requestTo("http://finance-service:8080/internal/revision")).andRespond(withServerError())

        repeat(5) {
            mvc.get("/api/analytics/monthly?month=2026-12").andExpect { status { isServiceUnavailable() } }
        }

        assertThat(retries.count() - initialRetries).isEqualTo(8.0)
        assertThat(rejected.count() - initialRejected).isEqualTo(1.0)
        assertThat(state.value()).isEqualTo(1.0)
        circuitBreaker.transitionToHalfOpenState()
        assertThat(state.value()).isEqualTo(2.0)
    }

    @Test
    fun cachesExpensesForTenMinutesAndChecksRevisionOnEveryRequest() {
        assertThat(metrics.get("spendly.redis.up").gauge().value()).isEqualTo(1.0)
        val cached = metrics.get("spendly.report.duration").tag("source", "cache").timer()
        val calculated = metrics.get("spendly.report.duration").tag("source", "calculation").timer()
        val initialCached = cached.count()
        val initialCalculated = calculated.count()
        expectRevision(7)
        expectPage("2026-12-01", "2026-12-31", listOf(transaction(food, "25.40", "2026-12-31")))
        expectRevision(7)
        finance.expect(times(3), requestTo("http://finance-service:8080/internal/revision")).andRespond(withServerError())

        val url = "/api/analytics/categories?month=2026-12"
        repeat(2) {
            mvc.get(url).andExpect {
                status { isOk() }
                jsonPath("$[0].category.name") { value("Продукты") }
                jsonPath("$[0].amount") { value(25.40) }
            }
        }
        assertThat(redis.getExpire("categories:2026-12:7")).isBetween(590L, 600L)
        mvc.get(url).andExpect { status { isServiceUnavailable() } }
        assertThat(cached.count()).isEqualTo(initialCached + 1)
        assertThat(calculated.count()).isEqualTo(initialCalculated + 1)
    }

    @Test
    fun refreshesMonthlyTotalsAfterMovingAndDeletingAnExpense() {
        val expense = transaction(food, "125", "2026-12-31")
        val moved = expense.copy(transactionDate = LocalDate.of(2027, 1, 1))
        expectRevision(1)
        expectPage("2026-08-01", "2027-01-31", listOf(expense))
        expectRevision(1)
        expectRevision(2)
        expectPage("2026-08-01", "2027-01-31", listOf(moved))
        expectRevision(2)
        expectRevision(3)
        expectPage("2026-08-01", "2027-01-31", emptyList(), totalPages = 0)

        repeat(2) { checkMonthlyExpenses(december = 125, january = 0) }
        repeat(2) { checkMonthlyExpenses(december = 0, january = 125) }
        checkMonthlyExpenses(december = 0, january = 0)
    }

    @ParameterizedTest
    @ValueSource(strings = ["invalid json", "null"])
    fun replacesUnreadableCachedReport(value: String) {
        val key = "categories:2026-12:1"
        redis.opsForValue().set(key, value)
        expectRevision()
        expectPage("2026-12-01", "2026-12-31", emptyList(), totalPages = 0)

        mvc.get("/api/analytics/categories?month=2026-12").andExpect {
            status { isOk() }
            content { json("[]") }
        }
        assertThat(redis.opsForValue().get(key)).isEqualTo("[]")
    }

    private fun checkMonthlyExpenses(december: Int, january: Int) {
        mvc.get("/api/analytics/monthly?month=2027-01").andExpect {
            status { isOk() }
            jsonPath("$[4].expenses") { value(december) }
            jsonPath("$[5].expenses") { value(january) }
        }
    }

    private fun expectRevision(revision: Long = 1) {
        finance.expect(requestTo("http://finance-service:8080/internal/revision"))
            .andExpect(method(HttpMethod.GET))
            .andRespond(withSuccess("""{"revision":$revision}""", MediaType.APPLICATION_JSON))
    }

    private fun transaction(category: Category, amount: String, date: String) =
        Transaction(category, BigDecimal(amount), LocalDate.parse(date))

    private fun pageUrl(from: String, to: String, number: Int) =
        "http://finance-service:8080/internal/transactions?from=$from&to=$to&page=$number&size=100"

    private fun expectPage(
        from: String, to: String, entries: List<Transaction>, number: Int = 0, totalPages: Int = 1
    ) {
        val body = mapper.writeValueAsString(TransactionPage(entries, totalPages))
        finance.expect(requestTo(pageUrl(from, to, number)))
            .andExpect(method(HttpMethod.GET))
            .andRespond(withSuccess(body, MediaType.APPLICATION_JSON))
    }
}
