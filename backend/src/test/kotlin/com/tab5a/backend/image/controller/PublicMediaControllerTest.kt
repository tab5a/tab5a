package com.tab5a.backend.image.controller

import com.google.firebase.auth.FirebaseAuth
import com.tab5a.backend.common.GlobalExceptionHandler
import com.tab5a.backend.identity.repository.UserRepository
import com.tab5a.backend.image.model.StoredMediaObject
import com.tab5a.backend.image.service.ImageStorageService
import com.tab5a.backend.security.SecurityConfig
import org.junit.jupiter.api.Test
import org.mockito.Mockito.`when`
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest
import org.springframework.boot.test.mock.mockito.MockBean
import org.springframework.context.annotation.Import
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.content
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.header
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@WebMvcTest(PublicMediaController::class)
@Import(SecurityConfig::class, GlobalExceptionHandler::class)
class PublicMediaControllerTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @MockBean
    private lateinit var imageStorageService: ImageStorageService

    @MockBean
    private lateinit var firebaseAuth: FirebaseAuth

    @MockBean
    private lateinit var userRepository: UserRepository

    @Test
    fun `allows unauthenticated GET for public media with cache and nosniff headers`() {
        val bytes = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte())
        `when`(
            imageStorageService.downloadPublicImage("tab5a-menu-images", "profile-images/3/avatar.jpg")
        ).thenReturn(StoredMediaObject(bytes = bytes, contentType = "image/jpeg", eTag = "etag123"))

        mockMvc.perform(get("/api/media/tab5a-menu-images/profile-images/3/avatar.jpg"))
            .andExpect(status().isOk)
            .andExpect(content().contentType("image/jpeg"))
            .andExpect(header().string("X-Content-Type-Options", "nosniff"))
            .andExpect(header().string("Cache-Control", "max-age=31536000, public, immutable"))
            .andExpect(header().string("ETag", "\"etag123\""))
            .andExpect(content().bytes(bytes))
    }

    @Test
    fun `returns 404 when bucket or object is disallowed or missing`() {
        `when`(
            imageStorageService.downloadPublicImage("tab5a-vendor-kyc", "kyc/3/selfie.jpg")
        ).thenReturn(null)

        mockMvc.perform(get("/api/media/tab5a-vendor-kyc/kyc/3/selfie.jpg"))
            .andExpect(status().isNotFound)
    }

    @Test
    fun `rejects non-GET requests without authentication`() {
        mockMvc.perform(delete("/api/media/tab5a-menu-images/profile-images/3/avatar.jpg"))
            .andExpect(status().isUnauthorized)
    }
}
