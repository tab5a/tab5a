package com.tab5a.backend.discovery.controller

import com.tab5a.backend.discovery.dto.PopularKitchenResponse
import com.tab5a.backend.discovery.service.KitchenDiscoveryService
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/kitchens")
class KitchenDiscoveryController(
    private val kitchenDiscoveryService: KitchenDiscoveryService
) {

    @GetMapping("/popular")
    fun getPopularKitchens(
        @RequestParam(required = false) category: String?,
        @RequestParam(required = false) query: String?,
        @RequestParam(defaultValue = "50") limit: Int
    ): ResponseEntity<List<PopularKitchenResponse>> {
        return ResponseEntity.ok(
            kitchenDiscoveryService.getPopularKitchens(
                category = category,
                query = query,
                limit = limit
            )
        )
    }
}
