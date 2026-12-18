package com.tab5a.mobile.feature.checkout

/** What the phone field shows after an edit, and where its caret goes. */
data class FormattedPhoneInput(val text: String, val caret: Int)

/**
 * The checkout phone field shows an Egyptian mobile number as "010 123 456 78" while it keeps only the digits.
 * The caret is placed by counting digits, so typing or editing in the middle doesn't make it jump.
 */
object PhoneInputFormatting {

    /** Digits only, in local format: "2010…" and "+20 10…" become "010…", and a missing leading 0 is added. */
    fun toLocalDigits(digits: String): String = when {
        digits.isEmpty() -> ""
        digits.startsWith("20") -> "0${digits.substring(2)}"
        digits.startsWith("0") -> digits
        else -> "0$digits"
    }

    /** "01012345678" -> "010 123 456 78". */
    fun group(localDigits: String): String {
        if (localDigits.length <= 3) return localDigits
        return localDigits.substring(0, 3) + " " + localDigits.substring(3).chunked(3).joinToString(" ")
    }

    /** What the field shows for these digits (the same text the ViewModel keeps). */
    fun formatDigits(digits: String): String = group(toLocalDigits(digits.filter(Char::isDigit)))

    /**
     * Formats what the keyboard produced ([raw], with the caret at [caret]) and puts the caret after the same
     * digit it was after before: typing at the end stays at the end, and an edit in the middle stays in the middle.
     */
    fun format(raw: String, caret: Int): FormattedPhoneInput {
        val digits = raw.filter(Char::isDigit)
        val local = toLocalDigits(digits)
        val text = group(local)
        if (text.isEmpty()) return FormattedPhoneInput("", 0)

        val position = caret.coerceIn(0, raw.length)
        if (position >= raw.length) return FormattedPhoneInput(text, text.length)

        // digits before the caret, moved by the digits the local format added or removed ("1…" -> "01…", "20…" -> "0…")
        val digitsBefore = (raw.substring(0, position).count(Char::isDigit) + (local.length - digits.length))
            .coerceIn(0, local.length)
        if (digitsBefore == 0) return FormattedPhoneInput(text, 0)

        var seen = 0
        for (i in text.indices) {
            if (text[i].isDigit() && ++seen == digitsBefore) return FormattedPhoneInput(text, i + 1)
        }
        return FormattedPhoneInput(text, text.length)
    }
}
