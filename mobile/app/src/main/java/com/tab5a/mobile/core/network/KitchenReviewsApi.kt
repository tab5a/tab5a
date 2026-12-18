package com.tab5a.mobile.core.network

import retrofit2.http.*

data class KitchenReviewDto(val id:Long,val customerName:String,val rating:Int,val reviewText:String?,val createdAt:String,val updatedAt:String,val isMine:Boolean=false)
data class KitchenReviewPageDto(val kitchenId:Long,val averageRating:Double,val reviewCount:Long,val page:Int,val size:Int,val totalPages:Int,val reviews:List<KitchenReviewDto> = emptyList())
data class ReviewEligibilityDto(val eligibleOrderIds:List<Long> = emptyList(),val ownReviews:List<KitchenReviewDto> = emptyList())
data class SubmitKitchenReviewRequestDto(val orderId:Long,val rating:Int,val reviewText:String?=null)
data class UpdateKitchenReviewRequestDto(val rating:Int,val reviewText:String?=null)
data class AdminKitchenReviewDto(val id:Long,val kitchenId:Long,val kitchenName:String,val vendorId:Long,val vendorName:String,val customerId:Long,val customerName:String,val orderId:Long,val rating:Int,val reviewText:String?,val createdAt:String,val updatedAt:String)

interface KitchenReviewsApi {
    @GET("/api/kitchens/{kitchenId}/reviews") suspend fun list(@Path("kitchenId") kitchenId:Long,@Query("page") page:Int=0,@Query("size") size:Int=50):KitchenReviewPageDto
    @GET("/api/customer/kitchens/{kitchenId}/review-eligibility") suspend fun eligibility(@Path("kitchenId") kitchenId:Long):ReviewEligibilityDto
    @POST("/api/kitchens/{kitchenId}/reviews") suspend fun submit(@Path("kitchenId") kitchenId:Long,@Body request:SubmitKitchenReviewRequestDto):KitchenReviewPageDto
    @PUT("/api/customer/reviews/{id}") suspend fun update(@Path("id") id:Long,@Body request:UpdateKitchenReviewRequestDto):KitchenReviewPageDto
    @DELETE("/api/customer/reviews/{id}") suspend fun delete(@Path("id") id:Long)
    @GET("/api/admin/kitchen-reviews") suspend fun adminList(@Query("page") page:Int=0,@Query("size") size:Int=50,@Query("search") search:String?=null,@Query("rating") rating:Int?=null,@Query("fromDate") fromDate:String?=null,@Query("toDate") toDate:String?=null):SupportPageDto<AdminKitchenReviewDto>
}
