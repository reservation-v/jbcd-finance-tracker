package ru.moseichuck.spendly.analytics

import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AnalyticsApplicationTest {
    @Test
    fun startsHttpServer(@LocalServerPort port: Int) {
        assertTrue(port > 0)
    }
}
