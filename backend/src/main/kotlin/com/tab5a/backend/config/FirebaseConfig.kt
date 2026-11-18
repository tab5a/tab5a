/**
this file connects the Spring Boot backend to the Firebase project using the service account key
so the backend can verify JWT tokens sent by clients.
**/
package com.tab5a.backend.config

import com.google.auth.oauth2.GoogleCredentials
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import java.io.File
import java.io.FileInputStream

@Configuration
class FirebaseConfig(
    @Value("\${firebase.credentials-path}")
    private val credentialsPath: String
) {

    @Bean
    fun firebaseApp(): FirebaseApp {
        // prevents duplicate initialization of the core firebase app
        val existingApp = FirebaseApp.getApps().firstOrNull()
        if (existingApp != null) {
            return existingApp
        }

        val candidates = listOf(
            File(credentialsPath),
            File("..", credentialsPath),
            File("secrets/firebase-key.json"),
            File("../secrets/firebase-key.json")
        )
        val credentialsFile = candidates.firstOrNull { it.exists() }
            ?: throw IllegalArgumentException("Firebase credentials file not found at path: ${File(credentialsPath).absolutePath}")

        val options = FileInputStream(credentialsFile).use { stream ->
            FirebaseOptions.builder()
                .setCredentials(GoogleCredentials.fromStream(stream))
                .build()
        }

        return FirebaseApp.initializeApp(options)
    }

    // the specific service we will use from the services firebase app will offer
    @Bean
    fun firebaseAuth(firebaseApp: FirebaseApp): FirebaseAuth =
        FirebaseAuth.getInstance(firebaseApp)
}