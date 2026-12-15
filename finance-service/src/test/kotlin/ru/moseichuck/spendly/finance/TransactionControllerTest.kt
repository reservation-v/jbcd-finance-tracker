package ru.moseichuck.spendly.finance

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.web.client.TestRestTemplate
import org.springframework.http.HttpEntity
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.transaction.support.TransactionTemplate
import ru.moseichuck.spendly.finance.dto.RevisionResponse
import ru.moseichuck.spendly.finance.dto.TransactionPage
import ru.moseichuck.spendly.finance.dto.TransactionRequest
import ru.moseichuck.spendly.finance.dto.TransactionResponse
import ru.moseichuck.spendly.finance.entity.CategoryType
import ru.moseichuck.spendly.finance.repository.TransactionRepository
import ru.moseichuck.spendly.finance.service.TransactionService
import java.math.BigDecimal

class TransactionControllerTest @Autowired constructor(
    private val client: TestRestTemplate,
    private val repository: TransactionRepository,
    private val service: TransactionService,
    private val transactions: TransactionTemplate
) : BasePostgresTest() {

    private val url = "/api/transactions"
    private val request = TransactionRequest(1, BigDecimal("125.40"), "2026-12-01", "Молоко")

    @AfterEach
    fun cleanUp() = repository.deleteAll()

    @Test
    fun createsUpdatesAndDeletesTransaction() {
        val initial = revision()
        val created = create(request)
        assertThat(revision()).isEqualTo(initial + 1)
        val path = "$url/${created.id}"
        assertThat(created.category.name).isEqualTo("Продукты")
        assertThat(created.category.type).isEqualTo(CategoryType.EXPENSE)
        assertThat(created.amount).isEqualByComparingTo("125.40")
        assertThat(created.description).isEqualTo("Молоко")
        assertThat(client.getForObject(path, TransactionResponse::class.java)).isEqualTo(created)

        val income = TransactionRequest(8, BigDecimal("9999999999999.99"), "2027-01-01")
        val update = client.exchange(path, HttpMethod.PUT, HttpEntity(income), TransactionResponse::class.java)
        assertThat(update.statusCode).isEqualTo(HttpStatus.OK)
        assertThat(revision()).isEqualTo(initial + 2)
        val updated = requireNotNull(update.body)
        assertThat(updated.id).isEqualTo(created.id)
        assertThat(updated.category.type).isEqualTo(CategoryType.INCOME)
        assertThat(updated.amount).isEqualByComparingTo(income.amount)
        assertThat(updated.transactionDate).isEqualTo(income.transactionDate)
        assertThat(updated.description).isNull()
        assertThat(list("?to=2026-12-31").content).isEmpty()
        assertThat(list("?from=2027-01-01").content).containsExactly(updated)

        val delete = client.exchange(path, HttpMethod.DELETE, null, String::class.java)
        assertThat(delete.statusCode).isEqualTo(HttpStatus.NO_CONTENT)
        assertThat(revision()).isEqualTo(initial + 3)
        assertThat(client.getForEntity(path, String::class.java).statusCode).isEqualTo(HttpStatus.NOT_FOUND)
        assertThat(list().totalElements).isZero()
    }

    @Test
    fun rollsBackRevisionWithTransaction() {
        val initial = revision()
        transactions.executeWithoutResult { status ->
            service.create(request)
            assertThat(repository.getRevision()).isEqualTo(initial + 1)
            status.setRollbackOnly()
        }
        assertThat(revision()).isEqualTo(initial)
        assertThat(repository.count()).isZero()
    }

    @Test
    fun filtersByInclusiveDatesAndOrdersByDateThenIdDescending() {
        val last = create(request.copy(transactionDate = "2026-12-31"))
        create(request.copy(transactionDate = "2026-11-30"))
        val first = create(request)
        val laterOnLastDay = create(request.copy(transactionDate = "2026-12-31"))
        create(request.copy(transactionDate = "2027-01-01"))

        val query = "?from=2026-12-01&to=2026-12-31&size=2"
        val page = list("$query&page=0")
        assertThat(page.totalElements).isEqualTo(3)
        assertThat(page.totalPages).isEqualTo(2)
        assertThat(page.size).isEqualTo(2)
        assertThat(page.content).containsExactly(laterOnLastDay, last)
        assertThat(list("$query&page=1").content).containsExactly(first)
        assertThat(list("$query&page=2").content).isEmpty()
        assertThat(list("?from=2026-12-01&to=2026-12-01").content).containsExactly(first)
    }

    @Test
    fun acceptsOneKopeckAndMaximumDescriptionLength() {
        val created = create(request.copy(amount = BigDecimal("0.01"), description = "я".repeat(255)))
        assertThat(list().content).containsExactly(created)
    }

    @Test
    fun rejectsInvalidFields() {
        val data = mapOf("categoryId" to 1, "amount" to 1, "transactionDate" to "2026-12-01")
        val invalidRequests = listOf(
            data - "categoryId",
            data + ("categoryId" to 1.5),
            data + ("categoryId" to 0),
            data - "amount",
            data + ("amount" to 0),
            data + ("amount" to -1),
            data + ("amount" to 0.001),
            data + ("amount" to 10000000000000),
            data - "transactionDate",
            data + ("transactionDate" to "2026-02-29"),
            data + ("transactionDate" to "01.12.2026"),
            data + ("transactionDate" to "0000-01-01"),
            data + ("transactionDate" to "+10000-01-01"),
            data + ("transactionDate" to listOf(2026, 12, 1)),
            data + ("description" to "я".repeat(256)),
            data + ("description" to "Кофе\u0000")
        )
        for (invalidRequest in invalidRequests) {
            assertThat(client.postForEntity(url, invalidRequest, String::class.java).statusCode)
                .describedAs(invalidRequest.toString()).isEqualTo(HttpStatus.BAD_REQUEST)
        }
        assertThat(repository.count()).isZero()
    }

    @Test
    fun rejectsMissingRecordsAndPreservesOriginalOnInvalidUpdate() {
        val initial = revision()
        val missing = "$url/99999"
        assertThat(client.exchange(missing, HttpMethod.DELETE, null, String::class.java).statusCode)
            .isEqualTo(HttpStatus.NOT_FOUND)
        assertThat(client.exchange(missing, HttpMethod.PUT, HttpEntity(request), String::class.java).statusCode)
            .isEqualTo(HttpStatus.NOT_FOUND)

        val unknownCategory = request.copy(categoryId = 99999)
        assertThat(client.postForEntity(url, unknownCategory, String::class.java).statusCode)
            .isEqualTo(HttpStatus.NOT_FOUND)
        val created = create(request)
        val path = "$url/${created.id}"
        assertThat(client.exchange(path, HttpMethod.PUT, HttpEntity(unknownCategory), String::class.java).statusCode)
            .isEqualTo(HttpStatus.NOT_FOUND)
        val invalid = request.copy(amount = BigDecimal.ZERO)
        assertThat(client.exchange(path, HttpMethod.PUT, HttpEntity(invalid), String::class.java).statusCode)
            .isEqualTo(HttpStatus.BAD_REQUEST)
        assertThat(list().content).containsExactly(created)
        assertThat(revision()).isEqualTo(initial + 1)
    }

    @ParameterizedTest
    @ValueSource(strings = [
        "from=2026-12-02&to=2026-12-01", "to=2026-02-30", "from=0000-01-01",
        "page=-1", "page=2147483647", "size=0", "size=101"
    ])
    fun rejectsInvalidFilters(query: String) {
        assertThat(client.getForEntity("$url?$query", String::class.java).statusCode)
            .isEqualTo(HttpStatus.BAD_REQUEST)
    }

    private fun revision() = client.getForObject("/internal/revision", RevisionResponse::class.java).revision

    private fun create(data: TransactionRequest): TransactionResponse {
        val response = client.postForEntity(url, data, TransactionResponse::class.java)
        assertThat(response.statusCode).isEqualTo(HttpStatus.CREATED)
        return requireNotNull(response.body)
    }

    private fun list(query: String = "") = client.getForObject(url + query, TransactionPage::class.java)
}
