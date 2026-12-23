package com.tab5a.backend.support.repository

import com.tab5a.backend.support.dto.AdminKitchenReviewDto
import com.tab5a.backend.support.dto.KitchenReviewDto
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.support.GeneratedKeyHolder
import org.springframework.stereotype.Repository
import java.sql.Statement
import java.time.LocalDate

data class KitchenReviewSummary(val averageRating:Double,val reviewCount:Long,val reviews:List<KitchenReviewDto>)

@Repository
class KitchenReviewRepository(private val jdbc:JdbcTemplate) {
    fun activeKitchen(kitchenId:Long)=jdbc.queryForObject("SELECT COUNT(*) FROM kitchens WHERE id=? AND is_active=TRUE",Int::class.java,kitchenId)?.let{it>0}?:false

    fun summary(kitchenId:Long,customerId:Long?,page:Int,size:Int):KitchenReviewSummary {
        val aggregate=jdbc.queryForMap("SELECT COALESCE(AVG(rating),0) average_rating,COUNT(*) review_count FROM kitchen_reviews WHERE kitchen_id=?",kitchenId)
        val reviews=jdbc.query(
            """SELECT r.id,u.name customer_name,r.rating,r.review_text,r.created_at,r.updated_at,
               CASE WHEN ? IS NOT NULL AND r.customer_id=? THEN TRUE ELSE FALSE END is_mine
               FROM kitchen_reviews r JOIN users u ON u.id=r.customer_id WHERE r.kitchen_id=?
               ORDER BY r.created_at DESC,r.id DESC LIMIT ? OFFSET ?""",
            {r,_->KitchenReviewDto(r.getLong("id"),r.getString("customer_name"),r.getInt("rating"),r.getString("review_text"),r.getTimestamp("created_at").toInstant(),r.getTimestamp("updated_at").toInstant(),r.getBoolean("is_mine"))},
            customerId,customerId,kitchenId,size,page.toLong()*size
        )
        return KitchenReviewSummary((aggregate["average_rating"] as Number).toDouble(),(aggregate["review_count"] as Number).toLong(),reviews)
    }

    fun eligibleOrders(kitchenId:Long,customerId:Long):List<Long> = jdbc.query(
        """SELECT o.id FROM orders o JOIN kitchens k ON k.owner_user_id=o.vendor_id
           WHERE k.id=? AND o.user_id=? AND o.status='DELIVERED'
           AND NOT EXISTS (SELECT 1 FROM kitchen_reviews r WHERE r.order_id=o.id)
           ORDER BY COALESCE(o.delivered_at,o.updated_at) DESC,o.id DESC""",
        {r,_->r.getLong(1)},kitchenId,customerId
    )
    fun orderAlreadyReviewed(orderId:Long)=jdbc.queryForObject("SELECT COUNT(*) FROM kitchen_reviews WHERE order_id=?",Int::class.java,orderId)?.let{it>0}?:false

    fun insert(kitchenId:Long,customerId:Long,orderId:Long,rating:Int,text:String?):Long {
        val key=GeneratedKeyHolder()
        jdbc.update({ c -> c.prepareStatement("INSERT INTO kitchen_reviews(kitchen_id,customer_id,order_id,rating,review_text) VALUES(?,?,?,?,?)",Statement.RETURN_GENERATED_KEYS).apply{setLong(1,kitchenId);setLong(2,customerId);setLong(3,orderId);setInt(4,rating);setString(5,text?.trim()?.takeIf{it.isNotEmpty()})} },key)
        refreshAggregate(kitchenId)
        return key.key!!.toLong()
    }

    fun update(reviewId:Long,customerId:Long,rating:Int,text:String?):Long? {
        val kitchenId=jdbc.query("SELECT kitchen_id FROM kitchen_reviews WHERE id=? AND customer_id=?",{r,_->r.getLong(1)},reviewId,customerId).firstOrNull()?:return null
        jdbc.update("UPDATE kitchen_reviews SET rating=?,review_text=?,updated_at=CURRENT_TIMESTAMP(6) WHERE id=? AND customer_id=?",rating,text?.trim()?.takeIf{it.isNotEmpty()},reviewId,customerId)
        refreshAggregate(kitchenId)
        return kitchenId
    }

