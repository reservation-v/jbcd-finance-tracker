package ru.moseichuck.spendly.analytics.cache

import com.fasterxml.jackson.core.JsonProcessingException
import com.fasterxml.jackson.databind.ObjectMapper
import io.micrometer.core.instrument.MeterRegistry
import io.micrometer.core.instrument.Timer
import org.springframework.dao.DataAccessException
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.stereotype.Component
import java.time.Duration

@Component
class ReportCache(
    private val redis: StringRedisTemplate,
    private val mapper: ObjectMapper,
    registry: MeterRegistry
) {
    private val cached = registry.timer("spendly.report.duration", "source", "cache")
    private val calculated = registry.timer("spendly.report.duration", "source", "calculation")
    private val errors = registry.counter("spendly.cache.errors")

    fun <T : Any> getOrCompute(key: String, itemType: Class<T>, calculate: () -> List<T>): List<T> {
        val read = Timer.start()
        try {
            val json = redis.opsForValue().get(key)
            if (json != null) {
                val type = mapper.typeFactory.constructCollectionType(List::class.java, itemType)
                val report = mapper.readValue<List<T>?>(json, type)
                if (report != null) {
                    read.stop(cached)
                    return report
                }
                errors.increment()
            }
        } catch (_: DataAccessException) {
            errors.increment()
            return calculateReport(calculate)
        } catch (_: JsonProcessingException) {
            errors.increment()
        }

        val report = calculateReport(calculate)
        try {
            redis.opsForValue().set(key, mapper.writeValueAsString(report), Duration.ofMinutes(10))
        } catch (_: DataAccessException) {
            errors.increment()
        }
        return report
    }

    private fun <T> calculateReport(calculate: () -> T): T {
        val sample = Timer.start()
        return calculate().also { sample.stop(calculated) }
    }
}
