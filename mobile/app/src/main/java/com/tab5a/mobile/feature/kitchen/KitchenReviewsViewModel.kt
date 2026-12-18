package com.tab5a.mobile.feature.kitchen

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tab5a.mobile.core.network.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class KitchenReviewsState(val kitchenId:Long?=null,val summary:KitchenReviewPageDto?=null,val eligibility:ReviewEligibilityDto?=null,val isLoading:Boolean=false,val isSaving:Boolean=false,val error:String?=null,val message:String?=null)
class KitchenReviewsViewModel(private val api:KitchenReviewsApi=ApiClient.kitchenReviewsApi):ViewModel(){
    private val mutableState=MutableStateFlow(KitchenReviewsState());val state=mutableState.asStateFlow()
    fun load(kitchenId:Long,showLoading:Boolean=true){viewModelScope.launch{mutableState.update{it.copy(kitchenId=kitchenId,isLoading=showLoading,error=null)};try{val reviews=api.list(kitchenId);val eligibility=try{api.eligibility(kitchenId)}catch(_:Exception){null};mutableState.update{it.copy(kitchenId=kitchenId,summary=reviews,eligibility=eligibility,isLoading=false)}}catch(e:CancellationException){throw e}catch(e:Exception){mutableState.update{it.copy(isLoading=false,error="Could not load reviews. Retry.")}}}}
    fun submit(kitchenId:Long,orderId:Long,rating:Int,text:String){viewModelScope.launch{mutableState.update{it.copy(isSaving=true,error=null,message=null)};try{api.submit(kitchenId,SubmitKitchenReviewRequestDto(orderId,rating,text.takeIf{it.isNotBlank()}));load(kitchenId,false);mutableState.update{it.copy(isSaving=false,message="Review submitted")}}catch(e:CancellationException){throw e}catch(e:Exception){mutableState.update{it.copy(isSaving=false,error="Could not submit the review. Check order eligibility and retry.")}}}}
    fun update(kitchenId:Long,reviewId:Long,rating:Int,text:String){viewModelScope.launch{mutableState.update{it.copy(isSaving=true,error=null)};try{api.update(reviewId,UpdateKitchenReviewRequestDto(rating,text.takeIf{it.isNotBlank()}));load(kitchenId,false);mutableState.update{it.copy(isSaving=false,message="Review updated")}}catch(e:CancellationException){throw e}catch(e:Exception){mutableState.update{it.copy(isSaving=false,error="Could not update the review. Retry.")}}}}
    fun delete(kitchenId:Long,reviewId:Long){viewModelScope.launch{mutableState.update{it.copy(isSaving=true,error=null)};try{api.delete(reviewId);load(kitchenId,false);mutableState.update{it.copy(isSaving=false,message="Review deleted")}}catch(e:CancellationException){throw e}catch(e:Exception){mutableState.update{it.copy(isSaving=false,error="Could not delete the review. Retry.")}}}}
}
