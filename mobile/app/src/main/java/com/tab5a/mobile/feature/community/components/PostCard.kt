package com.tab5a.mobile.feature.community.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.tab5a.mobile.R
import com.tab5a.mobile.core.network.CommentResponse
import com.tab5a.mobile.core.network.PostResponse
import com.tab5a.mobile.ui.theme.HarissaRed
import com.tab5a.mobile.ui.theme.PotBrown
import com.tab5a.mobile.ui.theme.SteamCream
import com.tab5a.mobile.ui.theme.Tab5aBorder
import com.tab5a.mobile.ui.theme.Tab5aFieldBackground
import com.tab5a.mobile.ui.theme.Tab5aSurface
import com.tab5a.mobile.ui.theme.Tab5aTextPrimary
import com.tab5a.mobile.ui.theme.Tab5aTextSecondary
import com.tab5a.mobile.ui.theme.TahiniIvory
import java.time.Duration
import java.time.Instant
import com.tab5a.mobile.core.network.MentionSummaryDto
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem

@Composable
fun PostCard(
    post: PostResponse,
    followStatus: String?, // null, "ACCEPTED", "PENDING"
    isOwnPost: Boolean = false,
    onFollowClick: () -> Unit,
    onLikeClick: () -> Unit,
    onCommentClick: () -> Unit,
    onBookmarkClick: () -> Unit,
    onShareClick: () -> Unit = {},
    onEditClick: () -> Unit = {},
    onDeleteClick: () -> Unit = {},
    onKitchenClick: (Long) -> Unit = {},
    onUserClick: (Long) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var viewerStartIndex by remember { mutableStateOf<Int?>(null) }
    val imageUrls = remember(post.images) {
        post.images.mapNotNull { (it.imageUrl ?: it.thumbnailUrl)?.takeIf(String::isNotBlank) }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, Tab5aBorder.copy(alpha = 0.6f), RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        color = Tab5aSurface,
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 1. Author Row
            AuthorHeaderRow(
                authorName = post.author.name,
                avatarUrl = post.author.profileImageUrl,
                isVerified = post.author.isVerified,
                isPrivate = post.author.isPrivate,
                createdAt = post.createdAt,
                followStatus = followStatus,
                isOwnPost = isOwnPost,
                onAuthorClick = { onUserClick(post.author.id) },
                onFollowClick = onFollowClick,
                onEditClick = onEditClick,
                onDeleteClick = onDeleteClick
            )


            // 2. Category Pill + Optional Review Verdict Badge
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CategoryBadge(category = post.category)
                if (post.category == "REVIEWS" && post.isRecommended != null) {
                    VerdictBadge(isRecommended = post.isRecommended)
                }
            }

            // 3. Caption / Kitchen Hack Highlight Box
            val isTextHackCard = post.category == "KITCHEN_HACKS" && post.images.isEmpty()
            if (!post.caption.isNullOrBlank()) {
                if (isTextHackCard) {
                    KitchenHackHighlightBox(caption = post.caption)
                } else {
                    Text(
                        text = post.caption,
                        style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 22.sp),
                        color = Tab5aTextPrimary
                    )
                }
            }

            // 3.5. Mentions Strip (Kitchens & Users)
            if (post.mentionedKitchens.isNotEmpty() || post.mentionedUsers.isNotEmpty() ||
                post.mentionedKitchenIds.isNotEmpty() || post.mentionedUserIds.isNotEmpty()
            ) {
                MentionsStrip(
                    mentionedKitchens = post.mentionedKitchens,
                    mentionedUsers = post.mentionedUsers,
                    mentionedKitchenIds = post.mentionedKitchenIds,
                    mentionedUserIds = post.mentionedUserIds,
                    onKitchenClick = onKitchenClick,
                    onUserClick = onUserClick
                )
            }


            // 4. Post Images Grid (Facebook Style) + Prep Time Badge
            if (imageUrls.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Tab5aFieldBackground)
                ) {
                    PostMediaGrid(
                        imageUrls = imageUrls,
                        onImageClick = { index -> viewerStartIndex = index }
                    )

                    if (!post.prepTimeBadge.isNullOrBlank()) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(10.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.68f))
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_timer),
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = post.prepTimeBadge,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            // 5. Interactions Bar
            InteractionsBar(
                likesCount = post.likesCount,
                commentsCount = post.commentsCount,
                isLiked = post.isLikedByMe,
                isBookmarked = post.isBookmarked,
                onLikeClick = onLikeClick,
                onCommentClick = onCommentClick,
                onBookmarkClick = onBookmarkClick,
                onShareClick = onShareClick
            )

            // 6. Top Comment Preview
            if (post.topComment != null) {
                TopCommentPreview(
                    comment = post.topComment,
                    onClick = onCommentClick
                )
            }
        }
    }

    // Full-screen swipeable viewer (Instagram Style)
    viewerStartIndex?.let { startIndex ->
        PostImageViewerDialog(
            imageUrls = imageUrls,
            initialIndex = startIndex,
            onDismiss = { viewerStartIndex = null }
        )
    }
}

