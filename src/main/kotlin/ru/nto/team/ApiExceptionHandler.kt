package ru.nto.team

import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice

class ApiException(
    val status: Int,
    val error: String,
) : RuntimeException(error)

class FieldValidationException(
    val errors: Map<String, String>,
) : RuntimeException("Validation failed")

@RestControllerAdvice
class ApiExceptionHandler {
    @ExceptionHandler(ApiException::class)
    fun apiError(error: ApiException): ResponseEntity<Map<String, String>> =
        ResponseEntity.status(error.status).body(mapOf("error" to error.error))

    @ExceptionHandler(FieldValidationException::class)
    fun validationError(error: FieldValidationException): ResponseEntity<Map<String, Map<String, String>>> =
        ResponseEntity.badRequest().body(mapOf("errors" to error.errors))
}
