package com.tab5a.backend.support.service

import com.tab5a.backend.discovery.repository.KitchenRepository
import com.tab5a.backend.support.dto.*
import com.tab5a.backend.support.repository.KitchenReviewRepository
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.time.LocalDate

@Service
class KitchenReviewService(private val reviews:KitchenReviewRepository,private val kitchens:KitchenRepository){
    @Transactional(readOnly=true)
    fun list(kitchenId:Long,customerId:Long?,page:Int,size:Int):KitchenReviewPageDto {
        if(!reviews.activeKitchen(kitchenId))throw ResponseStatusException(HttpStatus.NOT_FOUND,"Kitchen not found")
        val p=page.coerceAtLeast(0);val s=size.coerceIn(1,50);val result=reviews.summary(kitchenId,customerId,p,s)
        return KitchenReviewPageDto(kitchenId,result.averageRating,result.reviewCount,p,s,if(result.reviewCount==0L)0 else ((result.reviewCount+s-1)/s).toInt(),result.reviews)
    }
    @Transactional(readOnly=true)
    fun eligibility(kitchenId:Long,customerId:Long):ReviewEligibilityDto {
        if(!reviews.activeKitchen(kitchenId))throw ResponseStatusException(HttpStatus.NOT_FOUND,"Kitchen not found")
        if(kitchens.findByIdAndIsActiveTrue(kitchenId).map{it.ownerUserId==customerId}.orElse(false)) {
            return ReviewEligibilityDto(emptyList(),emptyList())
        }
        val own=reviews.summary(kitchenId,customerId,0,50).reviews.filter{it.isMine}
        return ReviewEligibilityDto(reviews.eligibleOrders(kitchenId,customerId),own)
    }
    @Transactional
    fun submit(kitchenId:Long,customerId:Long,request:SubmitKitchenReviewRequest):KitchenReviewPageDto {
        if(!reviews.activeKitchen(kitchenId))throw ResponseStatusException(HttpStatus.NOT_FOUND,"Kitchen not found")
        if(kitchens.findByIdAndIsActiveTrue(kitchenId).map{it.ownerUserId==customerId}.orElse(false)) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN,"You cannot review your own kitchen")
        }
        if(request.orderId !in reviews.eligibleOrders(kitchenId,customerId)) {
            if(reviews.orderAlreadyReviewed(request.orderId)) throw ResponseStatusException(HttpStatus.CONFLICT,"This order has already been reviewed")
            throw ResponseStatusException(HttpStatus.FORBIDDEN,"A delivered order from this kitchen is required to write a review")
        }
        try { reviews.insert(kitchenId,customerId,request.orderId,request.rating,request.reviewText) }
        catch(_:DataIntegrityViolationException){throw ResponseStatusException(HttpStatus.CONFLICT,"This order has already been reviewed")}
        return list(kitchenId,customerId,0,50)
    }
    @Transactional
    fun update(customerId:Long,id:Long,request:UpdateKitchenReviewRequest):KitchenReviewPageDto {
        val kitchenId=reviews.update(id,customerId,request.rating,request.reviewText)?:throw ResponseStatusException(HttpStatus.NOT_FOUND,"Review not found")
        return list(kitchenId,customerId,0,50)
    }
    @Transactional
    fun delete(customerId:Long,id:Long){if(!reviews.delete(id,customerId))throw ResponseStatusException(HttpStatus.NOT_FOUND,"Review not found")}
    @Transactional(readOnly=true)
    fun adminList(page:Int,size:Int,search:String?,rating:Int?,from:LocalDate?,to:LocalDate?):SupportPageDto<AdminKitchenReviewDto>{
        if(from!=null&&to!=null&&from.isAfter(to))throw ResponseStatusException(HttpStatus.BAD_REQUEST,"fromDate must not be after toDate")
        if(rating!=null&&rating !in 1..5)throw ResponseStatusException(HttpStatus.BAD_REQUEST,"rating must be between 1 and 5")
        val p=page.coerceAtLeast(0);val s=size.coerceIn(1,100);val total=reviews.countAdmin(search,rating,from,to)
        return SupportPageDto(reviews.findAdmin(p,s,search,rating,from,to),p,s,total,if(total==0L)0 else ((total+s-1)/s).toInt())
    }
}