@Composable
private fun VerdictBadge(isRecommended: Boolean) {
    val (emoji, label, bgColor, textColor) = if (isRecommended) {
        Quad("👍", "Recommended", Color(0xFFE6F4EA), Color(0xFF137333))
    } else {
        Quad("👎", "Not Recommended", Color(0xFFFCE8E6), Color(0xFFC5221F))
    }

    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(bgColor)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(text = emoji, fontSize = 12.sp)
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = textColor
        )
    }
}

@Composable
private fun MentionsStrip(
    mentionedKitchens: List<MentionSummaryDto>,
    mentionedUsers: List<MentionSummaryDto>,
    mentionedKitchenIds: List<Long>,
    mentionedUserIds: List<Long>,
    onKitchenClick: (Long) -> Unit,
    onUserClick: (Long) -> Unit
) {
    val kitchensToShow = (if (mentionedKitchens.isNotEmpty()) {
        mentionedKitchens
    } else {
        mentionedKitchenIds.map { MentionSummaryDto(id = it, name = "Kitchen #$it") }
    }).distinctBy { it.id }

    val usersToShow = (if (mentionedUsers.isNotEmpty()) {
        mentionedUsers
    } else {
        mentionedUserIds.map { MentionSummaryDto(id = it, name = "User #$it") }
    }).distinctBy { it.id }

    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(kitchensToShow, key = { "kitchen_${it.id}" }) { kitchen ->
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(SteamCream)
                    .clickable { onKitchenClick(kitchen.id) }
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(text = "🍳", fontSize = 12.sp)
                Text(
                    text = kitchen.name,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = PotBrown
                )
            }
        }

        items(usersToShow, key = { "user_${it.id}" }) { user ->
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Tab5aFieldBackground)
                    .clickable { onUserClick(user.id) }
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "@${user.name}",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = Tab5aTextPrimary
                )
            }
        }
    }
}


