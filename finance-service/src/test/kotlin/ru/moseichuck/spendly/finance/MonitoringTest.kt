package ru.moseichuck.spendly.finance

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.actuate.observability.AutoConfigureObservability
import org.springframework.boot.test.web.client.TestRestTemplate

@AutoConfigureObservability
class MonitoringTest @Autowired constructor(private val client: TestRestTemplate) : BasePostgresTest() {

    @Test
    fun exposesHealthAndCountsSuccessfulAndFailedRequests() {
        val health = client.getForObject("/actuator/health", String::class.java)
        assertThat(health).contains("\"status\":\"UP\"")

        client.getForObject("/api/summary?month=2026-12", String::class.java)
        client.getForObject("/api/summary?month=2026-13", String::class.java)

        val metrics = client.getForObject("/actuator/prometheus", String::class.java)
        val counters = metrics.lines().filter {
            it.startsWith("http_server_requests_seconds_count") && it.contains("uri=\"/api/summary\"")
        }
        assertThat(metrics).contains("http_server_requests_seconds_sum")
        assertThat(counters).anyMatch { it.contains("status=\"200\"") }
        assertThat(counters).anyMatch { it.contains("status=\"400\"") }
    }
}
