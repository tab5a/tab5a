package com.tab5a.mobile.feature.community.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.tab5a.mobile.R
import com.tab5a.mobile.core.network.MediaUrlResolver
import com.tab5a.mobile.core.network.MentionSuggestionDto
import com.tab5a.mobile.core.network.PostMentionDto
import com.tab5a.mobile.feature.community.findMentionSpans
import com.tab5a.mobile.ui.theme.HarissaRed
import com.tab5a.mobile.ui.theme.PomegranateRuby
import com.tab5a.mobile.ui.theme.PotBrown
import com.tab5a.mobile.ui.theme.RosewaterWash
import com.tab5a.mobile.ui.theme.SteamCream
import com.tab5a.mobile.ui.theme.Tab5aBorder
import com.tab5a.mobile.ui.theme.Tab5aFieldBackground
import com.tab5a.mobile.ui.theme.Tab5aSurface
import com.tab5a.mobile.ui.theme.Tab5aTextPrimary
import com.tab5a.mobile.ui.theme.Tab5aTextSecondary

/**
 * Safely renders plain post text with highlighted inline `@mention` spans backed by
 * server-resolved [mentions]. Uses Compose [LinkAnnotation.Clickable] so tapping a mention
 * navigates without triggering the enclosing card's click handler, while tapping plain text
 * passes straight through to the parent clickable surface. Never parses raw HTML.
 */
@Composable
fun MentionText(
    text: String,
    mentions: List<PostMentionDto>,
    style: TextStyle,
    color: Color = Tab5aTextPrimary,
    mentionColor: Color = HarissaRed,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    onUserMentionClick: ((Long) -> Unit)? = null,
    onKitchenMentionClick: ((Long) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val spans = remember(text, mentions) { findMentionSpans(text, mentions) }
    if (spans.isEmpty()) {
        Text(
            text = text,
            style = style,
            color = color,
            maxLines = maxLines,
            overflow = overflow,
            modifier = modifier
        )
        return
    }

    val annotated = remember(text, spans, mentionColor, onUserMentionClick, onKitchenMentionClick) {
        buildAnnotatedString {
            var cursor = 0
            for (match in spans) {
                if (match.start > cursor) {
                    append(text.substring(cursor, match.start))
                }
                val tokenText = text.substring(match.start, match.end)
                val mention = match.mention
                val isKitchen = mention.targetType.equals("KITCHEN", ignoreCase = true)
                val clickHandler: (() -> Unit)? = when {
                    !mention.isActive || mention.targetId <= 0L -> null
                    isKitchen && onKitchenMentionClick != null -> ({ onKitchenMentionClick(mention.targetId) })
                    !isKitchen && onUserMentionClick != null -> ({ onUserMentionClick(mention.targetId) })
                    else -> null
                }
                if (!mention.isActive) {
                    withStyle(SpanStyle(color = Tab5aTextSecondary, fontWeight = FontWeight.Medium)) {
                        append(tokenText)
                    }
                } else if (clickHandler != null) {
                    val startIdx = length
                    append(tokenText)
                    addLink(
                        clickable = LinkAnnotation.Clickable(
                            tag = "${mention.targetType}:${mention.targetId}",
                            styles = TextLinkStyles(
                                style = SpanStyle(
                                    color = mentionColor,
                                    fontWeight = FontWeight.SemiBold
                                )
                            ),
                            linkInteractionListener = { clickHandler() }
                        ),
                        start = startIdx,
                        end = length
                    )
                } else {
                    withStyle(SpanStyle(color = mentionColor, fontWeight = FontWeight.SemiBold)) {
                        append(tokenText)
                    }
                }
                cursor = match.end
            }
            if (cursor < text.length) {
                append(text.substring(cursor))
            }
        }
    }

    Text(
        text = annotated,
        style = style.copy(color = color),
        maxLines = maxLines,
        overflow = overflow,
        modifier = modifier
    )
}

/**
 * Bounded, keyboard-navigable `@mention` autocomplete suggestion panel positioned inline
 * directly beneath/above a composer input so it never clips off-screen on 360dp–390dp phones.
 */
@Composable
fun MentionAutocompletePanel(
    suggestions: List<MentionSuggestionDto>,
    isLoading: Boolean,
    selectedIndex: Int,
    onSelect: (MentionSuggestionDto) -> Unit,
    modifier: Modifier = Modifier
) {
    if (!isLoading && suggestions.isEmpty()) return

    Surface(
        color = Tab5aSurface,
        shape = RoundedCornerShape(14.dp),
        shadowElevation = 6.dp,
        border = BorderStroke(1.dp, Tab5aBorder),
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = "Mention suggestions" }
    ) {
        if (isLoading && suggestions.isEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CircularProgressIndicator(
                    color = HarissaRed,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Searching users & kitchens...",
                    style = MaterialTheme.typography.bodySmall,
                    color = Tab5aTextSecondary
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 248.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                suggestions.forEachIndexed { index, item ->
                    val isSelected = index == selectedIndex
                    val isKitchen = item.targetType.equals("KITCHEN", ignoreCase = true)
                    val resolvedImage = remember(item.imageUrl) { MediaUrlResolver.resolve(item.imageUrl) }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .background(if (isSelected) RosewaterWash.copy(alpha = 0.65f) else Color.Transparent)
                            .clickable { onSelect(item) }
                            .semantics {
                                role = Role.Button
                                selected = isSelected
                                contentDescription = if (isKitchen) {
                                    "Mention kitchen ${item.displayName}"
                                } else {
                                    "Mention user ${item.displayName}"
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(if (isKitchen) RoundedCornerShape(10.dp) else CircleShape)
                                .background(if (isKitchen) Tab5aFieldBackground else SteamCream),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!resolvedImage.isNullOrBlank()) {
                                AsyncImage(
                                    model = resolvedImage,
                                    contentDescription = item.displayName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else if (isKitchen) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_storefront),
                                    contentDescription = null,
                                    tint = PomegranateRuby,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Text(
                                    text = item.displayName.ifBlank { "U" }.take(1).uppercase(),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PotBrown
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = item.displayName,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = Tab5aTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (item.isVerified) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_verified),
                                        contentDescription = "Verified",
                                        tint = HarissaRed,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                if (isKitchen) {
                                    Surface(
                                        color = RosewaterWash,
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Text(
                                            text = "Kitchen",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = PomegranateRuby,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }
                            val subtitle = if (isKitchen) {
                                item.neighborhoodArea?.takeIf { it.isNotBlank() } ?: "Home Kitchen"
                            } else {
                                buildString {
                                    item.handle?.takeIf { it.isNotBlank() }?.let { append("@$it") }
                                    item.ownedKitchenName?.takeIf { it.isNotBlank() }?.let { k ->
                                        if (isNotEmpty()) append(" · ")
                                        append(k)
                                    }
                                }.ifBlank { "Member" }
                            }
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = Tab5aTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (index < suggestions.lastIndex) {
                        HorizontalDivider(color = Tab5aBorder.copy(alpha = 0.45f))
                    }
                }
            }
        }
    }
}