@Composable
private fun AuthorHeaderRow(
    authorName: String,
    avatarUrl: String?,
    isVerified: Boolean,
    isPrivate: Boolean,
    createdAt: String,
    followStatus: String?,
    onAuthorClick: () -> Unit,
    onEditClick: () -> Unit = {},
    onDeleteClick: () -> Unit = {},
    onFollowClick: () -> Unit,
    isOwnPost: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onAuthorClick)
                .padding(vertical = 2.dp)
        ) {
            // Avatar
            Box(
                modifier = Modifier
                    .size(44.dp)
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
                        style = MaterialTheme.typography.titleMedium,
                        color = PotBrown
                    )
                }
            }

            // Name + Time
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = authorName,
                        style = MaterialTheme.typography.titleMedium,
                        color = Tab5aTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isVerified) {
                        Icon(
                            painter = painterResource(R.drawable.ic_verified),
                            contentDescription = "Verified",
                            tint = HarissaRed,
                            modifier = Modifier.size(16.dp)
                        )
                    } else if (isPrivate) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = "Private Account",
                            tint = Tab5aTextSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Text(
                    text = formatRelativeTime(createdAt),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Tab5aTextSecondary
                )
            }
        }

        // Follow Pill Button
        if (!isOwnPost) {
            val (btnLabel, btnBg, btnText) = when {
                followStatus == "ACCEPTED" -> Triple("Following", Tab5aFieldBackground, Tab5aTextPrimary)
                followStatus == "PENDING" -> Triple("Requested", Tab5aFieldBackground, Tab5aTextSecondary)
                isPrivate -> Triple("Request Follow", HarissaRed, TahiniIvory)
                else -> Triple("+ Follow", HarissaRed, TahiniIvory)
            }

            TextButton(
                onClick = onFollowClick,
                shape = CircleShape,
                colors = ButtonDefaults.textButtonColors(
                    containerColor = btnBg,
                    contentColor = btnText
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                modifier = Modifier.height(34.dp)
            ) {
                Text(
                    text = btnLabel,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                )
            }
        } else {
            var menuExpanded by remember { mutableStateOf(false) }
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = "Post options",
                        tint = Tab5aTextSecondary
                    )
                }

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    containerColor = Tab5aSurface
                ) {
                    DropdownMenuItem(
                        text = { Text("Edit Post", color = Tab5aTextPrimary) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = null,
                                tint = Tab5aTextPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onEditClick()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Delete Post", color = HarissaRed) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = null,
                                tint = HarissaRed,
                                modifier = Modifier.size(18.dp)
                            )
                        },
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

@Composable
private fun CategoryBadge(category: String) {
    val (emoji, label, bgColor, textColor) = when (category) {
        "RECIPES" -> Quad("🍝", "Recipe", SteamCream, PotBrown)
        "KITCHEN_HACKS" -> Quad("💡", "Kitchen Hack", SteamCream.copy(alpha = 0.7f), PotBrown)
        "REVIEWS" -> Quad("⭐", "Alexandria Review", Tab5aFieldBackground, Tab5aTextPrimary)
        "HEALTHY" -> Quad("🥗", "Healthy", Color(0xFFE6F4EA), Color(0xFF137333))
        else -> Quad("🍽️", category.lowercase().replaceFirstChar { it.uppercase() }, Tab5aFieldBackground, Tab5aTextPrimary)
    }

    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(bgColor)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(text = emoji, fontSize = 12.sp)
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = textColor
        )
    }
}

@Composable
private fun KitchenHackHighlightBox(caption: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Tab5aFieldBackground)
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_lightbulb),
            contentDescription = null,
            tint = PotBrown,
            modifier = Modifier
                .size(20.dp)
                .padding(top = 2.dp)
        )
        Text(
            text = caption,
            style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 22.sp),
            color = Tab5aTextPrimary
        )
    }
}

