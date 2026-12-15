package ru.moseichuck.spendly.analytics

import io.github.resilience4j.circuitbreaker.CircuitBreaker
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.client.RestClientTest
import org.springframework.context.annotation.Import
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.test.web.client.ExpectedCount.times
import org.springframework.test.web.client.MockRestServiceServer
import org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo
import org.springframework.test.web.client.response.MockRestResponseCreators.withBadRequest
import org.springframework.test.web.client.response.MockRestResponseCreators.withException
import org.springframework.test.web.client.response.MockRestResponseCreators.withServerError
import org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess
import org.springframework.web.server.ResponseStatusException
import ru.moseichuck.spendly.analytics.client.FinanceClient
import ru.moseichuck.spendly.analytics.configuration.FinanceClientConfiguration
import java.net.SocketTimeoutException
import javax.net.ssl.SSLHandshakeException

@RestClientTest(FinanceClient::class, properties = ["finance.base-url=http://finance-service:8080"])
@Import(FinanceClientConfiguration::class)
class FinanceClientTest @Autowired constructor(
    private val client: FinanceClient,
    private val server: MockRestServiceServer,
    private val circuitBreaker: CircuitBreaker
) {

    private val revision = requestTo("http://finance-service:8080/internal/revision")

    @AfterEach
    fun cleanUp() {
        circuitBreaker.reset()
        server.verify()
    }

    @Test
    fun retriesTimeoutAndServerErrorBeforeReturningRevision() {
        server.expect(revision).andRespond(withException(SocketTimeoutException()))
        server.expect(revision).andRespond(withServerError())
        server.expect(revision).andRespond(withSuccess("""{"revision":7}""", MediaType.APPLICATION_JSON))

        assertThat(client.getRevision()).isEqualTo(7)
    }

    @Test
    fun doesNotRetryClientErrorsOrOpenCircuitForThem() {
        server.expect(times(4), revision).andRespond(withBadRequest())
        server.expect(revision).andRespond(withSuccess("""{"revision":8}""", MediaType.APPLICATION_JSON))

        repeat(4) { expectUnavailable() }
        assertThat(client.getRevision()).isEqualTo(8)
    }

    @Test
    fun doesNotRetryCertificateErrors() {
        server.expect(revision).andRespond(withException(SSLHandshakeException("Invalid certificate")))
        expectUnavailable()
    }

    @ParameterizedTest
    @ValueSource(strings = ["", "bad json", "{}", """{"revision":null}"""])
    fun doesNotRetryInvalidResponses(body: String) {
        server.expect(revision).andRespond(withSuccess(body, MediaType.APPLICATION_JSON))
        expectUnavailable()
    }

    @Test
    fun stopsCallingFinanceAfterFourFailuresAndRecoversAfterSuccessfulProbe() {
        server.expect(times(12), revision).andRespond(withServerError())
        server.expect(revision).andRespond(withSuccess("""{"revision":9}""", MediaType.APPLICATION_JSON))

        repeat(5) { expectUnavailable() }
        assertThat(circuitBreaker.state).isEqualTo(CircuitBreaker.State.OPEN)
        circuitBreaker.transitionToHalfOpenState()
        assertThat(client.getRevision()).isEqualTo(9)
        assertThat(circuitBreaker.state).isEqualTo(CircuitBreaker.State.CLOSED)
    }

    private fun expectUnavailable() {
        val error = assertThrows<ResponseStatusException> { client.getRevision() }
        assertThat(error.statusCode).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE)
    }
}
