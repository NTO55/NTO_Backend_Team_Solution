package ru.nto.team

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.format.ResolverStyle
import java.util.Locale

internal data class ValidatedCreate(
    val fullName: String,
    val phone: String,
    val organization: String?,
    val purpose: String,
    val validFrom: LocalDateTime,
    val validTo: LocalDateTime,
)

object RequestValidation {
    private val codePattern = Regex("[A-Za-z0-9]{4}")
    private val phonePattern = Regex("\\+7[0-9]{10}")
    private val datePattern = Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}T[0-9]{2}:[0-9]{2}:[0-9]{2}")
    private val dateFormatter: DateTimeFormatter =
        DateTimeFormatterBuilder()
            .appendPattern("uuuu-MM-dd'T'HH:mm:ss")
            .toFormatter(Locale.ROOT)
            .withResolverStyle(ResolverStyle.STRICT)

    fun isValidCode(code: String): Boolean = codePattern.matches(code)

    fun validateCreate(body: CreateRequestBody, now: LocalDateTime): ValidatedCreate {
        val errors = linkedMapOf<String, String>()

        val fullName = body.fullName?.trim().orEmpty()
        if (fullName.length !in 5..150) {
            errors["fullName"] = "Укажите ФИО длиной от 5 до 150 символов"
        }

        val phone = body.phone?.trim().orEmpty()
        if (!phonePattern.matches(phone)) {
            errors["phone"] = "Телефон должен иметь формат +7 и десять цифр"
        }

        val organization = body.organization?.trim()?.takeIf { it.isNotEmpty() }
        if (organization != null && organization.length > 150) {
            errors["organization"] = "Не более 150 символов"
        }

        val purpose = body.purpose?.trim().orEmpty()
        if (purpose.length !in 5..200) {
            errors["purpose"] = "Укажите цель длиной от 5 до 200 символов"
        }

        val validFrom = parseDate(body.validFrom, "validFrom", errors)
        val validTo = parseDate(body.validTo, "validTo", errors)

        if (validFrom != null && validFrom.isBefore(now)) {
            errors["validFrom"] = "Начало не может быть раньше текущего времени"
        }
        if (validFrom != null && validTo != null) {
            if (!validTo.isAfter(validFrom)) {
                errors["validTo"] = "Окончание должно быть позже начала"
            } else if (validTo.toLocalDate() != validFrom.toLocalDate()) {
                errors["validTo"] = "Начало и окончание должны приходиться на один день"
            }
        }

        if (errors.isNotEmpty()) throw FieldValidationException(errors)

        return ValidatedCreate(
            fullName = fullName,
            phone = phone,
            organization = organization,
            purpose = purpose,
            validFrom = validFrom!!,
            validTo = validTo!!,
        )
    }

    fun validateDecision(body: DecisionBody): Pair<RequestStatus, String?> {
        val errors = linkedMapOf<String, String>()
        val target = when (body.status?.trim()) {
            "APPROVED" -> RequestStatus.APPROVED
            "REJECTED" -> RequestStatus.REJECTED
            else -> {
                errors["status"] = "Допустимы только APPROVED и REJECTED"
                null
            }
        }

        val comment = body.comment?.trim()
        if (target == RequestStatus.REJECTED) {
            if (comment.isNullOrEmpty()) {
                errors["comment"] = "Для отклонения укажите причину"
            } else if (comment.length > 500) {
                errors["comment"] = "Не более 500 символов"
            }
        }

        if (errors.isNotEmpty()) throw FieldValidationException(errors)
        return target!! to if (target == RequestStatus.REJECTED) comment else null
    }

    private fun parseDate(
        raw: String?,
        field: String,
        errors: MutableMap<String, String>,
    ): LocalDateTime? {
        val value = raw?.trim()
        if (value.isNullOrEmpty()) {
            errors[field] = "Обязательное поле"
            return null
        }
        if (!datePattern.matches(value)) {
            errors[field] = "Ожидается формат yyyy-MM-dd'T'HH:mm:ss"
            return null
        }
        return try {
            LocalDateTime.parse(value, dateFormatter)
        } catch (_: Exception) {
            errors[field] = "Некорректная дата и время"
            null
        }
    }
}