    fun delete(reviewId:Long,customerId:Long):Boolean {
        val kitchenId=jdbc.query("SELECT kitchen_id FROM kitchen_reviews WHERE id=? AND customer_id=?",{r,_->r.getLong(1)},reviewId,customerId).firstOrNull()?:return false
        val deleted=jdbc.update("DELETE FROM kitchen_reviews WHERE id=? AND customer_id=?",reviewId,customerId)>0
        if(deleted) refreshAggregate(kitchenId)
        return deleted
    }

    fun findAdmin(page:Int,size:Int,search:String?,rating:Int?,from:LocalDate?,to:LocalDate?):List<AdminKitchenReviewDto>{
        val (where,args)=adminWhere(search,rating,from,to)
        return jdbc.query("""SELECT r.id,r.kitchen_id,k.name kitchen_name,k.owner_user_id vendor_id,v.name vendor_name,
            r.customer_id,c.name customer_name,r.order_id,r.rating,r.review_text,r.created_at,r.updated_at
            FROM kitchen_reviews r JOIN kitchens k ON k.id=r.kitchen_id JOIN users v ON v.id=k.owner_user_id
            JOIN users c ON c.id=r.customer_id $where ORDER BY r.created_at DESC,r.id DESC LIMIT ? OFFSET ?""",
            {r,_->adminDto(r)},*(args+listOf(size,page.toLong()*size)).toTypedArray())
    }
    fun countAdmin(search:String?,rating:Int?,from:LocalDate?,to:LocalDate?):Long {val(where,args)=adminWhere(search,rating,from,to);return jdbc.queryForObject("SELECT COUNT(*) FROM kitchen_reviews r JOIN kitchens k ON k.id=r.kitchen_id JOIN users v ON v.id=k.owner_user_id JOIN users c ON c.id=r.customer_id $where",Long::class.java,*args.toTypedArray())?:0L}

    private fun refreshAggregate(kitchenId:Long){jdbc.update("UPDATE kitchens SET rating=COALESCE((SELECT AVG(rating) FROM kitchen_reviews WHERE kitchen_id=?),0),rating_count=(SELECT COUNT(*) FROM kitchen_reviews WHERE kitchen_id=?) WHERE id=?",kitchenId,kitchenId,kitchenId)}
    private fun adminDto(r:java.sql.ResultSet)=AdminKitchenReviewDto(r.getLong("id"),r.getLong("kitchen_id"),r.getString("kitchen_name"),r.getLong("vendor_id"),r.getString("vendor_name"),r.getLong("customer_id"),r.getString("customer_name"),r.getLong("order_id"),r.getInt("rating"),r.getString("review_text"),r.getTimestamp("created_at").toInstant(),r.getTimestamp("updated_at").toInstant())
    private fun adminWhere(search:String?,rating:Int?,from:LocalDate?,to:LocalDate?):Pair<String,List<Any>>{val p=mutableListOf<String>();val a=mutableListOf<Any>();search?.trim()?.takeIf{it.isNotEmpty()}?.let{q->p+="(LOWER(k.name) LIKE ? OR LOWER(v.name) LIKE ? OR LOWER(c.name) LIKE ?)";repeat(3){a+="%${q.lowercase()}%"}};rating?.let{p+="r.rating=?";a+=it};from?.let{p+="r.created_at>=?";a+=java.sql.Timestamp.valueOf(it.atStartOfDay())};to?.let{p+="r.created_at<?";a+=java.sql.Timestamp.valueOf(it.plusDays(1).atStartOfDay())};return (if(p.isEmpty())"" else "WHERE "+p.joinToString(" AND ")) to a}
}
