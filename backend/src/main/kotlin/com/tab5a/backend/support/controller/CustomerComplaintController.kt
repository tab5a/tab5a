package com.tab5a.backend.support.controller

import com.tab5a.backend.security.AuthenticatedUser
import com.tab5a.backend.security.CurrentUser
import com.tab5a.backend.support.dto.*
import com.tab5a.backend.support.service.CustomerComplaintService
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.*
import org.springframework.web.server.ResponseStatusException
import java.time.LocalDate

@RestController
@PreAuthorize("hasAnyRole('CUSTOMER', 'VENDOR')")
@RequestMapping("/api/customer/complaints")
class CustomerComplaintController(private val service: CustomerComplaintService) {
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun submit(@Valid @RequestBody request:SubmitCustomerComplaintRequest,@CurrentUser user:AuthenticatedUser?) = service.submit(requireId(user),request)

    @GetMapping
    fun list(@RequestParam(defaultValue="0") page:Int,@RequestParam(defaultValue="20") size:Int,@CurrentUser user:AuthenticatedUser?) = service.listMine(requireId(user),page,size)

    @GetMapping("/{id}")
    fun get(@PathVariable id:Long,@CurrentUser user:AuthenticatedUser?) = service.getMine(requireId(user),id)

    private fun requireId(user:AuthenticatedUser?)=user?.userId?:throw ResponseStatusException(HttpStatus.UNAUTHORIZED,"User not authenticated")
}

@RestController
@PreAuthorize("hasRole('ADMIN')")
@RequestMapping("/api/admin/customer-complaints")
class AdminCustomerComplaintController(private val service:CustomerComplaintService) {
    @GetMapping
    fun list(@RequestParam(defaultValue="0") page:Int,@RequestParam(defaultValue="20") size:Int,@RequestParam(required=false) search:String?,@RequestParam(required=false) status:SupportCaseStatus?,@RequestParam(required=false) fromDate:LocalDate?,@RequestParam(required=false) toDate:LocalDate?) = service.listAdmin(page,size,search,status,fromDate,toDate)

    @GetMapping("/{id}")
    fun get(@PathVariable id:Long)=service.getAdmin(id)

    @PatchMapping("/{id}")
    fun update(@PathVariable id:Long,@RequestBody request:UpdateSupportCaseRequest)=service.update(id,request)
}
