package com.tab5a.mobile.core.network

import com.tab5a.mobile.BuildConfig
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

object MediaUrlResolver {
    private val LOCAL_DEV_HOSTS = setOf("10.0.2.2", "localhost", "127.0.0.1")
    private const val MEDIA_PROXY_PREFIX = "/api/media"

    /**
     * In debug builds, routes loopback/emulator MinIO URLs (e.g. `http://10.0.2.2:9000/...`
     * returned when `S3_PUBLIC_ENDPOINT` is unset) through the backend's non-prod
     * `/api/media/{bucket}/{key}` endpoint on `BASE_URL`. This lets physical phones on LAN or
     * `adb reverse` load images without exposing MinIO port 9000 through the host firewall.
     *
     * Explicit non-loopback `S3_PUBLIC_ENDPOINT` URLs, HTTPS URLs, and release builds are left
     * untouched.
     */
    fun resolve(
        rawUrl: String?,
        baseUrl: String = BuildConfig.BASE_URL,
        isDebug: Boolean = BuildConfig.DEBUG
    ): String? {
        val trimmed = rawUrl?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        if (!isDebug) return trimmed

        val parsed = trimmed.toHttpUrlOrNull() ?: return trimmed
        if (parsed.scheme != "http" || parsed.host.lowercase() !in LOCAL_DEV_HOSTS) {
            return trimmed
        }

        val parsedBase = baseUrl.trim().toHttpUrlOrNull() ?: return trimmed
        val targetHost = parsedBase.host
        if (parsedBase.scheme != "http" || targetHost.isBlank()) {
            return trimmed
        }

        val encodedPath = parsed.encodedPath
        if (encodedPath.isBlank() || encodedPath == "/") {
            return trimmed
        }

        val targetPath = if (encodedPath.startsWith("/api/")) {
            encodedPath
        } else {
            val basePath = parsedBase.encodedPath.trimEnd('/')
            "$basePath$MEDIA_PROXY_PREFIX$encodedPath"
        }

        return parsed.newBuilder()
            .scheme(parsedBase.scheme)
            .host(targetHost)
            .port(parsedBase.port)
            .encodedPath(targetPath)
            .build()
            .toString()
    }
}
