package com.tab5a.mobile.core.location

object EgyptLocations {
    val GOVERNORATES: List<String> = listOf(
        "Alexandria",
        "Aswan",
        "Asyut",
        "Beheira",
        "Beni Suef",
        "Cairo",
        "Dakahlia",
        "Damietta",
        "Faiyum",
        "Gharbia",
        "Giza",
        "Ismailia",
        "Kafr El Sheikh",
        "Luxor",
        "Matrouh",
        "Minya",
        "Monufia",
        "New Valley",
        "North Sinai",
        "Port Said",
        "Qalyubia",
        "Qena",
        "Red Sea",
        "Sharqia",
        "Sohag",
        "South Sinai",
        "Suez"
    )

    fun format(area: String?, governorate: String?): String {
        val cleanArea = area?.trim().orEmpty()
        val cleanGov = governorate?.trim().orEmpty()
        return when {
            cleanArea.isNotEmpty() && cleanGov.isNotEmpty() -> "$cleanArea, $cleanGov"
            cleanGov.isNotEmpty() -> cleanGov
            cleanArea.isNotEmpty() -> cleanArea
            else -> ""
        }
    }

    /**
     * Parses a stored location string into (area, governorate).
     * Recognizes "Area, Governorate" and bare "Governorate" (case-insensitive).
     */
    fun parse(location: String?): Pair<String, String> {
        val trimmed = location?.trim().orEmpty()
        if (trimmed.isEmpty()) return "" to ""

        val exactGov = GOVERNORATES.firstOrNull { it.equals(trimmed, ignoreCase = true) }
        if (exactGov != null) return "" to exactGov

        val lastComma = trimmed.lastIndexOf(',')
        if (lastComma > 0) {
            val areaPart = trimmed.substring(0, lastComma).trim()
            val govPart = trimmed.substring(lastComma + 1).trim()
            val matchedGov = GOVERNORATES.firstOrNull { it.equals(govPart, ignoreCase = true) }
            if (matchedGov != null) {
                return areaPart to matchedGov
            }
        }

        return trimmed to ""
    }
}
