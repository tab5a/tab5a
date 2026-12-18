package com.tab5a.mobile.core.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MediaUrlResolverTest {

    @Test
    fun `routes emulator MinIO url through backend media proxy on LAN in debug`() {
        val resolved = MediaUrlResolver.resolve(
            rawUrl = "http://10.0.2.2:9000/tab5a-menu-images/profile-images/1/a.jpg",
            baseUrl = "http://192.168.1.3:8080/",
            isDebug = true
        )
        assertEquals(
            "http://192.168.1.3:8080/api/media/tab5a-menu-images/profile-images/1/a.jpg",
            resolved
        )
    }

    @Test
    fun `routes emulator MinIO url through backend media proxy for adb reverse and emulator`() {
        assertEquals(
            "http://localhost:8080/api/media/tab5a-menu-images/profile-images/1/a.jpg",
            MediaUrlResolver.resolve(
                rawUrl = "http://10.0.2.2:9000/tab5a-menu-images/profile-images/1/a.jpg",
                baseUrl = "http://localhost:8080/",
                isDebug = true
            )
        )
        assertEquals(
            "http://10.0.2.2:8080/api/media/tab5a-menu-images/profile-images/1/a.jpg",
            MediaUrlResolver.resolve(
                rawUrl = "http://localhost:9000/tab5a-menu-images/profile-images/1/a.jpg",
                baseUrl = "http://10.0.2.2:8080/",
                isDebug = true
            )
        )
    }

    @Test
    fun `does not double prefix urls already pointing at api media`() {
        assertEquals(
            "http://192.168.1.3:8080/api/media/tab5a-menu-images/profile-images/1/a.jpg",
            MediaUrlResolver.resolve(
                rawUrl = "http://localhost:8080/api/media/tab5a-menu-images/profile-images/1/a.jpg",
                baseUrl = "http://192.168.1.3:8080/",
                isDebug = true
            )
        )
    }

    @Test
    fun `preserves explicit public or LAN endpoints and HTTPS urls`() {
        assertEquals(
            "http://192.168.1.3:8080/api/media/tab5a-menu-images/a.jpg",
            MediaUrlResolver.resolve(
                rawUrl = "http://192.168.1.3:8080/api/media/tab5a-menu-images/a.jpg",
                baseUrl = "http://192.168.1.3:8080/",
                isDebug = true
            )
        )
        assertEquals(
            "http://192.168.1.23:9000/tab5a-menu-images/a.jpg",
            MediaUrlResolver.resolve(
                rawUrl = "http://192.168.1.23:9000/tab5a-menu-images/a.jpg",
                baseUrl = "http://192.168.1.3:8080/",
                isDebug = true
            )
        )
        assertEquals(
            "https://tab5a-prod.s3.eu-west-1.amazonaws.com/a.jpg",
            MediaUrlResolver.resolve(
                rawUrl = "https://tab5a-prod.s3.eu-west-1.amazonaws.com/a.jpg",
                baseUrl = "http://192.168.1.3:8080/",
                isDebug = true
            )
        )
    }

    @Test
    fun `does not rewrite in release builds or when base url is HTTPS`() {
        assertEquals(
            "http://10.0.2.2:9000/tab5a-menu-images/a.jpg",
            MediaUrlResolver.resolve(
                rawUrl = "http://10.0.2.2:9000/tab5a-menu-images/a.jpg",
                baseUrl = "http://192.168.1.3:8080/",
                isDebug = false
            )
        )
        assertEquals(
            "http://10.0.2.2:9000/tab5a-menu-images/a.jpg",
            MediaUrlResolver.resolve(
                rawUrl = "http://10.0.2.2:9000/tab5a-menu-images/a.jpg",
                baseUrl = "https://api.tab5a.com/",
                isDebug = true
            )
        )
    }

    @Test
    fun `returns null for null or blank urls`() {
        assertNull(MediaUrlResolver.resolve(null, "http://192.168.1.3:8080/", true))
        assertNull(MediaUrlResolver.resolve("   ", "http://192.168.1.3:8080/", true))
    }
}
