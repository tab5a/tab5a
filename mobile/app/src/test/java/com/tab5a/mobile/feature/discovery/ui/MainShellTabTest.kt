package com.tab5a.mobile.feature.discovery.ui

import org.junit.Assert.assertEquals
import org.junit.Test

// the main shell keeps its tab while a full-screen form (add dish, new post, ...) is open
class MainShellTabTest {

    @Test
    fun `without a saved tab a kitchen starts on Orders and a customer on Home`() {
        assertEquals(MainShellTab.ORDERS, resolveStartTab(isVendor = true, saved = null))
        assertEquals(MainShellTab.HOME, resolveStartTab(isVendor = false, saved = null))
    }

    @Test
    fun `closing add dish returns a kitchen to My Kitchen, not Orders`() {
        assertEquals(MainShellTab.MY_KITCHEN, resolveStartTab(isVendor = true, saved = MainShellTab.MY_KITCHEN))
    }

    @Test
    fun `any other saved tab is kept`() {
        assertEquals(MainShellTab.COMMUNITY, resolveStartTab(isVendor = false, saved = MainShellTab.COMMUNITY))
        assertEquals(MainShellTab.PROFILE, resolveStartTab(isVendor = true, saved = MainShellTab.PROFILE))
        assertEquals(MainShellTab.SUPPORT, resolveStartTab(isVendor = true, saved = MainShellTab.SUPPORT))
    }

    @Test
    fun `a customer is never sent to My Kitchen`() {
        assertEquals(MainShellTab.HOME, resolveStartTab(isVendor = false, saved = MainShellTab.MY_KITCHEN))
    }
}
