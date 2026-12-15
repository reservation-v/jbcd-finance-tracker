package ru.moseichuck.spendly.finance

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.http.client.ClientHttpRequestFactorySettings.Redirects
import org.springframework.boot.test.web.client.TestRestTemplate
import org.springframework.http.HttpStatus

class PagesControllerTest @Autowired constructor(private val client: TestRestTemplate) : BasePostgresTest() {

    @ParameterizedTest
    @CsvSource("/,Статистика", "/history,История операций", "/categories,Категории")
    fun servesPageWithCleanNavigation(path: String, title: String) {
        val response = client.getForEntity(path, String::class.java)

        assertThat(response.statusCode).isEqualTo(HttpStatus.OK)
        assertThat(response.body)
            .contains("<h1>$title</h1>", "<a class=\"brand\" href=\"/\"")
            .contains("href=\"/history\"", "href=\"/categories\"")
            .doesNotContain(".html\"")
    }

    @ParameterizedTest
    @CsvSource(
        "/index.html?month=2026-01,/?month=2026-01",
        "/history.html?from=2026-01-01&to=2026-01-31&page=2,/history?from=2026-01-01&to=2026-01-31&page=2",
        "/categories.html,/categories"
    )
    fun redirectsOldLinksAndKeepsQueryParameters(old: String, expected: String) {
        val response = client.withRedirects(Redirects.DONT_FOLLOW).getForEntity(old, String::class.java)

        assertThat(response.statusCode.is3xxRedirection).isTrue()
        assertThat(response.headers.location.toString()).endsWith(expected)
    }
}
