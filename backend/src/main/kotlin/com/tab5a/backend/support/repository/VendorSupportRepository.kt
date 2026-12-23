package com.tab5a.backend.support.repository

import com.tab5a.backend.support.dto.*
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.support.GeneratedKeyHolder
import org.springframework.stereotype.Repository
import java.sql.Statement
import java.time.Instant
import java.time.LocalDate

@Repository
class VendorSupportRepository(private val jdbc:JdbcTemplate){
    fun create(vendorId:Long,category:VendorSupportCategory,description:String):Long{val key=GeneratedKeyHolder();jdbc.update({c->c.prepareStatement("INSERT INTO vendor_support_requests(vendor_id,category,description) VALUES(?,?,?)",Statement.RETURN_GENERATED_KEYS).apply{setLong(1,vendorId);setString(2,category.name);setString(3,description.trim())}},key);return key.key!!.toLong()}
    fun mine(vendorId:Long,page:Int,size:Int)=jdbc.query("SELECT id,category,description,status,admin_response,created_at,updated_at FROM vendor_support_requests WHERE vendor_id=? ORDER BY created_at DESC,id DESC LIMIT ? OFFSET ?",{r,_->vendorDto(r)},vendorId,size,page.toLong()*size)
    fun countMine(vendorId:Long)=jdbc.queryForObject("SELECT COUNT(*) FROM vendor_support_requests WHERE vendor_id=?",Long::class.java,vendorId)?:0L
    fun getMine(vendorId:Long,id:Long)=jdbc.query("SELECT id,category,description,status,admin_response,created_at,updated_at FROM vendor_support_requests WHERE vendor_id=? AND id=?",{r,_->vendorDto(r)},vendorId,id).firstOrNull()
    fun adminList(page:Int,size:Int,search:String?,status:SupportCaseStatus?,from:LocalDate?,to:LocalDate?):List<AdminVendorSupportRequestDto>{val(w,a)=where(search,status,from,to);return jdbc.query("SELECT s.id,s.vendor_id,u.name vendor_name,u.email vendor_email,s.category,s.description,s.status,s.admin_response,s.internal_note,s.created_at,s.updated_at FROM vendor_support_requests s JOIN users u ON u.id=s.vendor_id $w ORDER BY s.created_at DESC,s.id DESC LIMIT ? OFFSET ?",{r,_->adminDto(r)},*(a+listOf(size,page.toLong()*size)).toTypedArray())}
    fun countAdmin(search:String?,status:SupportCaseStatus?,from:LocalDate?,to:LocalDate?):Long{val(w,a)=where(search,status,from,to);return jdbc.queryForObject("SELECT COUNT(*) FROM vendor_support_requests s JOIN users u ON u.id=s.vendor_id $w",Long::class.java,*a.toTypedArray())?:0L}
    fun getAdmin(id:Long)=jdbc.query("SELECT s.id,s.vendor_id,u.name vendor_name,u.email vendor_email,s.category,s.description,s.status,s.admin_response,s.internal_note,s.created_at,s.updated_at FROM vendor_support_requests s JOIN users u ON u.id=s.vendor_id WHERE s.id=?",{r,_->adminDto(r)},id).firstOrNull()
    fun update(id:Long,status:SupportCaseStatus?,response:String?,note:String?):Boolean{val old=getAdmin(id)?:return false;return jdbc.update("UPDATE vendor_support_requests SET status=?,admin_response=?,internal_note=?,updated_at=? WHERE id=?",status?.name?:old.status,response?:old.response,note?:old.internalNote,java.sql.Timestamp.from(Instant.now()),id)>0}
    private fun vendorDto(r:java.sql.ResultSet)=VendorSupportRequestDto(r.getLong("id"),VendorSupportCategory.valueOf(r.getString("category")),r.getString("description"),SupportCaseStatus.valueOf(r.getString("status")),r.getString("admin_response"),r.getTimestamp("created_at").toInstant(),r.getTimestamp("updated_at").toInstant())
    private fun adminDto(r:java.sql.ResultSet)=AdminVendorSupportRequestDto(r.getLong("id"),r.getLong("vendor_id"),r.getString("vendor_name"),r.getString("vendor_email"),VendorSupportCategory.valueOf(r.getString("category")),r.getString("description"),SupportCaseStatus.valueOf(r.getString("status")),r.getString("admin_response"),r.getString("internal_note"),r.getTimestamp("created_at").toInstant(),r.getTimestamp("updated_at").toInstant())
    private fun where(search:String?,status:SupportCaseStatus?,from:LocalDate?,to:LocalDate?):Pair<String,List<Any>>{val p=mutableListOf<String>();val a=mutableListOf<Any>();search?.trim()?.takeIf{it.isNotEmpty()}?.let{q->p+="(LOWER(u.name) LIKE ? OR LOWER(u.email) LIKE ? OR LOWER(s.description) LIKE ?)";repeat(3){a+="%${q.lowercase()}%"}};status?.let{p+="s.status=?";a+=it.name};from?.let{p+="s.created_at>=?";a+=java.sql.Timestamp.valueOf(it.atStartOfDay())};to?.let{p+="s.created_at<?";a+=java.sql.Timestamp.valueOf(it.plusDays(1).atStartOfDay())};return(if(p.isEmpty())"" else "WHERE "+p.joinToString(" AND ")) to a}
}
