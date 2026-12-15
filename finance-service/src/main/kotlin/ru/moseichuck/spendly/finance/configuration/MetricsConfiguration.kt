package ru.moseichuck.spendly.finance.configuration

import io.micrometer.core.instrument.Gauge
import io.micrometer.core.instrument.MeterRegistry
import org.springframework.context.annotation.Configuration
import org.springframework.dao.DataAccessException
import org.springframework.jdbc.core.JdbcTemplate

@Configuration
class MetricsConfiguration(registry: MeterRegistry, jdbc: JdbcTemplate) {

    init {
        Gauge.builder("spendly.postgres.up", jdbc) {
            try {
                if (it.queryForObject("SELECT 1", Int::class.java) == 1) 1.0 else 0.0
            } catch (_: DataAccessException) {
                0.0
            }
        }.register(registry)
    }
}
