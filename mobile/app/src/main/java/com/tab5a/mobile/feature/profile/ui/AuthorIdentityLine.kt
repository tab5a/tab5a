package com.tab5a.mobile.feature.profile.ui

import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.tab5a.mobile.R
import com.tab5a.mobile.core.network.AuthorSummaryDto
import com.tab5a.mobile.core.network.CommunityCommentDto
import com.tab5a.mobile.core.network.MediaUrlResolver
import com.tab5a.mobile.feature.profile.ProfileFormatters
import com.tab5a.mobile.ui.theme.PistachioWash
import com.tab5a.mobile.ui.theme.PomegranateRuby
import com.tab5a.mobile.ui.theme.RosewaterWash
import com.tab5a.mobile.ui.theme.Tab5aFieldBackground
import com.tab5a.mobile.ui.theme.Tab5aSurface
import com.tab5a.mobile.ui.theme.Tab5aTextPrimary
import com.tab5a.mobile.ui.theme.Tab5aTextSecondary
import com.tab5a.mobile.ui.theme.ToastedPistachio
import java.util.Locale

@Composable
fun UserAvatar(
    name: String,
    imageUrl: String?,
    size: Dp,
    modifier: Modifier = Modifier,
    ringPadding: Dp = 0.dp,
    showVendorBadge: Boolean = false
) {
    val initial = name.trim().firstOrNull()?.uppercase(Locale.getDefault()) ?: "T"
    val fontSize = (size.value * 0.36f).sp

    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(Tab5aFieldBackground)
                .padding(ringPadding)
                .clip(CircleShape)
                .background(RosewaterWash),
            contentAlignment = Alignment.Center
        ) {
            val context = LocalContext.current
            val resolvedUrl = remember(imageUrl) { MediaUrlResolver.resolve(imageUrl) }
            if (resolvedUrl != null) {
                val request = remember(resolvedUrl) {
                    ImageRequest.Builder(context)
                        .data(resolvedUrl)
                        .crossfade(true)
                        .listener(
                            onError = { _, result ->
                                Log.w("UserAvatar", "Failed to load avatar: $resolvedUrl", result.throwable)
                            }
                        )
                        .build()
                }
                SubcomposeAsyncImage(
                    model = request,
                    contentDescription = "$name avatar",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    loading = {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = initial,
                                fontSize = fontSize,
                                fontWeight = FontWeight.Bold,
                                color = PomegranateRuby
                            )
                        }
                    },
                    error = {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = initial,
                                fontSize = fontSize,
                                fontWeight = FontWeight.Bold,
                                color = PomegranateRuby
                            )
                        }
                    }
                )
            } else {
                Text(
                    text = initial,
                    fontSize = fontSize,
                    fontWeight = FontWeight.Bold,
                    color = PomegranateRuby
                )
            }
        }

        if (showVendorBadge) {
            val badgeSize = (size * 0.30f).coerceIn(18.dp, 26.dp)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(badgeSize)
                    .clip(CircleShape)
                    .background(ToastedPistachio)
                    .border(2.dp, Tab5aSurface, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_storefront),
                    contentDescription = "Kitchen owner",
                    tint = Tab5aSurface,
                    modifier = Modifier.size(badgeSize * 0.56f)
                )
            }
        }
    }
}

@Composable
fun VendorOwnerBadge(
    kitchenName: String,
    modifier: Modifier = Modifier,
    neighborhoodArea: String? = null,
    onClick: (() -> Unit)? = null
) {
    val label = buildString {
        append("Owner of ")
        append(kitchenName.trim())
        neighborhoodArea?.trim()?.takeIf { it.isNotEmpty() }?.let {
            append(" · ")
            append(it)
        }
    }

    Surface(
        color = PistachioWash,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, ToastedPistachio.copy(alpha = 0.22f)),
        modifier = modifier.then(
            if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_storefront),
                contentDescription = null,
                tint = ToastedPistachio,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = label,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = ToastedPistachio,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (onClick != null) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = ToastedPistachio,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
fun AuthorIdentityLine(
    author: AuthorSummaryDto,
    modifier: Modifier = Modifier,
    avatarSize: Dp = 34.dp,
    trailingText: String? = null,
    onKitchenClick: ((Long) -> Unit)? = null
) {
    val ownedKitchen = author.ownedKitchen

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        UserAvatar(
            name = author.name.ifBlank { "tabخa Member" },
            imageUrl = author.profileImageUrl,
            size = avatarSize
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = author.name.ifBlank { "tabخa Member" },
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Tab5aTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (author.isVerified) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_verified),
                        contentDescription = "Verified",
                        tint = ToastedPistachio,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            if (ownedKitchen != null) {
                val kitchenId = ownedKitchen.id
                val kitchenClick = if (kitchenId != null && onKitchenClick != null) {
                    { onKitchenClick(kitchenId) }
                } else {
                    null
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = if (kitchenClick != null) {
                        Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = kitchenClick)
                    } else {
                        Modifier
                    }
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_storefront),
                        contentDescription = null,
                        tint = ToastedPistachio,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = "Owner of ${ownedKitchen.name}",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ToastedPistachio,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                val handle = author.handle?.trim()?.takeIf { it.isNotEmpty() }
                if (handle != null) {
                    Text(
                        text = "@$handle",
                        fontSize = 11.5.sp,
                        color = Tab5aTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (!trailingText.isNullOrBlank()) {
            Text(
                text = trailingText,
                fontSize = 11.sp,
                color = Tab5aTextSecondary
            )
        }
    }
}

/**
 * Reusable comment row showing vendor kitchen attribution ("Owner of <Kitchen>") beneath the
 * author's name, ready for the community feed and TAB-192 comment threads.
 */
@Composable
fun CommentItemCard(
    comment: CommunityCommentDto,
    modifier: Modifier = Modifier,
    onKitchenClick: ((Long) -> Unit)? = null
) {
    Surface(
        color = Tab5aFieldBackground,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AuthorIdentityLine(
                author = comment.author,
                avatarSize = 28.dp,
                trailingText = ProfileFormatters.formatRelativeTime(comment.createdAt),
                onKitchenClick = onKitchenClick
            )
            Text(
                text = comment.content,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = Tab5aTextPrimary
            )
        }
    }
}
