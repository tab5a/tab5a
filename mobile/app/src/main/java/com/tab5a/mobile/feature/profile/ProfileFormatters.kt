package com.tab5a.mobile.feature.profile

import android.content.Intent
import com.tab5a.mobile.core.network.PublicProfileDto
import com.tab5a.mobile.core.network.UserProfileDto
import java.text.NumberFormat
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

object ProfileFormatters {

    const val BRAND_TAGLINE = "tabخa. made with love for home chefs"

    fun formatCompactCount(count: Long): String {
        if (count <= 0L) return "0"
        if (count < 1_000L) return count.toString()
        if (count < 100_000L) {
            val tenths = count / 100L
            val whole = tenths / 10L
            val frac = tenths % 10L
            return if (frac == 0L) "${whole}k" else "${whole}.${frac}k"
        }
        if (count < 1_000_000L) {
            return "${count / 1_000L}k"
        }
        val tenths = count / 100_000L
        val whole = tenths / 10L
        val frac = tenths % 10L
        return if (frac == 0L) "${whole}M" else "${whole}.${frac}M"
    }

    fun formatRelativeTime(
        isoTimestamp: String,
        now: Instant = Instant.now(),
        zoneId: ZoneId = ZoneOffset.UTC
    ): String {
        val trimmed = isoTimestamp.trim()
        if (trimmed.isEmpty()) return ""
        val parsed = runCatching { Instant.parse(trimmed) }.getOrNull() ?: return ""
        val seconds = Duration.between(parsed, now).seconds.coerceAtLeast(0L)
        val minutes = seconds / 60L
        val hours = minutes / 60L
        val days = hours / 24L

        return when {
            seconds < 60L -> "Just now"
            minutes == 1L -> "1 min ago"
            minutes < 60L -> "$minutes mins ago"
            hours == 1L -> "1 hr ago"
            hours < 24L -> "$hours hrs ago"
            days == 1L -> "Yesterday"
            days < 7L -> "$days days ago"
            else -> DateTimeFormatter.ofPattern("MMM d", Locale.US)
                .withZone(zoneId)
                .format(parsed)
        }
    }

    fun formatMonthYear(
        isoTimestamp: String?,
        zoneId: ZoneId = ZoneId.of("Africa/Cairo")
    ): String {
        val trimmed = isoTimestamp?.trim().orEmpty()
        if (trimmed.isEmpty()) return "—"
        val parsed = runCatching { Instant.parse(trimmed) }.getOrNull() ?: return "—"
        return DateTimeFormatter.ofPattern("MMM yyyy", Locale.US)
            .withZone(zoneId)
            .format(parsed)
    }

    fun formatEgp(amount: Double, currency: String = "EGP"): String {
        val formatter = NumberFormat.getNumberInstance(Locale.US).apply {
            val isWhole = amount % 1.0 == 0.0
            minimumFractionDigits = if (isWhole) 0 else 2
            maximumFractionDigits = 2
        }
        return "$currency ${formatter.format(amount)}"
    }

    fun categoryLabel(category: String): String = when (category.trim().uppercase(Locale.US)) {
        "RECIPES" -> "Recipe"
        "KITCHEN_HACKS" -> "Kitchen Hack"
        "REVIEWS" -> "Review"
        "QA" -> "Q&A"
        "HEALTHY" -> "Healthy"
        else -> category.trim()
            .lowercase(Locale.US)
            .split('_')
            .filter { it.isNotEmpty() }
            .joinToString(" ") { part -> part.replaceFirstChar { it.titlecase(Locale.US) } }
            .ifEmpty { "Story" }
    }

    fun displayTitleAndExcerpt(title: String?, caption: String?): Pair<String?, String> {
        val cleanTitle = title?.trim()?.takeIf { it.isNotEmpty() }
        val cleanCaption = caption?.trim().orEmpty()
        if (cleanTitle != null) {
            return cleanTitle to cleanCaption
        }
        if (cleanCaption.isEmpty()) {
            return null to ""
        }
        val parts = cleanCaption.split('\n', limit = 2)
        if (parts.size == 2 && parts[1].isNotBlank()) {
            return parts[0].trim().takeIf { it.isNotEmpty() } to parts[1].trim()
        }
        return null to cleanCaption
    }

    fun buildShareProfileText(profile: UserProfileDto): String = buildShareProfileText(
        id = profile.id,
        name = profile.name,
        handle = profile.handle,
        bio = profile.bio,
        location = profile.location,
        kitchenName = profile.ownedKitchen?.name
    )

    fun buildShareProfileText(profile: PublicProfileDto): String = buildShareProfileText(
        id = profile.id,
        name = profile.name,
        handle = profile.handle,
        bio = profile.bio,
        location = profile.location,
        kitchenName = profile.ownedKitchen?.name
    )

    fun buildShareProfileText(
        id: Long,
        name: String,
        handle: String?,
        bio: String?,
        location: String?,
        kitchenName: String?
    ): String {
        val displayName = name.trim().ifEmpty { "a tabخa member" }
        val handlePart = handle?.trim()?.removePrefix("@")?.takeIf { it.isNotEmpty() }
            ?.let { " (@$it)" }
            .orEmpty()
        val kitchenPart = kitchenName?.trim()?.takeIf { it.isNotEmpty() }
            ?.let { " · $it" }
            .orEmpty()

        return buildString {
            append("$displayName$handlePart$kitchenPart on tabخa")
            val firstBioLine = bio?.lineSequence()?.map { it.trim() }?.firstOrNull { it.isNotEmpty() }
            if (firstBioLine != null) {
                append('\n')
                append(firstBioLine)
            }
            val cleanLocation = location?.trim()?.takeIf { it.isNotEmpty() }
            if (cleanLocation != null) {
                append('\n')
                append(cleanLocation)
            }
            append('\n')
            append("tab5a://profile/$id")
            append('\n')
            append(BRAND_TAGLINE)
        }
    }

    fun buildShareProfileIntent(profile: UserProfileDto): Intent =
        buildShareIntent(
            displayName = profile.name.trim().ifEmpty { "tabخa member" },
            text = buildShareProfileText(profile)
        )

    fun buildShareProfileIntent(profile: PublicProfileDto): Intent =
        buildShareIntent(
            displayName = profile.name.trim().ifEmpty { "tabخa member" },
            text = buildShareProfileText(profile)
        )

    private fun buildShareIntent(displayName: String, text: String): Intent {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "$displayName on tabخa")
            putExtra(Intent.EXTRA_TITLE, "Share $displayName's profile")
            putExtra(Intent.EXTRA_TEXT, text)
        }
        return Intent.createChooser(sendIntent, "Share profile")
    }
}
