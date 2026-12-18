package com.tab5a.backend.discovery.service

import com.tab5a.backend.discovery.dto.PopularKitchenResponse
import com.tab5a.backend.discovery.dto.PopularKitchensPageResponse
import com.tab5a.backend.discovery.repository.KitchenRepository
import com.tab5a.backend.image.service.ImageStorageService
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock

@Service
class KitchenDiscoveryService(
    private val kitchenRepository: KitchenRepository,
    // availability depends on "now"; tests pass a fixed clock
    private val clock: Clock = Clock.systemUTC(),
    private val imageStorageService: ImageStorageService? = null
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

        val now = clock.instant()
        // closed and busy kitchens stay in the list; the app greys them out
        return PopularKitchensPageResponse(
            content = kitchenPage.content.map {
                PopularKitchenResponse.from(
                    it,
                    KitchenAvailability.evaluate(it, now),
                    imageStorageService?.resolveUrl(it.imageUrl) ?: it.imageUrl
                )
            },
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
