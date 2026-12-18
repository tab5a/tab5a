package com.tab5a.backend.community.exception

import org.springframework.http.HttpStatus

class CommunityException(
    val status: HttpStatus,
    val code: String,
    override val message: String
) : RuntimeException(message)
