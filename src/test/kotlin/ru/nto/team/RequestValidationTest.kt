package ru.nto.team

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import java.time.LocalDateTime

class RequestValidationTest {
    @Test
    fun normalizesFieldsAndAcceptsStartEqualToExactCurrentSecond() {
        val now = LocalDateTime.of(2026, 12, 5, 10, 0, 0)
        val result = RequestValidation.validateCreate(
            CreateRequestBody(
                fullName = "  Иванов Иван  ",
                phone = " +79991234567 ",
                organization = "  ",
                purpose = "  Встреча  ",
                validFrom = "2026-12-05T10:00:00",
                validTo = "2026-12-05T11:00:00",
            ),
            now,
        )

        assertEquals("Иванов Иван", result.fullName)
        assertEquals("+79991234567", result.phone)
        assertEquals(null, result.organization)
        assertEquals("Встреча", result.purpose)
    }

    @Test
    fun rejectsStartInCurrentSecondWhenClockHasFractionalSeconds() {
        val now = LocalDateTime.of(2026, 12, 5, 10, 0, 0, 500_000_000)
        val error = assertThrows(FieldValidationException::class.java) {
            RequestValidation.validateCreate(
                CreateRequestBody(
                    fullName = "Иванов Иван",
                    phone = "+79991234567",
                    purpose = "Встреча",
                    validFrom = "2026-12-05T10:00:00",
                    validTo = "2026-12-05T11:00:00",
                ),
                now,
            )
        }

        assertEquals(setOf("validFrom"), error.errors.keys)
    }

    @Test
    fun collectsAllIndependentlyDetectableCreateErrors() {
        val error = assertThrows(FieldValidationException::class.java) {
            RequestValidation.validateCreate(
                CreateRequestBody(
                    fullName = "А",
                    phone = "not-a-phone",
                    organization = "x".repeat(151),
                    purpose = "",
                    validFrom = "not-a-date",
                    validTo = "2026-02-30T12:00:00",
                ),
                LocalDateTime.of(2026, 12, 5, 10, 0),
            )
        }

        assertEquals(
            setOf("fullName", "phone", "organization", "purpose", "validFrom", "validTo"),
            error.errors.keys,
        )
    }

    @Test
    fun approvalDiscardsCommentAndRejectionRequiresTrimmedComment() {
        assertEquals(
            RequestStatus.APPROVED to null,
            RequestValidation.validateDecision(DecisionBody(" APPROVED ", " ignored ")),
        )

        val error = assertThrows(FieldValidationException::class.java) {
            RequestValidation.validateDecision(DecisionBody("REJECTED", "   "))
        }
        assertEquals(setOf("comment"), error.errors.keys)
    }
}
