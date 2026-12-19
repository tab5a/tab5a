package com.tab5a.mobile.feature.discovery.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

// The main shell keeps its tab while a full-screen form (add dish, new post, donate, ...) is open
class MainShellTabTest {

    @Test
    fun `bottom navigation stays strictly 4 tabs without Support for all roles`() {
        val customerTabs = bottomNavTabs(isVendor = false)
        assertEquals(
            listOf(MainShellTab.HOME, MainShellTab.ORDERS, MainShellTab.COMMUNITY, MainShellTab.PROFILE),
            customerTabs
        )
        assertFalse(MainShellTab.SUPPORT in customerTabs)

        val vendorTabs = bottomNavTabs(isVendor = true)
        assertEquals(
            listOf(MainShellTab.HOME, MainShellTab.MY_KITCHEN, MainShellTab.COMMUNITY, MainShellTab.PROFILE),
            vendorTabs
        )
        assertFalse(MainShellTab.SUPPORT in vendorTabs)

        val previewTabs = bottomNavTabs(isVendor = true, isCustomerPreview = true)
        assertEquals(customerTabs, previewTabs)
    }

    @Test
    fun `without a saved tab a vendor starts on My Kitchen and a customer on Home`() {
        assertEquals(MainShellTab.MY_KITCHEN, resolveStartTab(isVendor = true, saved = null))
        assertEquals(MainShellTab.HOME, resolveStartTab(isVendor = false, saved = null))
        assertEquals(MainShellTab.HOME, resolveStartTab(isVendor = true, saved = null, isCustomerPreview = true))
    }

    @Test
    fun `vendor shell redirects legacy Orders tab to My Kitchen`() {
        assertEquals(MainShellTab.MY_KITCHEN, resolveStartTab(isVendor = true, saved = MainShellTab.ORDERS))
        assertEquals(MainShellTab.ORDERS, resolveStartTab(isVendor = true, saved = MainShellTab.ORDERS, isCustomerPreview = true))
    }

    @Test
    fun `closing add dish returns a vendor to My Kitchen`() {
        assertEquals(MainShellTab.MY_KITCHEN, resolveStartTab(isVendor = true, saved = MainShellTab.MY_KITCHEN))
    }

    @Test
    fun `any other saved tab including Support for both roles is kept`() {
        assertEquals(MainShellTab.COMMUNITY, resolveStartTab(isVendor = false, saved = MainShellTab.COMMUNITY))
        assertEquals(MainShellTab.PROFILE, resolveStartTab(isVendor = true, saved = MainShellTab.PROFILE))
        assertEquals(MainShellTab.SUPPORT, resolveStartTab(isVendor = true, saved = MainShellTab.SUPPORT))
        assertEquals(MainShellTab.SUPPORT, resolveStartTab(isVendor = false, saved = MainShellTab.SUPPORT))
    }

    @Test
    fun `a customer or customer-preview vendor is never sent to My Kitchen`() {
        assertEquals(MainShellTab.HOME, resolveStartTab(isVendor = false, saved = MainShellTab.MY_KITCHEN))
        assertEquals(MainShellTab.HOME, resolveStartTab(isVendor = true, saved = MainShellTab.MY_KITCHEN, isCustomerPreview = true))
    }
}
