package com.tab5a.backend.analytics

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.jdbc.JdbcTest
import org.springframework.context.annotation.Import
import org.springframework.jdbc.core.JdbcTemplate
import java.sql.Timestamp
import java.time.Instant

@JdbcTest(properties = ["spring.flyway.enabled=false"])
@Import(OrderTimingAnalyticsRepository::class)
class OrderTimingAnalyticsRepositoryTest {
    @Autowired private lateinit var jdbc: JdbcTemplate
    @Autowired private lateinit var repository: OrderTimingAnalyticsRepository

    @BeforeEach
    fun schema() {
        jdbc.execute("CREATE TABLE orders (id BIGINT PRIMARY KEY, vendor_id BIGINT, fulfillment_type VARCHAR(24))")
        jdbc.execute("CREATE TABLE order_status_history (id BIGINT PRIMARY KEY, order_id BIGINT, to_status VARCHAR(20), changed_at TIMESTAMP)")
        jdbc.update("INSERT INTO orders VALUES (1, 10, 'DELIVERY')")
        jdbc.update("INSERT INTO orders VALUES (2, 11, 'PICKUP')")
        jdbc.update("INSERT INTO order_status_history VALUES (1, 1, 'PREPARING', ?)", Timestamp.from(Instant.parse("2026-12-10T10:00:00Z")))
        jdbc.update("INSERT INTO order_status_history VALUES (2, 1, 'READY', ?)", Timestamp.from(Instant.parse("2026-12-10T10:10:00Z")))
        jdbc.update("INSERT INTO order_status_history VALUES (3, 2, 'READY', ?)", Timestamp.from(Instant.parse("2026-12-10T10:15:00Z")))
        jdbc.update("INSERT INTO order_status_history VALUES (4, 1, 'DELIVERED', ?)", Timestamp.from(Instant.parse("2026-12-20T10:00:00Z")))
    }

    @Test
    fun `status timing query is vendor scoped and bounded by selected end`() {
        val events = repository.findStatusEvents(
            10L, Timestamp.from(Instant.parse("2026-12-10T00:00:00Z")),
            Timestamp.from(Instant.parse("2026-12-18T00:00:00Z"))
        )
        assertEquals(listOf("PREPARING", "READY"), events.map { it.status })
        assertEquals(setOf("DELIVERY"), events.map { it.fulfillmentType }.toSet())
    }
}
