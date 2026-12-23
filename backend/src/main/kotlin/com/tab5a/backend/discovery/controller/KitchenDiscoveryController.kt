package com.tab5a.backend.discovery.controller

import com.tab5a.backend.discovery.dto.KitchenDetailsResponse
import com.tab5a.backend.discovery.dto.KitchenMenuResponse
import com.tab5a.backend.discovery.dto.PopularKitchensPageResponse
import com.tab5a.backend.discovery.service.KitchenDetailsService
import com.tab5a.backend.discovery.service.KitchenDiscoveryService
import com.tab5a.backend.discovery.service.KitchenMenuService
import com.tab5a.backend.security.AuthenticatedUser
import com.tab5a.backend.security.CurrentUser
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/kitchens")
class KitchenDiscoveryController(
    private val kitchenDiscoveryService: KitchenDiscoveryService,
    private val kitchenDetailsService: KitchenDetailsService,
    private val kitchenMenuService: KitchenMenuService
) {

    @GetMapping("/popular")
    fun getPopularKitchens(
        @RequestParam(required = false) category: String?,
        @RequestParam(required = false) query: String?,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "10") size: Int
    ): ResponseEntity<PopularKitchensPageResponse> {
        return ResponseEntity.ok(
            kitchenDiscoveryService.getPopularKitchens(
                category = category,
                query = query,
                page = page,
                size = size
            )
        )
    }

    /**
     * Public kitchen profile with a delivery quote. lat/lng are the customer's location and are optional:
     * without them the quote carries only the base fee.
     */
    @GetMapping("/{id}")
    fun getKitchenDetails(
        @PathVariable id: Long,
        @RequestParam(required = false) lat: Double?,
        @RequestParam(required = false) lng: Double?,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<KitchenDetailsResponse> {
        return ResponseEntity.ok(kitchenDetailsService.getKitchenDetails(id, lat, lng, currentUser?.userId))
    }

    /** Public kitchen menu grouped into sections (KIT-02). 404 when the kitchen is missing or inactive. */
    @GetMapping("/{id}/menu")
    fun getKitchenMenu(@PathVariable id: Long): ResponseEntity<KitchenMenuResponse> {
        return ResponseEntity.ok(kitchenMenuService.getKitchenMenu(id))
    }
}
