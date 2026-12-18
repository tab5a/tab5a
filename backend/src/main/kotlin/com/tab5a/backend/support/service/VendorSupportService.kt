package com.tab5a.backend.support.service

import com.tab5a.backend.support.dto.*
import com.tab5a.backend.support.repository.VendorSupportRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.time.LocalDate

@Service
class VendorSupportService(private val repository:VendorSupportRepository){
    @Transactional fun submit(vendorId:Long,request:SubmitVendorSupportRequest):VendorSupportRequestDto {val id=repository.create(vendorId,request.category,request.description);return getMine(vendorId,id)}
    @Transactional(readOnly=true) fun listMine(vendorId:Long,page:Int,size:Int):SupportPageDto<VendorSupportRequestDto>{val p=page.coerceAtLeast(0);val s=size.coerceIn(1,50);val total=repository.countMine(vendorId);return SupportPageDto(repository.mine(vendorId,p,s),p,s,total,if(total==0L)0 else ((total+s-1)/s).toInt())}
    @Transactional(readOnly=true) fun getMine(vendorId:Long,id:Long)=repository.getMine(vendorId,id)?:throw ResponseStatusException(HttpStatus.NOT_FOUND,"Support request not found")
    @Transactional(readOnly=true) fun listAdmin(page:Int,size:Int,search:String?,status:SupportCaseStatus?,from:LocalDate?,to:LocalDate?):SupportPageDto<AdminVendorSupportRequestDto>{if(from!=null&&to!=null&&from.isAfter(to))throw ResponseStatusException(HttpStatus.BAD_REQUEST,"fromDate must not be after toDate");val p=page.coerceAtLeast(0);val s=size.coerceIn(1,100);val total=repository.countAdmin(search,status,from,to);return SupportPageDto(repository.adminList(p,s,search,status,from,to),p,s,total,if(total==0L)0 else ((total+s-1)/s).toInt())}
    @Transactional(readOnly=true) fun getAdmin(id:Long)=repository.getAdmin(id)?:throw ResponseStatusException(HttpStatus.NOT_FOUND,"Support request not found")
    @Transactional fun update(id:Long,request:UpdateSupportCaseRequest):AdminVendorSupportRequestDto{if(request.status==null&&request.response==null&&request.internalNote==null)throw ResponseStatusException(HttpStatus.BAD_REQUEST,"Provide a status, response, or internal note");if(!repository.update(id,request.status,request.response,request.internalNote))throw ResponseStatusException(HttpStatus.NOT_FOUND,"Support request not found");return getAdmin(id)}
}
