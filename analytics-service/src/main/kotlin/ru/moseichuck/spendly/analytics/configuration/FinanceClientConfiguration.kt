package ru.moseichuck.spendly.analytics.configuration

import io.github.resilience4j.circuitbreaker.CircuitBreaker
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig
import io.github.resilience4j.retry.Retry
import io.github.resilience4j.retry.RetryConfig
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.HttpServerErrorException
import org.springframework.web.client.ResourceAccessException
import java.io.EOFException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.http.HttpTimeoutException
import java.time.Duration

@Configuration
class FinanceClientConfiguration {

    @Bean
    fun financeRetry(): Retry {
        val config = RetryConfig.custom<Any>()
            .maxAttempts(3)
            .waitDuration(Duration.ofMillis(100))
            .retryOnException(::isTemporary)
            .build()
        return Retry.of("finance", config)
    }

    @Bean
    fun financeCircuitBreaker(): CircuitBreaker {
        val config = CircuitBreakerConfig.custom()
            .slidingWindowSize(4)
            .minimumNumberOfCalls(4)
            .failureRateThreshold(50f)
            .waitDurationInOpenState(Duration.ofSeconds(5))
            .permittedNumberOfCallsInHalfOpenState(1)
            .ignoreExceptions(HttpClientErrorException::class.java)
            .build()
        return CircuitBreaker.of("finance", config)
    }

    private fun isTemporary(error: Throwable): Boolean {
        if (error is HttpServerErrorException) return true
        if (error !is ResourceAccessException) return false
        return when (error.cause) {
            is SocketException, is SocketTimeoutException, is HttpTimeoutException, is EOFException -> true
            else -> false
        }
    }
}
