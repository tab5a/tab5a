package com.tab5a.mobile.feature.profile.ui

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.tab5a.mobile.core.network.CommunityPostDto
import com.tab5a.mobile.core.network.MediaUrlResolver
import com.tab5a.mobile.feature.community.components.MentionText
import com.tab5a.mobile.feature.community.components.QuotedPostPreview
import com.tab5a.mobile.feature.profile.ProfileFormatters
import com.tab5a.mobile.ui.theme.PistachioWash
import com.tab5a.mobile.ui.theme.PomegranateRuby
import com.tab5a.mobile.ui.theme.PotBrown
import com.tab5a.mobile.ui.theme.RosewaterWash
import com.tab5a.mobile.ui.theme.SaffronGold
import com.tab5a.mobile.ui.theme.Tab5aBorder
import com.tab5a.mobile.ui.theme.Tab5aFieldBackground
import com.tab5a.mobile.ui.theme.Tab5aSurface
import com.tab5a.mobile.ui.theme.Tab5aTextPrimary
import com.tab5a.mobile.ui.theme.Tab5aTextSecondary
import com.tab5a.mobile.ui.theme.TahiniIvory
import com.tab5a.mobile.ui.theme.ToastedPistachio

@Composable
fun ProfilePostCard(
    post: CommunityPostDto,
    showAuthorHeader: Boolean,
    onLikeClick: () -> Unit,
    onCommentClick: () -> Unit,
    onBookmarkClick: () -> Unit,
    onShareClick: () -> Unit = {},
    onPostClick: () -> Unit = {},
    onAuthorClick: ((Long) -> Unit)? = null,
    onQuotedPostClick: ((Long) -> Unit)? = null,
    onRepostedByClick: ((Long) -> Unit)? = null,
    onKitchenClick: ((Long) -> Unit)? = null,
    onEditClick: (() -> Unit)? = null,
    onDeleteClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val coverImage = post.images.sortedBy { it.displayOrder }.firstOrNull()
    val coverUrl = MediaUrlResolver.resolve(
        coverImage?.imageUrl?.takeIf { it.isNotBlank() }
            ?: coverImage?.thumbnailUrl?.takeIf { it.isNotBlank() }
    )
    val categoryText = ProfileFormatters.categoryLabel(post.category)
    val rawRelativeTime = ProfileFormatters.formatRelativeTime(post.createdAt)
    val isEdited = post.isEdited || post.editedAt != null
    val relativeTime = when {
        rawRelativeTime.isNotEmpty() && isEdited -> "$rawRelativeTime · Edited"
        isEdited -> "Edited"
        else -> rawRelativeTime
    }
    val (title, excerpt) = ProfileFormatters.displayTitleAndExcerpt(post.title, post.caption)
    val (chipBg, chipFg) = when (post.category.uppercase()) {
        "HEALTHY" -> PistachioWash to ToastedPistachio
        "REVIEWS" -> TahiniIvory to PotBrown
        "RECIPES" -> RosewaterWash to PomegranateRuby
        "KITCHEN_HACKS" -> TahiniIvory to SaffronGold
        else -> Tab5aFieldBackground to Tab5aTextPrimary
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = Tab5aSurface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Tab5aBorder.copy(alpha = 0.7f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onPostClick)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            post.repostedBy?.let { reposter ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .padding(start = 14.dp, end = 14.dp, top = 10.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(enabled = onRepostedByClick != null) {
                            onRepostedByClick?.invoke(reposter.id)
                        }
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_repeat),
                        contentDescription = null,
                        tint = Tab5aTextSecondary,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "${reposter.name} reposted",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Tab5aTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            val author = post.author
            val hasMenu = onEditClick != null || onDeleteClick != null
            if (author != null && (showAuthorHeader || post.repostedBy != null || author.ownedKitchen != null || hasMenu)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (showAuthorHeader || post.repostedBy != null || author.ownedKitchen != null) {
                        AuthorIdentityLine(
                            author = author,
                            avatarSize = 32.dp,
                            onKitchenClick = onKitchenClick,
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .then(
                                    if (onAuthorClick != null && author.id > 0L) {
                                        Modifier.clickable { onAuthorClick(author.id) }
                                    } else {
                                        Modifier
                                    }
                                )
                        )
                    } else {
                        Box(modifier = Modifier.weight(1f))
                    }
                    if (hasMenu) {
                        var menuExpanded by remember { mutableStateOf(false) }
                        Box(modifier = Modifier.padding(end = 4.dp)) {
                            IconButton(
                                onClick = { menuExpanded = true },
                                modifier = Modifier.size(44.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = "Post options",
                                    tint = Tab5aTextSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                                if (onEditClick != null) {
                                    DropdownMenuItem(
                                        text = { Text("Edit Post") },
                                        onClick = {
                                            menuExpanded = false
                                            onEditClick()
                                        }
                                    )
                                }
                                if (onDeleteClick != null) {
                                    DropdownMenuItem(
                                        text = { Text("Delete Post", color = PomegranateRuby) },
                                        onClick = {
                                            menuExpanded = false
                                            onDeleteClick()
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (coverUrl != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp)
                        .background(Tab5aFieldBackground)
                ) {
                    AsyncImage(
                        model = coverUrl,
                        contentDescription = title ?: categoryText,
                        placeholder = painterResource(id = R.drawable.ic_dish_placeholder),
                        error = painterResource(id = R.drawable.ic_dish_placeholder),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Surface(
                        color = Tab5aSurface.copy(alpha = 0.92f),
                        shape = RoundedCornerShape(50),
                        shadowElevation = 1.dp,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp)
                    ) {
                        Text(
                            text = post.prepTimeBadge?.trim()?.takeIf { it.isNotEmpty() }
                                ?.let { "$categoryText · $it" }
                                ?: categoryText,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = chipFg,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    if (relativeTime.isNotEmpty()) {
                        Surface(
                            color = PotBrown.copy(alpha = 0.80f),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(10.dp)
                        ) {
                            Text(
                                text = relativeTime,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = Tab5aSurface,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (coverUrl == null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Surface(
                            color = chipBg,
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = post.prepTimeBadge?.trim()?.takeIf { it.isNotEmpty() }
                                    ?.let { "$categoryText · $it" }
                                    ?: categoryText,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = chipFg,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        if (relativeTime.isNotEmpty()) {
                            Text(
                                text = relativeTime,
                                fontSize = 11.sp,
                                color = Tab5aTextSecondary
                            )
                        }
                    }
                }

                if (title != null) {
                    Text(
                        text = title,
                        fontSize = 17.sp,
                        lineHeight = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = Tab5aTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (excerpt.isNotEmpty()) {
                    MentionText(
                        text = excerpt,
                        mentions = post.mentions,
                        style = LocalTextStyle.current.copy(fontSize = 13.sp, lineHeight = 19.sp),
                        color = Tab5aTextSecondary,
                        maxLines = if (title != null) 2 else 3,
                        overflow = TextOverflow.Ellipsis,
                        onUserMentionClick = onAuthorClick,
                        onKitchenMentionClick = onKitchenClick
                    )
                }

                if (post.hasQuotedPost) {
                    QuotedPostPreview(
                        quoted = post.quotedPost,
                        onClick = onQuotedPostClick,
                        onUserMentionClick = onAuthorClick,
                        onKitchenMentionClick = onKitchenClick,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable(onClick = onLikeClick)
                                .padding(horizontal = 4.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = if (post.isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = "Likes",
                                tint = if (post.isLiked) PomegranateRuby else Tab5aTextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = ProfileFormatters.formatCompactCount(post.likesCount.toLong()),
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (post.isLiked) PomegranateRuby else Tab5aTextSecondary
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable(onClick = onCommentClick)
                                .padding(horizontal = 4.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_chat_bubble_outline),
                                contentDescription = "Comments",
                                tint = Tab5aTextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = ProfileFormatters.formatCompactCount(post.commentsCount.toLong()),
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Tab5aTextSecondary
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable(onClick = onShareClick)
                                .padding(horizontal = 4.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_repeat),
                                contentDescription = "Repost or share",
                                tint = if (post.isRepostedByMe) PomegranateRuby else Tab5aTextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            if (post.totalSharesCount > 0) {
                                Text(
                                    text = ProfileFormatters.formatCompactCount(post.totalSharesCount.toLong()),
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (post.isRepostedByMe) PomegranateRuby else Tab5aTextSecondary
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onBookmarkClick)
                            .padding(6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(
                                id = if (post.isBookmarked) R.drawable.ic_bookmark else R.drawable.ic_bookmark_border
                            ),
                            contentDescription = if (post.isBookmarked) "Bookmarked" else "Bookmark",
                            tint = if (post.isBookmarked) PomegranateRuby else Tab5aTextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}
