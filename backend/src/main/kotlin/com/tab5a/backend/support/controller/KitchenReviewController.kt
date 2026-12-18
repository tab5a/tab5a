package com.tab5a.backend.support.controller

import com.tab5a.backend.security.AuthenticatedUser
import com.tab5a.backend.security.CurrentUser
import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.support.dto.*
import com.tab5a.backend.support.service.KitchenReviewService
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.*
import org.springframework.web.server.ResponseStatusException
import java.time.LocalDate

@RestController
class KitchenReviewController(private val service:KitchenReviewService){
    @GetMapping("/api/kitchens/{kitchenId}/reviews")
    fun list(@PathVariable kitchenId:Long,@RequestParam(defaultValue="0") page:Int,@RequestParam(defaultValue="20") size:Int,@CurrentUser user:AuthenticatedUser?)=service.list(kitchenId,user?.takeIf{it.role==Role.CUSTOMER||it.role==Role.VENDOR}?.userId,page,size)

    @PostMapping("/api/kitchens/{kitchenId}/reviews")
    @PreAuthorize("hasAnyRole('CUSTOMER', 'VENDOR')")
    fun submit(@PathVariable kitchenId:Long,@Valid @RequestBody request:SubmitKitchenReviewRequest,@CurrentUser user:AuthenticatedUser?)=service.submit(kitchenId,requireId(user),request)

    @PutMapping("/api/customer/reviews/{id}")
    @PreAuthorize("hasAnyRole('CUSTOMER', 'VENDOR')")
    fun update(@PathVariable id:Long,@Valid @RequestBody request:UpdateKitchenReviewRequest,@CurrentUser user:AuthenticatedUser?)=service.update(requireId(user),id,request)

    @DeleteMapping("/api/customer/reviews/{id}")
    @PreAuthorize("hasAnyRole('CUSTOMER', 'VENDOR')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun delete(@PathVariable id:Long,@CurrentUser user:AuthenticatedUser?){service.delete(requireId(user),id)}

    private fun requireId(user:AuthenticatedUser?)=user?.userId?:throw ResponseStatusException(HttpStatus.UNAUTHORIZED,"User not authenticated")
}

@RestController
@PreAuthorize("hasAnyRole('CUSTOMER', 'VENDOR')")
@RequestMapping("/api/customer/kitchens/{kitchenId}/review-eligibility")
class KitchenReviewEligibilityController(private val service:KitchenReviewService){
    @GetMapping fun get(@PathVariable kitchenId:Long,@CurrentUser user:AuthenticatedUser?)=service.eligibility(kitchenId,user?.userId?:throw ResponseStatusException(HttpStatus.UNAUTHORIZED,"User not authenticated"))
}

@RestController
@PreAuthorize("hasRole('ADMIN')")
@RequestMapping("/api/admin/kitchen-reviews")
class AdminKitchenReviewController(private val service:KitchenReviewService){
    @GetMapping fun list(@RequestParam(defaultValue="0") page:Int,@RequestParam(defaultValue="20") size:Int,@RequestParam(required=false) search:String?,@RequestParam(required=false) rating:Int?,@RequestParam(required=false) fromDate:LocalDate?,@RequestParam(required=false) toDate:LocalDate?)=service.adminList(page,size,search,rating,fromDate,toDate)
}
