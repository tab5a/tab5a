package com.tab5a.backend.onboarding.service

import com.tab5a.backend.discovery.model.Kitchen
import com.tab5a.backend.discovery.repository.KitchenRepository
import com.tab5a.backend.identity.model.AuditAction
import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.repository.UserRepository
import com.tab5a.backend.identity.service.AuditLogService
import com.tab5a.backend.onboarding.dto.AdminVendorApplicationDetailDto
import com.tab5a.backend.onboarding.dto.AdminVendorApplicationPageResponse
import com.tab5a.backend.onboarding.dto.AdminVendorApplicationSummaryDto
import com.tab5a.backend.onboarding.dto.VendorApplicationDecision
import com.tab5a.backend.onboarding.dto.VendorApplicationDecisionRequest
import com.tab5a.backend.onboarding.model.CulinaryCategory
import com.tab5a.backend.onboarding.model.VendorApplication
import com.tab5a.backend.onboarding.model.VendorApplicationStatus
import com.tab5a.backend.onboarding.repository.VendorApplicationRepository
import com.tab5a.backend.onboarding.service.notification.VendorApplicationDecidedEvent
import jakarta.persistence.criteria.Predicate
import org.springframework.context.ApplicationEventPublisher
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.domain.Specification
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.time.Instant

@Service
class AdminVendorApplicationService(
    private val vendorApplicationRepository: VendorApplicationRepository,
    private val userRepository: UserRepository,
    private val kitchenRepository: KitchenRepository,
    private val auditLogService: AuditLogService,
    private val eventPublisher: ApplicationEventPublisher
) {

    // vend-04 (TAB-56 / TAB-165): paginated & dynamically filtered admin queue with status tab counts
    @Transactional(readOnly = true)
    fun listApplications(
        status: VendorApplicationStatus?,
        neighborhood: String?,
        category: CulinaryCategory?,
        search: String?,
        pageable: Pageable
    ): AdminVendorApplicationPageResponse {
        val spec = buildSpecification(status, neighborhood, category, search)
        val applicationPage = vendorApplicationRepository.findAll(spec, pageable)

        val userIds = (
            applicationPage.content.map { it.userId } +
                applicationPage.content.mapNotNull { it.reviewedByAdminId }
            ).distinct()
        val usersById = if (userIds.isEmpty()) {
            emptyMap()
        } else {
            userRepository.findAllById(userIds).associateBy { it.id }
        }

        val summaries = applicationPage.content.map { app ->
            val reviewer = app.reviewedByAdminId?.let(usersById::get)
            AdminVendorApplicationSummaryDto.from(app, usersById[app.userId], reviewer)
        }

        return AdminVendorApplicationPageResponse(
            content = summaries,
            page = applicationPage.number,
            size = applicationPage.size,
            totalElements = applicationPage.totalElements,
            totalPages = applicationPage.totalPages,
            hasNext = applicationPage.hasNext(),
            pendingCount = vendorApplicationRepository.countByStatus(VendorApplicationStatus.PENDING),
            approvedCount = vendorApplicationRepository.countByStatus(VendorApplicationStatus.APPROVED),
            rejectedCount = vendorApplicationRepository.countByStatus(VendorApplicationStatus.REJECTED)
        )
    }

    // vend-04 (TAB-56 / TAB-165): fetch full application detail including private exactAddress
    @Transactional(readOnly = true)
    fun getApplicationDetail(applicationId: Long): AdminVendorApplicationDetailDto {
        val application = vendorApplicationRepository.findById(applicationId)
            .orElseThrow {
                ResponseStatusException(HttpStatus.NOT_FOUND, "Vendor application not found")
            }

        return toDetailDto(application)
    }

    // adm-05 (TAB-60), adm-04 (TAB-61), vend-06 (TAB-58): atomically approve or reject a PENDING application
    @Transactional
    fun decideApplication(
        applicationId: Long,
        request: VendorApplicationDecisionRequest,
        actingAdminId: Long
    ): AdminVendorApplicationDetailDto {
        // Serialize competing approve/reject requests so only one can act on a PENDING row.
        val application = vendorApplicationRepository.findByIdForUpdate(applicationId)
            .orElseThrow {
                ResponseStatusException(HttpStatus.NOT_FOUND, "Vendor application not found")
            }

        if (application.status != VendorApplicationStatus.PENDING) {
            throw ResponseStatusException(
                HttpStatus.CONFLICT,
                "Only pending applications can be decided (current status: ${application.status})"
            )
        }

        val applicant = userRepository.findById(application.userId)
            .orElseThrow {
                ResponseStatusException(HttpStatus.NOT_FOUND, "Applicant user not found")
            }

        val now = Instant.now()

        val auditAction = when (request.decision) {
            VendorApplicationDecision.APPROVED -> {
                if (applicant.isBanned || applicant.isDeleted) {
                    throw ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Cannot approve an application for a banned or deleted user"
                    )
                }

                if (applicant.role != Role.ADMIN) {
                    applicant.role = Role.VENDOR
                    userRepository.save(applicant)
                }

                application.status = VendorApplicationStatus.APPROVED
                application.rejectionReason = null
                if (kitchenRepository.findByOwnerUserId(applicant.id) == null) {
                    kitchenRepository.save(
                        Kitchen(
                            ownerUserId = applicant.id,
                            name = application.kitchenName,
                            phoneNumber = application.phoneNumber,
                            neighborhoodArea = application.neighborhoodArea,
                            primaryCategory = application.primaryCategory.name,
                            bio = application.kitchenBio
                        )
                    )
                }
                AuditAction.VENDOR_APPLICATION_APPROVED
            }

            VendorApplicationDecision.REJECTED -> {
                val trimmedReason = request.reason?.trim()?.takeIf { it.isNotEmpty() }
                    ?: throw ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "A non-blank rejection reason is required"
                    )

                application.status = VendorApplicationStatus.REJECTED
                application.rejectionReason = trimmedReason
                AuditAction.VENDOR_APPLICATION_REJECTED
            }
        }

        application.reviewedByAdminId = actingAdminId
        application.reviewedAt = now
        application.updatedAt = now

        val saved = vendorApplicationRepository.save(application)

        auditLogService.record(
            actorId = actingAdminId,
            action = auditAction,
            targetUserId = applicant.id
        )

        eventPublisher.publishEvent(
            VendorApplicationDecidedEvent(
                applicationId = saved.id,
                userId = applicant.id,
                kitchenName = saved.kitchenName,
                decision = saved.status,
                rejectionReason = saved.rejectionReason,
                decidedAt = now
            )
        )

        return toDetailDto(saved)
    }

    private fun toDetailDto(application: VendorApplication): AdminVendorApplicationDetailDto {
        val applicant = userRepository.findById(application.userId).orElse(null)
        val reviewer = application.reviewedByAdminId?.let { adminId ->
            userRepository.findById(adminId).orElse(null)
        }
        return AdminVendorApplicationDetailDto.from(application, applicant, reviewer)
    }

    private fun buildSpecification(
        status: VendorApplicationStatus?,
        neighborhood: String?,
        category: CulinaryCategory?,
        search: String?
    ): Specification<VendorApplication> = Specification { root, _, cb ->
        val predicates = mutableListOf<Predicate>()

        status?.let {
            predicates += cb.equal(root.get<VendorApplicationStatus>("status"), it)
        }

        neighborhood?.trim()?.takeIf { it.isNotEmpty() }?.let { area ->
            val escaped = area.lowercase()
                .replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_")
            predicates += cb.like(cb.lower(root.get("neighborhoodArea")), "%$escaped%", '!')
        }

        category?.let {
            predicates += cb.equal(root.get<CulinaryCategory>("primaryCategory"), it)
        }

        search?.trim()?.takeIf { it.isNotEmpty() }?.let { term ->
            val pattern = "%${term.lowercase()}%"
            predicates += cb.or(
                cb.like(cb.lower(root.get("kitchenName")), pattern),
                cb.like(cb.lower(root.get("neighborhoodArea")), pattern)
            )
        }

        cb.and(*predicates.toTypedArray())
    }
}
