package com.tab5a.mobile.data.repository

import com.tab5a.mobile.core.network.VendorEarningsApi
import com.tab5a.mobile.core.network.VendorEarningsSummaryDto

open class VendorEarningsRepository(
    private val vendorEarningsApi: VendorEarningsApi
) {
    open suspend fun getSummary(): VendorEarningsSummaryDto =
        vendorEarningsApi.getSummary()
}
