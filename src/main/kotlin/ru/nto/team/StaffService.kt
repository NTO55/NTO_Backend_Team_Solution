package ru.nto.team

import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class StaffService(private val staffRepository: StaffRepository) {
    @Transactional(readOnly = true)
    fun profile(code: String): ProfileDto {
        if (!RequestValidation.isValidCode(code)) {
            throw ApiException(400, "Invalid code format")
        }
        val staff = staffRepository.findByCode(code)
            ?: throw ApiException(401, "Unauthorized")
        return ProfileDto(name = staff.fullName)
    }
}
