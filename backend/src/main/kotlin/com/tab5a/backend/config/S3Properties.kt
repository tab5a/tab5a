package com.tab5a.backend.config

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties(prefix = "app.s3")
data class S3Properties(
    val bucket: String = "tab5a-menu-images",
    val kycBucket: String = "tab5a-vendor-kyc",
    val region: String = "us-east-1",
    val endpoint: String = "",
    // The address phones and the emulator use to load images, when it differs from [endpoint] (which is how this
    // backend reaches storage). A phone can't use localhost or the emulator's 10.0.2.2: set this to the PC's
    // address on the Wi-Fi, e.g. http://192.168.1.23:9000. Empty: derive it from [endpoint].
    val publicEndpoint: String = "",
    val accessKey: String = "",
    val secretKey: String = ""
)