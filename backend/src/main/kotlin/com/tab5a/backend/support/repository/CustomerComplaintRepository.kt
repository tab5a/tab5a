package com.tab5a.backend.support.repository

import com.tab5a.backend.support.dto.AdminCustomerComplaintDto
import com.tab5a.backend.support.dto.ComplaintCategory
import com.tab5a.backend.support.dto.CustomerComplaintDto
import com.tab5a.backend.support.dto.SupportCaseStatus
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.support.GeneratedKeyHolder
import org.springframework.stereotype.Repository
import java.sql.PreparedStatement
import java.sql.Statement
import java.time.Instant
import java.time.LocalDate

@Repository
class CustomerComplaintRepository(private val jdbc: JdbcTemplate) {
    fun create(customerId: Long, kitchenId: Long, category: ComplaintCategory, description: String): Long {
        val key = GeneratedKeyHolder()
        jdbc.update({ connection ->
            connection.prepareStatement(
                "INSERT INTO customer_kitchen_complaints (customer_id, kitchen_id, category, description) VALUES (?, ?, ?, ?)",
                Statement.RETURN_GENERATED_KEYS
            ).apply {
                setLong(1, customerId)
                setLong(2, kitchenId)
                setString(3, category.name)
                setString(4, description.trim())
            }
        }, key)
        return key.key?.toLong() ?: error("Complaint insert did not return an id")
    }

    fun findForCustomer(customerId: Long, page: Int, size: Int): List<CustomerComplaintDto> = jdbc.query(
        """SELECT c.id,c.kitchen_id,k.name kitchen_name,c.category,c.description,c.status,c.admin_response,c.created_at,c.updated_at
           FROM customer_kitchen_complaints c JOIN kitchens k ON k.id=c.kitchen_id
           WHERE c.customer_id=? ORDER BY c.created_at DESC,c.id DESC LIMIT ? OFFSET ?""",
        { r, _ -> CustomerComplaintDto(r.getLong("id"),r.getLong("kitchen_id"),r.getString("kitchen_name"),ComplaintCategory.valueOf(r.getString("category")),r.getString("description"),SupportCaseStatus.valueOf(r.getString("status")),r.getString("admin_response"),r.getTimestamp("created_at").toInstant(),r.getTimestamp("updated_at").toInstant()) },
        customerId,size,page.toLong()*size
    )

    fun countForCustomer(customerId: Long): Long = jdbc.queryForObject(
        "SELECT COUNT(*) FROM customer_kitchen_complaints WHERE customer_id=?", Long::class.java, customerId
    ) ?: 0L

    fun findCustomerComplaint(customerId: Long, id: Long): CustomerComplaintDto? = findCustomerPageQuery(
        "c.customer_id=? AND c.id=?", listOf(customerId,id)
    ).firstOrNull()

    fun findAdminComplaints(
        page: Int, size: Int, search: String?, status: SupportCaseStatus?, from: LocalDate?, to: LocalDate?
    ): List<AdminCustomerComplaintDto> {
        val (where, args) = adminWhere(search,status,from,to)
        return jdbc.query(
            """SELECT c.id,c.customer_id,u.name customer_name,u.email customer_email,c.kitchen_id,k.name kitchen_name,
               c.category,c.description,c.status,c.admin_response,c.internal_note,c.created_at,c.updated_at
               FROM customer_kitchen_complaints c JOIN users u ON u.id=c.customer_id JOIN kitchens k ON k.id=c.kitchen_id
               $where ORDER BY c.created_at DESC,c.id DESC LIMIT ? OFFSET ?""",
            { r, _ -> adminDto(r) },
            *(args + listOf(size,page.toLong()*size)).toTypedArray()
        )
    }

