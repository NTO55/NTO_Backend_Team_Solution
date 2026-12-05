package ru.nto.team

import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.LocalDateTime

@Service
class RequestService(
    private val staffRepository: StaffRepository,
    private val passRequestRepository: PassRequestRepository,
    private val clock: Clock,
) {
    @Transactional(readOnly = true)
    fun list(code: String, status: String?): List<RequestListDto> {
        val staff = requireStaff(code)
        val requestedStatus = if (status == null) {
            null
        } else {
            RequestStatus.values().firstOrNull { it.name == status }
                ?: throw ApiException(400, "Invalid status")
        }

        return passRequestRepository
            .findAllByHost_IdOrderByValidFromAscIdAsc(staff.id!!)
            .asSequence()
            .filter { requestedStatus == null || it.status == requestedStatus }
            .map {
                RequestListDto(
                    id = it.id!!,
                    fullName = it.fullName,
                    validFrom = it.validFrom,
                    validTo = it.validTo,
                    status = it.status,
                )
            }
            .toList()
    }

    @Transactional(readOnly = true)
    fun details(code: String, id: Long): RequestDetailsDto {
        val staff = requireStaff(code)
        return toDetails(findOwnedRequest(staff, id))
    }

    @Transactional
    fun create(code: String, body: CreateRequestBody): RequestDetailsDto {
        val staff = requireStaff(code)
        val now = LocalDateTime.now(clock)
        val data = RequestValidation.validateCreate(body, now)

        val duplicate = passRequestRepository.existsOverlappingRequest(
            hostId = staff.id!!,
            phone = data.phone,
            statuses = listOf(RequestStatus.PENDING, RequestStatus.APPROVED),
            validFrom = data.validFrom,
            validTo = data.validTo,
        )
        if (duplicate) throw ApiException(409, "Duplicate request")

        val timestamp = now.withNano(0)
        val request = passRequestRepository.save(
            PassRequest(
                host = staff,
                fullName = data.fullName,
                phone = data.phone,
                organization = data.organization,
                purpose = data.purpose,
                validFrom = data.validFrom,
                validTo = data.validTo,
                status = RequestStatus.PENDING,
                comment = null,
                createdAt = timestamp,
                updatedAt = timestamp,
            )
        )
        return toDetails(request)
    }

    @Transactional
    fun cancel(code: String, id: Long): RequestDetailsDto {
        val staff = requireStaff(code)
        val request = findOwnedRequest(staff, id)
        if (request.status != RequestStatus.PENDING) {
            throw ApiException(409, "Invalid status transition")
        }

        request.status = RequestStatus.CANCELLED
        request.updatedAt = LocalDateTime.now(clock).withNano(0)
        return toDetails(passRequestRepository.save(request))
    }

    @Transactional
    fun decide(id: Long, body: DecisionBody): RequestDetailsDto {
        // Existence is intentionally checked before validating the decision body.
        val request = passRequestRepository.findById(id).orElse(null)
            ?: throw ApiException(404, "Request not found")
        val (targetStatus, comment) = RequestValidation.validateDecision(body)

        if (request.status != RequestStatus.PENDING) {
            throw ApiException(409, "Invalid status transition")
        }

        request.status = targetStatus
        request.comment = comment
        request.updatedAt = LocalDateTime.now(clock).withNano(0)
        return toDetails(passRequestRepository.save(request))
    }

    private fun requireStaff(code: String): Staff {
        if (!RequestValidation.isValidCode(code)) {
            throw ApiException(400, "Invalid code format")
        }
        return staffRepository.findByCode(code)
            ?: throw ApiException(401, "Unauthorized")
    }

    private fun findOwnedRequest(staff: Staff, id: Long): PassRequest {
        val request = passRequestRepository.findById(id).orElse(null)
        if (request == null || request.host.id != staff.id) {
            throw ApiException(404, "Request not found")
        }
        return request
    }

    private fun toDetails(request: PassRequest) = RequestDetailsDto(
        id = request.id!!,
        fullName = request.fullName,
        phone = request.phone,
        organization = request.organization,
        purpose = request.purpose,
        validFrom = request.validFrom,
        validTo = request.validTo,
        status = request.status,
        comment = request.comment,
        createdAt = request.createdAt,
        updatedAt = request.updatedAt,
    )
}
