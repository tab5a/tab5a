package com.tab5a.backend.config

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties(prefix = "app.s3")
data class S3Properties(
    val bucket: String = "tab5a-menu-images",
    val kycBucket: String = "tab5a-vendor-kyc",
    val region: String = "us-east-1",
    val endpoint: String = "",
    val accessKey: String = "",
    val secretKey: String = ""
)