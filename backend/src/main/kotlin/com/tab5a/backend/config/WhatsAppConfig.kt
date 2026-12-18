package com.tab5a.backend.config

import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Configuration

@Configuration
@EnableConfigurationProperties(WhatsAppProperties::class)
class WhatsAppConfig
