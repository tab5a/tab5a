package com.tab5a.backend.discovery.service

import com.tab5a.backend.discovery.dto.PopularKitchenResponse
import com.tab5a.backend.discovery.repository.KitchenRepository
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class KitchenDiscoveryService(
    private val kitchenRepository: KitchenRepository
) {

    @Transactional(readOnly = true)
    fun getPopularKitchens(
        category: String? = null,
        query: String? = null,
        limit: Int = 10
    ): List<PopularKitchenResponse> {
        val boundedLimit = limit.coerceIn(1, MAX_POPULAR_LIMIT)
        val pageable = PageRequest.of(0, boundedLimit)
        val normalizedCategory = category?.trim()?.takeIf {
            it.isNotEmpty() && !it.equals("all", ignoreCase = true)
        }
        val normalizedQuery = query?.trim()?.takeIf { it.isNotEmpty() }

        return kitchenRepository.findPopularKitchens(
            category = normalizedCategory,
            searchQuery = normalizedQuery,
            pageable = pageable
        ).map(PopularKitchenResponse::from)
    }

    companion object {
        const val MAX_POPULAR_LIMIT = 50
    }
}