    fun countAdminComplaints(search: String?, status: SupportCaseStatus?, from: LocalDate?, to: LocalDate?): Long {
        val (where,args)=adminWhere(search,status,from,to)
        return jdbc.queryForObject("SELECT COUNT(*) FROM customer_kitchen_complaints c JOIN users u ON u.id=c.customer_id JOIN kitchens k ON k.id=c.kitchen_id $where",Long::class.java,*args.toTypedArray()) ?: 0L
    }

    fun findAdminComplaint(id: Long): AdminCustomerComplaintDto? = jdbc.query(
        """SELECT c.id,c.customer_id,u.name customer_name,u.email customer_email,c.kitchen_id,k.name kitchen_name,
           c.category,c.description,c.status,c.admin_response,c.internal_note,c.created_at,c.updated_at
           FROM customer_kitchen_complaints c JOIN users u ON u.id=c.customer_id JOIN kitchens k ON k.id=c.kitchen_id WHERE c.id=?""",
        { r, _ -> adminDto(r) }, id
    ).firstOrNull()

    fun update(id: Long,status: SupportCaseStatus?,response: String?,note: String?): Boolean {
        val current = jdbc.query("SELECT status,admin_response,internal_note FROM customer_kitchen_complaints WHERE id=?",{r,_-> Triple(r.getString(1),r.getString(2),r.getString(3))},id).firstOrNull() ?: return false
        return jdbc.update("UPDATE customer_kitchen_complaints SET status=?,admin_response=?,internal_note=?,updated_at=? WHERE id=?",status?.name ?: current.first,response ?: current.second,note ?: current.third,java.sql.Timestamp.from(Instant.now()),id)>0
    }

    private fun findCustomerPageQuery(where: String,args: List<Any>) = jdbc.query(
        "SELECT c.id,c.kitchen_id,k.name kitchen_name,c.category,c.description,c.status,c.admin_response,c.created_at,c.updated_at FROM customer_kitchen_complaints c JOIN kitchens k ON k.id=c.kitchen_id WHERE $where",
        {r,_->CustomerComplaintDto(r.getLong("id"),r.getLong("kitchen_id"),r.getString("kitchen_name"),ComplaintCategory.valueOf(r.getString("category")),r.getString("description"),SupportCaseStatus.valueOf(r.getString("status")),r.getString("admin_response"),r.getTimestamp("created_at").toInstant(),r.getTimestamp("updated_at").toInstant())},*args.toTypedArray()
    )

    private fun adminDto(r: java.sql.ResultSet) = AdminCustomerComplaintDto(
        r.getLong("id"),r.getLong("customer_id"),r.getString("customer_name"),r.getString("customer_email"),
        r.getLong("kitchen_id"),r.getString("kitchen_name"),ComplaintCategory.valueOf(r.getString("category")),
        r.getString("description"),SupportCaseStatus.valueOf(r.getString("status")),r.getString("admin_response"),
        r.getString("internal_note"),r.getTimestamp("created_at").toInstant(),r.getTimestamp("updated_at").toInstant()
    )

    private fun adminWhere(search:String?,status:SupportCaseStatus?,from:LocalDate?,to:LocalDate?):Pair<String,List<Any>> {
        val parts=mutableListOf<String>(); val args=mutableListOf<Any>()
        search?.trim()?.takeIf{it.isNotEmpty()}?.let { query -> parts += "(LOWER(u.name) LIKE ? OR LOWER(u.email) LIKE ? OR LOWER(k.name) LIKE ? OR LOWER(c.description) LIKE ?)"; repeat(4){args += "%${query.lowercase()}%"} }
        status?.let{parts += "c.status=?";args += it.name}
        from?.let{parts += "c.created_at>=?";args += java.sql.Timestamp.valueOf(it.atStartOfDay())}
        to?.let{parts += "c.created_at<?";args += java.sql.Timestamp.valueOf(it.plusDays(1).atStartOfDay())}
        return (if(parts.isEmpty()) "" else "WHERE "+parts.joinToString(" AND ")) to args
    }
}