@Composable
private fun InteractionsBar(
    likesCount: Int,
    commentsCount: Int,
    isLiked: Boolean,
    isBookmarked: Boolean,
    onLikeClick: () -> Unit,
    onCommentClick: () -> Unit,
    onBookmarkClick: () -> Unit,
    onShareClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Like
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onLikeClick)
                    .padding(vertical = 4.dp, horizontal = 4.dp)
            ) {
                Icon(
                    imageVector = if (isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = "Like",
                    tint = if (isLiked) HarissaRed else Tab5aTextSecondary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = likesCount.toString(),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isLiked) HarissaRed else Tab5aTextSecondary
                )
            }

            // Comment
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onCommentClick)
                    .padding(vertical = 4.dp, horizontal = 4.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_chat_bubble_outline),
                    contentDescription = "Comments",
                    tint = Tab5aTextSecondary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = commentsCount.toString(),
                    style = MaterialTheme.typography.labelLarge,
                    color = Tab5aTextSecondary
                )
            }

            // Share
            IconButton(
                onClick = onShareClick,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Share,
                    contentDescription = "Share",
                    tint = Tab5aTextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // Bookmark
        IconButton(
            onClick = onBookmarkClick,
            modifier = Modifier.size(32.dp)
        ) {
            Icon(
                painter = painterResource(
                    if (isBookmarked) R.drawable.ic_bookmark_filled else R.drawable.ic_bookmark_border
                ),
                contentDescription = "Bookmark",
                tint = if (isBookmarked) HarissaRed else Tab5aTextSecondary,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun TopCommentPreview(
    comment: CommentResponse,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Tab5aFieldBackground)
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(SteamCream),
            contentAlignment = Alignment.Center
        ) {
            if (!comment.author.profileImageUrl.isNullOrBlank()) {
                AsyncImage(
                    model = comment.author.profileImageUrl,
                    contentDescription = comment.author.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    text = comment.author.name.take(1).uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = PotBrown
                )
            }
        }

        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Tab5aTextPrimary)) {
                    append(comment.author.name)
                    append(" ")
                }
                append(comment.content)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = Tab5aTextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

private fun formatRelativeTime(isoDate: String): String {
    return try {
        val created = Instant.parse(isoDate)
        val minutes = Duration.between(created, Instant.now()).toMinutes().coerceAtLeast(0)
        when {
            minutes < 1 -> "Just now"
            minutes < 60 -> "${minutes}m ago"
            minutes < 1440 -> "${minutes / 60}h ago"
            else -> "${minutes / 1440}d ago"
        }
    } catch (_: Exception) {
        "Recently"
    }
}

@Composable
private fun PostMediaGrid(
    imageUrls: List<String>,
    onImageClick: (Int) -> Unit
) {
    val spacing = 3.dp
    when (imageUrls.size) {
        1 -> {
            AsyncImage(
                model = imageUrls[0],
                contentDescription = "Post image 1",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(240.dp)
                    .clickable { onImageClick(0) }
            )
        }
        2 -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp),
                horizontalArrangement = Arrangement.spacedBy(spacing)
            ) {
                imageUrls.forEachIndexed { index, url ->
                    AsyncImage(
                        model = url,
                        contentDescription = "Post image ${index + 1}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable { onImageClick(index) }
                    )
                }
            }
        }
        3 -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(240.dp),
                horizontalArrangement = Arrangement.spacedBy(spacing)
            ) {
                AsyncImage(
                    model = imageUrls[0],
                    contentDescription = "Post image 1",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .weight(1.2f)
                        .fillMaxHeight()
                        .clickable { onImageClick(0) }
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(spacing)
                ) {
                    AsyncImage(
                        model = imageUrls[1],
                        contentDescription = "Post image 2",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clickable { onImageClick(1) }
                    )
                    AsyncImage(
                        model = imageUrls[2],
                        contentDescription = "Post image 3",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clickable { onImageClick(2) }
                    )
                }
            }
        }
        else -> {
            // 4 صور أو أكتر (شبكة 2×2 مع +N على آخر صورة لو أكتر من 4)
            val extraCount = imageUrls.size - 4
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp),
                verticalArrangement = Arrangement.spacedBy(spacing)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(spacing)
                ) {
                    AsyncImage(
                        model = imageUrls[0],
                        contentDescription = "Post image 1",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable { onImageClick(0) }
                    )
                    AsyncImage(
                        model = imageUrls[1],
                        contentDescription = "Post image 2",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable { onImageClick(1) }
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(spacing)
                ) {
                    AsyncImage(
                        model = imageUrls[2],
                        contentDescription = "Post image 3",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable { onImageClick(2) }
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable { onImageClick(3) }
                    ) {
                        AsyncImage(
                            model = imageUrls[3],
                            contentDescription = "Post image 4",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        if (extraCount > 0) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.55f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "+$extraCount",
                                    style = MaterialTheme.typography.headlineSmall.copy(
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
