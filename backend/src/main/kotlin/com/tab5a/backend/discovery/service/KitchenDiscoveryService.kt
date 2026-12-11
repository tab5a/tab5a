package com.tab5a.backend.discovery.service

import com.tab5a.backend.discovery.dto.PopularKitchenResponse
import com.tab5a.backend.discovery.dto.PopularKitchensPageResponse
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
        page: Int = 0,
        size: Int = 10
    ): PopularKitchensPageResponse {
        val boundedSize = size.coerceIn(1, MAX_POPULAR_LIMIT)
        val boundedPage = page.coerceAtLeast(0)
        val pageable = PageRequest.of(boundedPage, boundedSize)
        val normalizedCategory = category?.trim()?.takeIf {
            it.isNotEmpty() && !it.equals("all", ignoreCase = true)
        }
        val normalizedQuery = query?.trim()?.takeIf { it.isNotEmpty() }

        val kitchenPage = kitchenRepository.findPopularKitchens(
            category = normalizedCategory,
            searchQuery = normalizedQuery,
            pageable = pageable
        )

        return PopularKitchensPageResponse(
            content = kitchenPage.content.map(PopularKitchenResponse::from),
            page = kitchenPage.number,
            size = kitchenPage.size,
            totalElements = kitchenPage.totalElements,
            totalPages = kitchenPage.totalPages,
            hasNext = kitchenPage.hasNext()
        )
    }

    companion object {
        const val MAX_POPULAR_LIMIT = 50
    }
}
