package com.tab5a.backend.analytics

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.jdbc.JdbcTest
import org.springframework.context.annotation.Import
import org.springframework.jdbc.core.JdbcTemplate
import java.math.BigDecimal
import java.sql.Timestamp
import java.time.Instant

@JdbcTest(properties = ["spring.flyway.enabled=false"])
@Import(RevenueOverTimeRepository::class)
class RevenueOverTimeRepositoryTest {
    @Autowired private lateinit var jdbc: JdbcTemplate
    @Autowired private lateinit var repository: RevenueOverTimeRepository

    @BeforeEach
    fun schema() {
        jdbc.execute("CREATE TABLE orders (id BIGINT PRIMARY KEY, vendor_id BIGINT, status VARCHAR(20), created_at TIMESTAMP, total DECIMAL(10,2))")
        jdbc.update("INSERT INTO orders VALUES (1, 10, 'DELIVERED', ?, 12.50)", Timestamp.from(Instant.parse("2026-12-10T12:00:00Z")))
        jdbc.update("INSERT INTO orders VALUES (2, 10, 'PLACED', ?, 90.00)", Timestamp.from(Instant.parse("2026-12-11T12:00:00Z")))
        jdbc.update("INSERT INTO orders VALUES (3, 11, 'DELIVERED', ?, 80.00)", Timestamp.from(Instant.parse("2026-12-12T12:00:00Z")))
    }

    @Test
    fun `revenue query is date bounded completed only and scoped to vendor`() {
        val rows = repository.findCompletedOrders(
            10L, Timestamp.from(Instant.parse("2026-12-10T00:00:00Z")),
            Timestamp.from(Instant.parse("2026-12-12T00:00:00Z"))
        )
        assertEquals(1, rows.size)
        assertEquals(BigDecimal("12.50"), rows.single().total)
    }
}
