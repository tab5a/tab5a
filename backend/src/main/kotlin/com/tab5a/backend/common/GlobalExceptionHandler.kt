package com.tab5a.backend.common

import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice

// Structured 400 payload returned for @Valid request-body binding errors (TAB-160)
data class ValidationErrorResponse(
    val status: Int = HttpStatus.BAD_REQUEST.value(),
    val error: String = "Validation failed",
    val fieldErrors: Map<String, String>
)

@RestControllerAdvice
class GlobalExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun handleValidationException(
        ex: MethodArgumentNotValidException
    ): ResponseEntity<ValidationErrorResponse> {
        val fieldErrors = linkedMapOf<String, String>()
        ex.bindingResult.fieldErrors.forEach { fieldError ->
            val message = fieldError.defaultMessage ?: "Invalid value"
            fieldErrors.merge(fieldError.field, message) { existing, next -> "$existing; $next" }
        }

        return ResponseEntity
            .status(HttpStatus.BAD_REQUEST)
            .body(ValidationErrorResponse(fieldErrors = fieldErrors))
    }
}
