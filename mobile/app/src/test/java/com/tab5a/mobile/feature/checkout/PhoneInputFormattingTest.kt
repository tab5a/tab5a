package com.tab5a.mobile.feature.checkout

import org.junit.Assert.assertEquals
import org.junit.Test

// the checkout phone field: "010 123 456 78" with the caret staying where the customer is typing
class PhoneInputFormattingTest {

    private fun format(raw: String, caret: Int = raw.length) = PhoneInputFormatting.format(raw, caret)

    @Test
    fun `typing at the end keeps the caret at the end, also after the first space`() {
        assertEquals(FormattedPhoneInput("010", 3), format("010"))
        // the 4th digit adds a space: the caret must land after the digit, not before it
        assertEquals(FormattedPhoneInput("010 1", 5), format("0101"))
        assertEquals(FormattedPhoneInput("010 123 4", 9), format("010 1234"))
        assertEquals(FormattedPhoneInput("010 123 456 78", 14), format("01012345678"))
    }

    @Test
    fun `an edit in the middle keeps the caret after the same digit`() {
        // "010 123" with a 9 typed after the first 1: caret was after "010 19" -> still after the 9
        assertEquals(FormattedPhoneInput("010 192 3", 6), format("010 1923", caret = 6))
        // the 2 deleted from "010 123 456 78": the caret stays after "010 1"
        assertEquals(FormattedPhoneInput("010 134 567 8", 5), format("010 13 456 78", caret = 5))
    }

    @Test
    fun `deleting the last digit lands the caret at the end`() {
        assertEquals(FormattedPhoneInput("010", 3), format("010 ", caret = 4))
    }

    @Test
    fun `a number without the leading 0 or with the country code becomes local format`() {
        assertEquals(FormattedPhoneInput("01", 2), format("1"))
        assertEquals(FormattedPhoneInput("010", 3), format("2010"))
        assertEquals(FormattedPhoneInput("010 123 456 78", 14), format("+20 10 123 456 78"))
    }

    @Test
    fun `non digits are dropped and empty stays empty`() {
        assertEquals(FormattedPhoneInput("010 1", 5), format("010-1"))
        assertEquals(FormattedPhoneInput("", 0), format("abc"))
        assertEquals(FormattedPhoneInput("", 0), format(""))
    }

    @Test
    fun `the ViewModel and the field show the same text`() {
        assertEquals("010 123 456 78", PhoneInputFormatting.formatDigits("01012345678"))
        assertEquals("010 123 456 78", PhoneInputFormatting.formatDigits("201012345678"))
        assertEquals("", PhoneInputFormatting.formatDigits(""))
    }
}
