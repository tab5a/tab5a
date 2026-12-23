package com.tab5a.mobile.feature.community.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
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
import com.tab5a.mobile.core.network.MediaUrlResolver
import com.tab5a.mobile.core.network.OwnedKitchenSummaryDto
import com.tab5a.mobile.core.network.PostMentionDto
import com.tab5a.mobile.core.network.PostResponse
import com.tab5a.mobile.ui.components.rememberReducedMotion
import com.tab5a.mobile.ui.theme.HarissaRed
import com.tab5a.mobile.ui.theme.PomegranateRuby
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

@Composable
fun PostCard(
    post: PostResponse,
    followStatus: String?, // null, "ACCEPTED", "PENDING"
    onFollowClick: () -> Unit,
    onLikeClick: () -> Unit,
    onCommentClick: () -> Unit,
    onBookmarkClick: () -> Unit,
    onShareClick: () -> Unit = {},
    isOwnPost: Boolean = false,
    isFollowPending: Boolean = false,
    isLikePending: Boolean = false,
    isBookmarkPending: Boolean = false,
    onPostClick: () -> Unit = {},
    onAuthorClick: (Long) -> Unit = {},
    onAvatarClick: (displayName: String, imageUrl: String?, userId: Long) -> Unit = { _, _, _ -> },
    onKitchenClick: (Long) -> Unit = {},
    onQuotedPostClick: (Long) -> Unit = {},
    onRepostedByClick: (Long) -> Unit = {},
    onEditClick: (() -> Unit)? = null,
    onDeleteClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var viewerStartIndex by remember { mutableStateOf<Int?>(null) }
    val imageUrls = remember(post.images) {
        post.images.mapNotNull { img ->
            MediaUrlResolver.resolve(img.imageUrl?.takeIf(String::isNotBlank) ?: img.thumbnailUrl?.takeIf(String::isNotBlank))
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onPostClick)
            .border(1.dp, Tab5aBorder.copy(alpha = 0.6f), RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        color = Tab5aSurface,
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            post.repostedBy?.let { reposter ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onRepostedByClick(reposter.id) }
                        .padding(vertical = 2.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_repeat),
                        contentDescription = null,
                        tint = Tab5aTextSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "${reposter.name} reposted",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = Tab5aTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // 1. Author Row
            AuthorHeaderRow(
                authorName = post.author.name,
                avatarUrl = post.author.profileImageUrl,
                isVerified = post.author.isVerified,
                isPrivate = post.author.isPrivate,
                ownedKitchen = post.author.ownedKitchen,
                createdAt = post.createdAt,
                isEdited = post.isEdited || post.editedAt != null,
                followStatus = followStatus,
                isOwnPost = isOwnPost,
                isFollowPending = isFollowPending,
                onAuthorClick = { onAuthorClick(post.author.id) },
                onAvatarClick = { onAvatarClick(post.author.name, post.author.profileImageUrl, post.author.id) },
                onKitchenClick = onKitchenClick,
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
                    KitchenHackHighlightBox(
                        caption = post.caption,
                        mentions = post.mentions,
                        onUserMentionClick = onAuthorClick,
                        onKitchenMentionClick = onKitchenClick
                    )
                } else {
                    MentionText(
                        text = post.caption,
                        mentions = post.mentions,
                        style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 22.sp),
                        color = Tab5aTextPrimary,
                        onUserMentionClick = onAuthorClick,
                        onKitchenMentionClick = onKitchenClick
                    )
                }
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

            // 4b. Embedded Quoted Post (1 level deep, or unavailable fallback)
            if (post.hasQuotedPost) {
                QuotedPostPreview(
                    quoted = post.quotedPost,
                    onClick = onQuotedPostClick,
                    onUserMentionClick = onAuthorClick,
                    onKitchenMentionClick = onKitchenClick
                )
            }

            // 5. Interactions Bar
            InteractionsBar(
                likesCount = post.likesCount,
                commentsCount = post.commentsCount,
                sharesCount = post.totalSharesCount,
                isLiked = post.isLikedByMe,
                isReposted = post.isRepostedByMe,
                isBookmarked = post.isBookmarked,
                isLikePending = isLikePending,
                isBookmarkPending = isBookmarkPending,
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
private fun AuthorHeaderRow(
    authorName: String,
    avatarUrl: String?,
    isVerified: Boolean,
    isPrivate: Boolean,
    ownedKitchen: OwnedKitchenSummaryDto?,
    createdAt: String,
    isEdited: Boolean = false,
    followStatus: String?,
    isOwnPost: Boolean,
    isFollowPending: Boolean,
    onAuthorClick: () -> Unit,
    onAvatarClick: () -> Unit,
    onKitchenClick: (Long) -> Unit,
    onFollowClick: () -> Unit,
    onEditClick: (() -> Unit)? = null,
    onDeleteClick: (() -> Unit)? = null
) {
    val resolvedAvatarUrl = remember(avatarUrl) { MediaUrlResolver.resolve(avatarUrl) }
    val activeKitchen = ownedKitchen?.takeIf { it.name.isNotBlank() }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            // Avatar
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(SteamCream)
                    .clickable(onClick = onAvatarClick),
                contentAlignment = Alignment.Center
            ) {
                if (!resolvedAvatarUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = resolvedAvatarUrl,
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

            // Name + (Optional Kitchen Name) + Time
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .clickable(onClick = onAuthorClick)
                ) {
                    Text(
                        text = authorName,
                        style = MaterialTheme.typography.titleMedium,
                        color = Tab5aTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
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
                if (activeKitchen != null) {
                    val kitchenId = activeKitchen.id
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = if (kitchenId != null) {
                            Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable { onKitchenClick(kitchenId) }
                                .padding(vertical = 1.dp)
                        } else {
                            Modifier.padding(vertical = 1.dp)
                        }
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_storefront),
                            contentDescription = null,
                            tint = PomegranateRuby,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = activeKitchen.name,
                            fontSize = 11.5.sp,
                            lineHeight = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = PomegranateRuby,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                val timeLabel = formatRelativeTime(createdAt)
                Text(
                    text = if (isEdited) "$timeLabel · Edited" else timeLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = Tab5aTextSecondary
                )
            }
        }

        if (!isOwnPost) {
            val (btnLabel, btnBg, btnText) = when {
                followStatus == "ACCEPTED" -> Triple("Following", Tab5aFieldBackground, Tab5aTextPrimary)
                followStatus == "PENDING" -> Triple("Requested", Tab5aFieldBackground, Tab5aTextSecondary)
                isPrivate -> Triple("Request", Tab5aFieldBackground, Tab5aTextPrimary)
                else -> Triple("+ Follow", HarissaRed, TahiniIvory)
            }

            TextButton(
                onClick = onFollowClick,
                enabled = !isFollowPending,
                shape = CircleShape,
                colors = ButtonDefaults.textButtonColors(
                    containerColor = btnBg,
                    contentColor = btnText
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                modifier = Modifier.heightIn(min = 36.dp)
            ) {
                Text(
                    text = btnLabel,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    softWrap = false
                )
            }
        } else if (onEditClick != null || onDeleteClick != null) {
            var menuExpanded by remember { mutableStateOf(false) }
            Box {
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
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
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
                            text = { Text("Delete Post", color = HarissaRed) },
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

@Composable
private fun CategoryBadge(category: String) {
    val (emoji, label, bgColor, textColor) = when (category) {
        "RECIPES" -> Quad("🍝", "Recipe", SteamCream, PotBrown)
        "KITCHEN_HACKS" -> Quad("💡", "Kitchen Hack", SteamCream.copy(alpha = 0.7f), PotBrown)
        "REVIEWS" -> Quad("⭐", "Review", Tab5aFieldBackground, Tab5aTextPrimary)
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
private fun KitchenHackHighlightBox(
    caption: String,
    mentions: List<PostMentionDto> = emptyList(),
    onUserMentionClick: ((Long) -> Unit)? = null,
    onKitchenMentionClick: ((Long) -> Unit)? = null
) {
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
        MentionText(
            text = caption,
            mentions = mentions,
            style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 22.sp),
            color = Tab5aTextPrimary,
            onUserMentionClick = onUserMentionClick,
            onKitchenMentionClick = onKitchenMentionClick
        )
    }
}

@Composable
private fun InteractionsBar(
    likesCount: Int,
    commentsCount: Int,
    sharesCount: Int,
    isLiked: Boolean,
    isReposted: Boolean,
    isBookmarked: Boolean,
    isLikePending: Boolean,
    isBookmarkPending: Boolean,
    onLikeClick: () -> Unit,
    onCommentClick: () -> Unit,
    onBookmarkClick: () -> Unit,
    onShareClick: () -> Unit
) {
    val reducedMotion = rememberReducedMotion()
    val likeScale = remember { Animatable(1f) }
    var previousLiked by remember { mutableStateOf(isLiked) }
    LaunchedEffect(isLiked) {
        if (isLiked && !previousLiked && !reducedMotion) {
            likeScale.snapTo(0.8f)
            likeScale.animateTo(
                targetValue = 1.22f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
            )
            likeScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
            )
        }
        previousLiked = isLiked
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Like
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .heightIn(min = 44.dp)
                    .clip(CircleShape)
                    .clickable(enabled = !isLikePending, onClick = onLikeClick)
                    .semantics { stateDescription = if (isLiked) "Liked" else "Not liked" }
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = if (isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = if (isLiked) "Unlike" else "Like",
                    tint = if (isLiked) HarissaRed else Tab5aTextSecondary,
                    modifier = Modifier
                        .size(21.dp)
                        .graphicsLayer {
                            scaleX = likeScale.value
                            scaleY = likeScale.value
                        }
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
                    .heightIn(min = 44.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onCommentClick)
                    .padding(horizontal = 8.dp, vertical = 6.dp)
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

            // Repost / Quote / Share
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .heightIn(min = 44.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onShareClick)
                    .semantics { stateDescription = if (isReposted) "Reposted" else "Not reposted" }
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_repeat),
                    contentDescription = "Repost or share",
                    tint = if (isReposted) HarissaRed else Tab5aTextSecondary,
                    modifier = Modifier.size(20.dp)
                )
                if (sharesCount > 0) {
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = sharesCount.toString(),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isReposted) HarissaRed else Tab5aTextSecondary
                    )
                }
            }
        }

        // Bookmark
        IconButton(
            onClick = onBookmarkClick,
            enabled = !isBookmarkPending,
            modifier = Modifier
                .size(44.dp)
                .semantics { stateDescription = if (isBookmarked) "Saved" else "Not saved" }
        ) {
            Icon(
                painter = painterResource(
                    if (isBookmarked) R.drawable.ic_bookmark_filled else R.drawable.ic_bookmark_border
                ),
                contentDescription = if (isBookmarked) "Remove bookmark" else "Bookmark",
                tint = if (isBookmarked) HarissaRed else Tab5aTextSecondary,
                modifier = Modifier.size(21.dp)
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
        val commentAvatar = remember(comment.author.profileImageUrl) {
            MediaUrlResolver.resolve(comment.author.profileImageUrl)
        }
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(SteamCream),
            contentAlignment = Alignment.Center
        ) {
            if (!commentAvatar.isNullOrBlank()) {
                AsyncImage(
                    model = commentAvatar,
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
internal fun PostMediaGrid(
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

