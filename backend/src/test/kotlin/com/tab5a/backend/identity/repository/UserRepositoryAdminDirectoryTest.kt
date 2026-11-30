package com.tab5a.backend.identity.repository

import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.model.User
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest
import org.springframework.data.domain.PageRequest
import java.time.Instant

@DataJpaTest(properties = [
    "spring.flyway.enabled=false",
    "spring.jpa.hibernate.ddl-auto=create-drop"
])
class UserRepositoryAdminDirectoryTest {

    @Autowired
    private lateinit var userRepository: UserRepository

    @Test
    fun `admin directory search is case insensitive and filters by ban state`() {
        userRepository.saveAll(
            listOf(
                User(
                    firebaseUid = "uid-alice-active",
                    email = "alice.active@example.com",
                    role = Role.CUSTOMER,
                    name = "Alice Active",
                    createdAt = Instant.parse("2026-11-28T10:00:00Z")
                ),
                User(
                    firebaseUid = "uid-alice-banned",
                    email = "alice.banned@example.com",
                    role = Role.CUSTOMER,
                    isBanned = true,
                    name = "Alice Banned",
                    createdAt = Instant.parse("2026-11-29T10:00:00Z")
                ),
                User(
                    firebaseUid = "uid-bob-banned",
                    email = "bob@example.com",
                    role = Role.CUSTOMER,
                    isBanned = true,
                    name = "Bob Banned",
                    createdAt = Instant.parse("2026-11-30T10:00:00Z")
                )
            )
        )

        val result = userRepository.searchAdminDirectory("ALICE", true, PageRequest.of(0, 10))

        assertEquals(1, result.totalElements)
        assertEquals("Alice Banned", result.content.single().name)
        assertEquals("alice.banned@example.com", result.content.single().email)
        assertEquals(true, result.content.single().isBanned)
    }

    @Test
    fun `admin directory returns all ban states in pages when filters are absent`() {
        userRepository.saveAll(
            listOf(
                User(firebaseUid = "uid-one", email = "one@example.com", name = "One"),
                User(firebaseUid = "uid-two", email = "two@example.com", name = "Two", isBanned = true)
            )
        )

        val result = userRepository.searchAdminDirectory(null, null, PageRequest.of(0, 1))

        assertEquals(2, result.totalElements)
        assertEquals(1, result.numberOfElements)
        assertFalse(result.isLast)
    }
}
