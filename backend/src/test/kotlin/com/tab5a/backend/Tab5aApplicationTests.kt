package com.tab5a.backend

import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import org.junit.jupiter.api.Test
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.mock.mockito.MockBean
import org.springframework.test.context.TestPropertySource

@SpringBootTest
@TestPropertySource(properties = [
    "spring.datasource.url=jdbc:h2:mem:testdb;DB_CLOSE_DELAY=-1;MODE=MySQL",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.datasource.username=sa",
    "spring.datasource.password=",
    "spring.flyway.enabled=false",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "app.admin.seed-email=",
    "app.orders.timer-enabled=false"
])
class Tab5aApplicationTests {

    @MockBean
    private lateinit var firebaseApp: FirebaseApp

    @MockBean
    private lateinit var firebaseAuth: FirebaseAuth

    @Test
    fun contextLoads() {
        // Verifies Spring application context starts cleanly
    }
}
