package com.tab5a.backend.support.service

import com.tab5a.backend.discovery.repository.KitchenRepository
import com.tab5a.backend.support.dto.*
import com.tab5a.backend.support.repository.CustomerComplaintRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.time.LocalDate

@Service
class CustomerComplaintService(
    private val repository: CustomerComplaintRepository,
    private val kitchenRepository: KitchenRepository
) {
    @Transactional
    fun submit(customerId: Long, request: SubmitCustomerComplaintRequest): CustomerComplaintDto {
        val kitchen = kitchenRepository.findByIdAndIsActiveTrue(request.kitchenId)
            .orElseThrow { ResponseStatusException(HttpStatus.NOT_FOUND, "Kitchen not found") }
        if (kitchen.ownerUserId == customerId) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN, "You cannot submit a complaint against your own kitchen")
        }
        val id = repository.create(customerId, request.kitchenId, request.category, request.description)
        return getMine(customerId, id)
    }

    @Transactional(readOnly = true)
    fun listMine(customerId: Long, page: Int, size: Int): SupportPageDto<CustomerComplaintDto> {
        val safePage = page.coerceAtLeast(0); val safeSize = size.coerceIn(1,50)
        val total = repository.countForCustomer(customerId)
        return SupportPageDto(repository.findForCustomer(customerId,safePage,safeSize),safePage,safeSize,total,if(total==0L) 0 else ((total+safeSize-1)/safeSize).toInt())
    }

    @Transactional(readOnly = true)
    fun getMine(customerId: Long,id:Long):CustomerComplaintDto = repository.findCustomerComplaint(customerId,id)
        ?: throw ResponseStatusException(HttpStatus.NOT_FOUND,"Complaint not found")

    @Transactional(readOnly = true)
    fun listAdmin(page:Int,size:Int,search:String?,status:SupportCaseStatus?,from:LocalDate?,to:LocalDate?):SupportPageDto<AdminCustomerComplaintDto> {
        if(from!=null && to!=null && from.isAfter(to)) throw ResponseStatusException(HttpStatus.BAD_REQUEST,"fromDate must not be after toDate")
        val safePage=page.coerceAtLeast(0);val safeSize=size.coerceIn(1,100)
        val total=repository.countAdminComplaints(search,status,from,to)
        return SupportPageDto(repository.findAdminComplaints(safePage,safeSize,search,status,from,to),safePage,safeSize,total,if(total==0L) 0 else ((total+safeSize-1)/safeSize).toInt())
    }

    @Transactional(readOnly = true)
    fun getAdmin(id:Long):AdminCustomerComplaintDto=repository.findAdminComplaint(id)
        ?: throw ResponseStatusException(HttpStatus.NOT_FOUND,"Complaint not found")

    @Transactional
    fun update(id:Long,request:UpdateSupportCaseRequest):AdminCustomerComplaintDto {
        if(request.status==null && request.response==null && request.internalNote==null) throw ResponseStatusException(HttpStatus.BAD_REQUEST,"Provide a status, response, or internal note")
        if(!repository.update(id,request.status,request.response,request.internalNote)) throw ResponseStatusException(HttpStatus.NOT_FOUND,"Complaint not found")
        return getAdmin(id)
    }
}
