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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.tab5a.mobile.R
import com.tab5a.mobile.core.network.MediaUrlResolver
import com.tab5a.mobile.core.network.QuotedPostSummaryDto
import com.tab5a.mobile.feature.profile.ProfileFormatters
import com.tab5a.mobile.ui.theme.HarissaRed
import com.tab5a.mobile.ui.theme.PomegranateRuby
import com.tab5a.mobile.ui.theme.PotBrown
import com.tab5a.mobile.ui.theme.SteamCream
import com.tab5a.mobile.ui.theme.Tab5aBorder
import com.tab5a.mobile.ui.theme.Tab5aFieldBackground
import com.tab5a.mobile.ui.theme.Tab5aSurface
import com.tab5a.mobile.ui.theme.Tab5aTextPrimary
import com.tab5a.mobile.ui.theme.Tab5aTextSecondary

/**
 * Compact 1-level-deep bordered card for an embedded quoted post.
 * When [quoted] is null (original deleted or author went private), shows a graceful fallback box.
 */
@Composable
fun QuotedPostPreview(
    quoted: QuotedPostSummaryDto?,
    onClick: ((Long) -> Unit)? = null,
    onUserMentionClick: ((Long) -> Unit)? = null,
    onKitchenMentionClick: ((Long) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (quoted == null) {
        Surface(
            color = Tab5aFieldBackground.copy(alpha = 0.7f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, Tab5aBorder),
            modifier = modifier.fillMaxWidth()
        ) {
            Text(
                text = "This post is no longer available",
                style = MaterialTheme.typography.bodySmall,
                color = Tab5aTextSecondary,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)
            )
        }
        return
    }

    val authorName = quoted.author?.name?.takeIf { it.isNotBlank() } ?: "tabخa member"
    val avatarUrl = remember(quoted.author?.profileImageUrl) {
        MediaUrlResolver.resolve(quoted.author?.profileImageUrl)
    }
    val thumbUrl = remember(quoted.thumbnailUrl) {
        MediaUrlResolver.resolve(quoted.thumbnailUrl)
    }
    val kitchenName = quoted.author?.ownedKitchen?.name?.takeIf { it.isNotBlank() }
    val relativeTime = remember(quoted.createdAt) {
        ProfileFormatters.formatRelativeTime(quoted.createdAt)
    }
    val snippet = quoted.caption?.takeIf { it.isNotBlank() }
        ?: quoted.title?.takeIf { it.isNotBlank() }

    Surface(
        color = Tab5aSurface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, Tab5aBorder),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .then(
                if (onClick != null && quoted.id > 0L) {
                    Modifier.clickable { onClick(quoted.id) }
                } else {
                    Modifier
                }
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(SteamCream),
                    contentAlignment = Alignment.Center
                ) {
                    if (!avatarUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = avatarUrl,
                            contentDescription = authorName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text(
                            text = authorName.take(1).uppercase(),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = PotBrown
                        )
                    }
                }
                Text(
                    text = authorName,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Tab5aTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (quoted.author?.isVerified == true) {
                    Icon(
                        painter = painterResource(R.drawable.ic_verified),
                        contentDescription = "Verified",
                        tint = HarissaRed,
                        modifier = Modifier.size(13.dp)
                    )
                }
                val isEdited = quoted.isEdited || quoted.editedAt != null
                if (relativeTime.isNotEmpty() || isEdited) {
                    Text(
                        text = buildString {
                            if (relativeTime.isNotEmpty()) append("· $relativeTime")
                            if (isEdited) append(" · Edited")
                        },
                        fontSize = 11.5.sp,
                        color = Tab5aTextSecondary,
                        maxLines = 1
                    )
                }
            }

            if (kitchenName != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_storefront),
                        contentDescription = null,
                        tint = PomegranateRuby,
                        modifier = Modifier.size(11.dp)
                    )
                    Text(
                        text = kitchenName,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = PomegranateRuby,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (!snippet.isNullOrBlank()) {
                MentionText(
                    text = snippet,
                    mentions = quoted.mentions,
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 17.sp),
                    color = Tab5aTextPrimary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    onUserMentionClick = onUserMentionClick,
                    onKitchenMentionClick = onKitchenMentionClick
                )
            }

            if (!thumbUrl.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Tab5aFieldBackground)
                ) {
                    AsyncImage(
                        model = thumbUrl,
                        contentDescription = "Quoted post image",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}
