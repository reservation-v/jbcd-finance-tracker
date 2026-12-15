package ru.moseichuck.spendly.analytics

import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import io.micrometer.core.instrument.simple.SimpleMeterRegistry
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.mockito.BDDMockito.given
import org.mockito.Mockito.doThrow
import org.mockito.Mockito.mock
import org.springframework.data.redis.RedisConnectionFailureException
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.data.redis.core.ValueOperations
import ru.moseichuck.spendly.analytics.cache.ReportCache
import ru.moseichuck.spendly.analytics.dto.MonthlyTotals
import java.time.Duration
import java.time.YearMonth

class ReportCacheTest {

    private val values = mock<ValueOperations<String, String>>()
    private val redis = mock(StringRedisTemplate::class.java)
    private val mapper = jacksonObjectMapper().findAndRegisterModules()
    private val metrics = SimpleMeterRegistry()
    private val cache = ReportCache(redis, mapper, metrics)
    private val key = "monthly:2026-12:1"
    private val report = listOf(MonthlyTotals(YearMonth.of(2026, 12), 100.toBigDecimal(), 30.toBigDecimal()))

    @Test
    fun calculatesReportWhenRedisReadFails() {
        given(redis.opsForValue()).willReturn(values)
        given(values.get(key)).willThrow(RedisConnectionFailureException("Redis unavailable"))

        val result = cache.getOrCompute(key, MonthlyTotals::class.java) { report }

        assertThat(result).isEqualTo(report)
        assertThat(metrics.counter("spendly.cache.errors").count()).isEqualTo(1.0)
        assertThat(metrics.get("spendly.report.duration").tag("source", "calculation").timer().count()).isEqualTo(1)
        assertThat(metrics.get("spendly.report.duration").tag("source", "cache").timer().count()).isZero()
    }

    @Test
    fun returnsCalculatedReportWhenRedisWriteFails() {
        given(redis.opsForValue()).willReturn(values)
        doThrow(RedisConnectionFailureException("Redis unavailable"))
            .`when`(values).set(key, mapper.writeValueAsString(report), Duration.ofMinutes(10))

        val result = cache.getOrCompute(key, MonthlyTotals::class.java) { report }

        assertThat(result).isEqualTo(report)
        assertThat(metrics.counter("spendly.cache.errors").count()).isEqualTo(1.0)
    }
}
