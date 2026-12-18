package com.tab5a.backend.common

import com.tab5a.backend.community.exception.CommunityException
import com.tab5a.backend.image.service.ImageTooLargeException
import com.tab5a.backend.image.service.ImageStorageException
import com.tab5a.backend.image.service.InvalidImageException
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.orm.ObjectOptimisticLockingFailureException
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.multipart.MaxUploadSizeExceededException
import jakarta.servlet.http.HttpServletRequest
import java.time.Instant

data class ApiErrorResponse(
    val status: Int,
    val error: String,
    val code: String,
    val message: String,
    val path: String,
    val timestamp: Instant = Instant.now()
)


// Structured 400 payload returned for @Valid request-body binding errors (TAB-160)
data class ValidationErrorResponse(
    val status: Int = HttpStatus.BAD_REQUEST.value(),
    val error: String = "Validation failed",
    val fieldErrors: Map<String, String>
)

data class ImageErrorResponse(
    val status: Int,
    val error: String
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

    @ExceptionHandler(InvalidImageException::class)
    fun handleInvalidImage(ex: InvalidImageException): ResponseEntity<ImageErrorResponse> =
        ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
            ImageErrorResponse(
                status = HttpStatus.BAD_REQUEST.value(),
                error = ex.message ?: "Invalid image"
            )
        )

    @ExceptionHandler(ImageTooLargeException::class, MaxUploadSizeExceededException::class)
    fun handleImageTooLarge(ex: Exception): ResponseEntity<ImageErrorResponse> =
        ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE).body(
            ImageErrorResponse(
                status = HttpStatus.PAYLOAD_TOO_LARGE.value(),
                error = "Image size must not exceed 5 MB"
            )
        )

    @ExceptionHandler(ImageStorageException::class)
    fun handleImageStorageException(ex: ImageStorageException): ResponseEntity<ImageErrorResponse> =
        ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(
            ImageErrorResponse(
                status = HttpStatus.SERVICE_UNAVAILABLE.value(),
                error = ex.message ?: "Image storage service is currently unavailable"
            )
        )

    @ExceptionHandler(OrderApiException::class)
    fun handleOrderApiException(ex: OrderApiException): ResponseEntity<Map<String, Any?>> =
        ResponseEntity.status(ex.status)
            .body(linkedMapOf<String, Any?>("code" to ex.code, "message" to ex.message) + ex.details)

    @ExceptionHandler(ObjectOptimisticLockingFailureException::class)
    fun handleOptimisticLockConflict(): ResponseEntity<Map<String, String>> {
        return ResponseEntity.status(HttpStatus.CONFLICT)
            .body(mapOf("message" to "Resource was modified elsewhere, please reload"))
    }

    @ExceptionHandler(CommunityException::class)
    fun handleCommunityException(
        ex: CommunityException,
        request: HttpServletRequest
    ): ResponseEntity<ApiErrorResponse> =
        ResponseEntity.status(ex.status).body(
            ApiErrorResponse(
                status = ex.status.value(),
                error = ex.status.reasonPhrase,
                code = ex.code,
                message = ex.message,
                path = request.requestURI
            )
        )
}