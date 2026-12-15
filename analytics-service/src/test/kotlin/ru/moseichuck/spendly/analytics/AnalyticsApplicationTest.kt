package ru.moseichuck.spendly.analytics

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.actuate.observability.AutoConfigureObservability
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.client.TestRestTemplate

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureObservability
class AnalyticsApplicationTest @Autowired constructor(private val client: TestRestTemplate) {

    @Test
    fun exposesHealthAndPrometheusMetrics() {
        val health = client.getForObject("/actuator/health", String::class.java)
        assertThat(health).contains("\"status\":\"UP\"")

        val metrics = client.getForObject("/actuator/prometheus", String::class.java)
        assertThat(metrics).contains("http_server_requests_seconds_count", "http_server_requests_seconds_sum")
        assertThat(metrics).contains("spendly_cache_requests_total", "result=\"hit\"", "result=\"miss\"", "spendly_cache_errors_total")
    }
}
