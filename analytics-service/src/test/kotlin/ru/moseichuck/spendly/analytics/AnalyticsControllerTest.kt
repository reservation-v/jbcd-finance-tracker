package ru.moseichuck.spendly.analytics

import com.fasterxml.jackson.databind.ObjectMapper
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.client.AutoConfigureMockRestServiceServer
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.MediaType
import org.springframework.test.web.client.MockRestServiceServer
import org.springframework.test.web.client.match.MockRestRequestMatchers.method
import org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo
import org.springframework.test.web.client.response.MockRestResponseCreators.withServerError
import org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import ru.moseichuck.spendly.analytics.dto.Category
import ru.moseichuck.spendly.analytics.dto.CategoryType
import ru.moseichuck.spendly.analytics.dto.Transaction
import ru.moseichuck.spendly.analytics.dto.TransactionPage
import java.math.BigDecimal
import java.time.LocalDate

@SpringBootTest(properties = ["finance.base-url=http://finance-service:8080"])
@AutoConfigureMockMvc
@AutoConfigureMockRestServiceServer
class AnalyticsControllerTest @Autowired constructor(
    private val mvc: MockMvc,
    private val finance: MockRestServiceServer,
    private val mapper: ObjectMapper
) {

    private val food = Category(1, "Продукты", CategoryType.EXPENSE, "#23A885")
    private val transport = Category(2, "Транспорт", CategoryType.EXPENSE, "#437CE5")
    private val salary = Category(8, "Зарплата", CategoryType.INCOME, "#23A885")

    @AfterEach
    fun verifyRequests() {
        finance.verify()
        finance.reset()
    }

    @Test
    fun groupsExpensesAcrossPagesAndExcludesIncome() {
        val first = listOf(
            transaction(food, "0.10", "2024-02-29"),
            transaction(salary, "500.00", "2024-02-20"),
            transaction(transport, "0.25", "2024-02-10")
        )
        val second = listOf(transaction(food, "0.35", "2024-02-01"))
        expectPage("2024-02-01", "2024-02-29", first, 0, 2)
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
    fun returnsEmptyListWhenOnlyIncomeExists() {
        expectPage("2026-07-01", "2026-07-31", listOf(transaction(salary, "150", "2026-07-12")))

        mvc.get("/api/analytics/categories?month=2026-07").andExpect {
            status { isOk() }
            content { json("[]") }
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
        expectPage("2026-12-01", "2026-12-31", listOf(transaction(food, "5", "2026-12-31")), 0, 2)
        finance.expect(requestTo(pageUrl("2026-12-01", "2026-12-31", 1))).andRespond(withServerError())

        mvc.get("/api/analytics/categories?month=2026-12").andExpect { status { isServiceUnavailable() } }
    }

    private fun transaction(category: Category, amount: String, date: String) =
        Transaction(category, BigDecimal(amount), LocalDate.parse(date))

    private fun pageUrl(from: String, to: String, number: Int) =
        "http://finance-service:8080/api/transactions?from=$from&to=$to&page=$number&size=100"

    private fun expectPage(
        from: String, to: String, entries: List<Transaction>, number: Int = 0, totalPages: Int = 1
    ) {
        val body = mapper.writeValueAsString(TransactionPage(entries, totalPages))
        finance.expect(requestTo(pageUrl(from, to, number)))
            .andExpect(method(HttpMethod.GET))
            .andRespond(withSuccess(body, MediaType.APPLICATION_JSON))
    }
}
