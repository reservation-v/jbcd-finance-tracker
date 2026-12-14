package ru.moseichuck.spendly.finance

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.client.TestRestTemplate
import org.springframework.boot.testcontainers.service.connection.ServiceConnection
import org.springframework.http.HttpStatus
import org.testcontainers.containers.PostgreSQLContainer
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import ru.moseichuck.spendly.finance.dto.CategoryResponse
import ru.moseichuck.spendly.finance.entity.CategoryType

@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class FinanceApplicationTest @Autowired constructor(private val client: TestRestTemplate) {

    companion object {
        @Container
        @ServiceConnection
        @JvmField
        val postgres = PostgreSQLContainer<Nothing>("postgres:18-alpine")
    }

    private val url = "/api/categories"

    @Test
    fun listsInitialCategories() {
        val categories = client.getForObject(url, Array<CategoryResponse>::class.java)

        assertThat(categories).anyMatch { it.name == "Продукты" && it.type == CategoryType.EXPENSE }
        assertThat(categories).anyMatch { it.name == "Зарплата" && it.type == CategoryType.INCOME }
    }

    @Test
    fun createsCategoryAndTrimsName() {
        val request = mapOf("name" to "  Книги  ", "type" to "EXPENSE", "color" to "#0aBC12")
        val response = client.postForEntity(url, request, CategoryResponse::class.java)

        assertThat(response.statusCode).isEqualTo(HttpStatus.CREATED)
        val category = requireNotNull(response.body)
        assertThat(category.id).isPositive()
        assertThat(category.name).isEqualTo("Книги")
        assertThat(category.type).isEqualTo(CategoryType.EXPENSE)
        assertThat(category.color).isEqualTo("#0aBC12")
        assertThat(client.getForObject(url, Array<CategoryResponse>::class.java)).contains(category)
    }

    @Test
    fun rejectsDuplicatesOnlyWithinOneType() {
        val request = mapOf("name" to "  пРоДуКтЫ ", "type" to "EXPENSE", "color" to "#123456")
        val duplicate = client.postForEntity(url, request, String::class.java)
        assertThat(duplicate.statusCode).isEqualTo(HttpStatus.CONFLICT)

        val income = client.postForEntity(url, request + ("type" to "INCOME"), CategoryResponse::class.java)
        assertThat(income.statusCode).isEqualTo(HttpStatus.CREATED)
    }

    @ParameterizedTest
    @ValueSource(strings = ["", "   ", "Имя\u0000", "123456789012345678901234567890123456789012345678901"])
    fun rejectsInvalidName(name: String) {
        val request = mapOf("name" to name, "type" to "INCOME", "color" to "#123456")
        assertThat(client.postForEntity(url, request, String::class.java).statusCode)
            .isEqualTo(HttpStatus.BAD_REQUEST)
    }

    @Test
    fun rejectsInvalidFields() {
        val request = mapOf("name" to "Спорт", "type" to "EXPENSE", "color" to "#123456")
        val invalidRequests = listOf(
            request + ("name" to 123),
            request + ("name" to true),
            request - "name",
            request + ("color" to "#12345Z"),
            request + ("color" to "123456"),
            request - "color",
            request + ("type" to "OTHER"),
            request + ("type" to 0),
            request - "type"
        )
        for (invalidRequest in invalidRequests) {
            assertThat(client.postForEntity(url, invalidRequest, String::class.java).statusCode)
                .isEqualTo(HttpStatus.BAD_REQUEST)
        }
    }
}
