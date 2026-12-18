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
@Import(CustomerAnalyticsRepository::class)
class CustomerAnalyticsRepositoryTest {
    @Autowired private lateinit var jdbc: JdbcTemplate
    @Autowired private lateinit var repository: CustomerAnalyticsRepository

    @BeforeEach
    fun schema() {
        jdbc.execute("CREATE TABLE orders (id BIGINT PRIMARY KEY, vendor_id BIGINT, user_id BIGINT, status VARCHAR(20), created_at TIMESTAMP)")
        jdbc.update("INSERT INTO orders VALUES (1, 10, 101, 'DELIVERED', ?)", Timestamp.from(Instant.parse("2026-12-10T12:00:00Z")))
        jdbc.update("INSERT INTO orders VALUES (2, 10, 101, 'CANCELLED', ?)", Timestamp.from(Instant.parse("2026-12-11T12:00:00Z")))
        jdbc.update("INSERT INTO orders VALUES (3, 11, 102, 'DELIVERED', ?)", Timestamp.from(Instant.parse("2026-12-12T12:00:00Z")))
        jdbc.update("INSERT INTO orders VALUES (4, 10, 103, 'DELIVERED', ?)", Timestamp.from(Instant.parse("2026-12-14T12:00:00Z")))
        jdbc.update("INSERT INTO orders VALUES (5, 10, 101, 'DELIVERED', ?)", Timestamp.from(Instant.parse("2026-12-11T12:00:00Z")))
    }

    @Test
    fun `customer query includes only this vendor delivered orders before range end`() {
        val rows = repository.findQualifyingOrders(
            10L, Timestamp.from(Instant.parse("2026-12-11T00:00:00Z")),
            Timestamp.from(Instant.parse("2026-12-15T00:00:00Z"))
        )
        assertEquals(listOf(101L, 103L), rows.map { it.customerId })
        assertEquals(2L, rows.first().qualifyingOrderNumber)
        assertEquals(Instant.parse("2026-12-10T12:00:00Z"), rows.first().firstQualifyingOrderAt)
    }
}
