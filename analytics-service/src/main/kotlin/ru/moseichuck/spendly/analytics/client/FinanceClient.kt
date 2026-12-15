package ru.moseichuck.spendly.analytics.client

import org.springframework.beans.factory.annotation.Value
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientException
import org.springframework.web.server.ResponseStatusException
import ru.moseichuck.spendly.analytics.dto.Transaction
import ru.moseichuck.spendly.analytics.dto.TransactionPage
import java.time.LocalDate

@Component
class FinanceClient(builder: RestClient.Builder, @Value("\${finance.base-url}") baseUrl: String) {

    private val client = builder.baseUrl(baseUrl).build()

    fun getTransactions(from: LocalDate, to: LocalDate): List<Transaction> {
        val transactions = mutableListOf<Transaction>()
        var page = 0
        do {
            val result = getPage(from, to, page)
            transactions.addAll(result.content)
            page++
        } while (page < result.totalPages)
        return transactions
    }

    private fun getPage(from: LocalDate, to: LocalDate, page: Int): TransactionPage {
        try {
            return client.get()
                .uri("/api/transactions?from={from}&to={to}&page={page}&size=100", from, to, page)
                .retrieve()
                .body(TransactionPage::class.java)
                ?: throw ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE)
        } catch (exception: RestClientException) {
            throw ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "finance-service is unavailable", exception)
        }
    }
}
