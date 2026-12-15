package ru.moseichuck.spendly.analytics.cache

import com.fasterxml.jackson.core.JsonProcessingException
import com.fasterxml.jackson.databind.ObjectMapper
import io.micrometer.core.instrument.MeterRegistry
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
    private val hits = registry.counter("spendly.cache.requests", "result", "hit")
    private val misses = registry.counter("spendly.cache.requests", "result", "miss")
    private val errors = registry.counter("spendly.cache.errors")

    fun <T : Any> getOrCompute(key: String, itemType: Class<T>, calculate: () -> List<T>): List<T> {
        try {
            val json = redis.opsForValue().get(key)
            if (json != null) {
                val type = mapper.typeFactory.constructCollectionType(List::class.java, itemType)
                val report = mapper.readValue<List<T>?>(json, type)
                if (report != null) {
                    hits.increment()
                    return report
                }
                errors.increment()
            }
        } catch (_: DataAccessException) {
            errors.increment()
            return calculate()
        } catch (_: JsonProcessingException) {
            errors.increment()
        }

        misses.increment()
        val report = calculate()
        try {
            redis.opsForValue().set(key, mapper.writeValueAsString(report), Duration.ofMinutes(10))
        } catch (_: DataAccessException) {
            errors.increment()
        }
        return report
    }
}
