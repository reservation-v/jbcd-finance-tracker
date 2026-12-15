package ru.moseichuck.spendly.analytics.configuration

import io.github.resilience4j.circuitbreaker.CircuitBreaker
import io.github.resilience4j.retry.Retry
import io.micrometer.core.instrument.Gauge
import io.micrometer.core.instrument.MeterRegistry
import org.springframework.context.annotation.Configuration
import org.springframework.dao.DataAccessException
import org.springframework.data.redis.core.RedisCallback
import org.springframework.data.redis.core.StringRedisTemplate

@Configuration
class MetricsConfiguration(
    registry: MeterRegistry,
    redis: StringRedisTemplate,
    retry: Retry,
    circuitBreaker: CircuitBreaker
) {

    init {
        Gauge.builder("spendly.redis.up", redis) {
            try {
                val response = it.execute(RedisCallback { connection -> connection.ping() })
                if (response == "PONG") 1.0 else 0.0
            } catch (_: DataAccessException) {
                0.0
            }
        }.register(registry)

        Gauge.builder("spendly.finance.circuit.state", circuitBreaker) { it.state.order.toDouble() }
            .register(registry)
        val retries = registry.counter("spendly.finance.retries")
        val rejected = registry.counter("spendly.finance.rejected")
        retry.eventPublisher.onRetry { retries.increment() }
        circuitBreaker.eventPublisher.onCallNotPermitted { rejected.increment() }
    }
}
