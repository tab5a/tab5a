package com.tab5a.backend.menu.model

import jakarta.persistence.*
import java.time.Instant

@Entity
@Table(
    name = "menu_categories",
    uniqueConstraints = [UniqueConstraint(name = "uk_vendor_category", columnNames = ["vendor_id", "name"])]
)
class MenuCategory(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0,

    @Column(name = "vendor_id", nullable = false)
    val vendorId: Long,

    @Column(nullable = false, length = 60)
    var name: String,

    @Column(name = "created_at", nullable = false, updatable = false)
    val createdAt: Instant = Instant.now()
)
