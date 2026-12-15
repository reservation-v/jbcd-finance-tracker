package ru.moseichuck.spendly.analytics.client

import io.github.resilience4j.circuitbreaker.CallNotPermittedException
import io.github.resilience4j.circuitbreaker.CircuitBreaker
import io.github.resilience4j.retry.Retry
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientException
import org.springframework.web.server.ResponseStatusException
import ru.moseichuck.spendly.analytics.dto.RevisionResponse
import ru.moseichuck.spendly.analytics.dto.Transaction
import ru.moseichuck.spendly.analytics.dto.TransactionPage
import java.time.LocalDate

@Component
class FinanceClient(
    builder: RestClient.Builder,
    @Value("\${finance.base-url}") baseUrl: String,
    private val retry: Retry,
    private val circuitBreaker: CircuitBreaker
) {

    private val client = builder.baseUrl(baseUrl).build()

    fun getRevision(): Long = get("/internal/revision", RevisionResponse::class.java).revision

    fun getTransactions(from: LocalDate, to: LocalDate): List<Transaction> {
        val transactions = mutableListOf<Transaction>()
        var page = 0
        do {
            val result = get("/internal/transactions?from=$from&to=$to&page=$page&size=100", TransactionPage::class.java)
            transactions.addAll(result.content)
            page++
        } while (page < result.totalPages)
        return transactions
    }

    private fun <T : Any> get(path: String, type: Class<T>): T {
        try {
            return circuitBreaker.executeSupplier {
                retry.executeSupplier {
                    client.get().uri(path).retrieve().body(type)
                        ?: throw RestClientException("Empty response from finance-service")
                }
            }
        } catch (exception: CallNotPermittedException) {
            throw ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "finance-service circuit is open", exception)
        } catch (exception: RestClientException) {
            throw ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "finance-service is unavailable", exception)
        }
    }
}
