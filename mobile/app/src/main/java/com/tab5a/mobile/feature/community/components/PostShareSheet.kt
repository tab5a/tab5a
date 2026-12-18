package com.tab5a.mobile.feature.community.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tab5a.mobile.R
import com.tab5a.mobile.core.network.CommunityPostDto
import com.tab5a.mobile.core.network.PostAuthorResponse
import com.tab5a.mobile.core.network.PostResponse
import com.tab5a.mobile.core.network.QuotedPostSummaryDto
import com.tab5a.mobile.feature.community.canonicalPostUrl
import com.tab5a.mobile.ui.theme.HarissaRed
import com.tab5a.mobile.ui.theme.RosewaterWash
import com.tab5a.mobile.ui.theme.Tab5aBorder
import com.tab5a.mobile.ui.theme.Tab5aFieldBackground
import com.tab5a.mobile.ui.theme.Tab5aSurface
import com.tab5a.mobile.ui.theme.Tab5aTextPrimary
import com.tab5a.mobile.ui.theme.Tab5aTextSecondary

/** Shared snapshot of a post for the X-style Repost / Quote / Share bottom sheet & QuotePostScreen. */
data class ShareSheetTarget(
    val postId: Long,
    val authorName: String,
    val caption: String?,
    val category: String,
    val isRepostedByMe: Boolean,
    val repostsCount: Int,
    val quotesCount: Int,
    val quotedSummary: QuotedPostSummaryDto
)

fun PostResponse.toShareTarget(): ShareSheetTarget {
    val firstImg = images.minByOrNull { it.displayOrder }
    val thumb = firstImg?.thumbnailUrl?.takeIf { it.isNotBlank() } ?: firstImg?.imageUrl
    return ShareSheetTarget(
        postId = id,
        authorName = author.name,
        caption = caption,
        category = category,
        isRepostedByMe = isRepostedByMe,
        repostsCount = repostsCount,
        quotesCount = quotesCount,
        quotedSummary = QuotedPostSummaryDto(
            id = id,
            authorId = author.id,
            author = author,
            category = category,
            title = title,
            caption = caption,
            isPublic = isPublic,
            thumbnailUrl = thumb,
            imageCount = images.size,
            createdAt = createdAt
        )
    )
}

fun CommunityPostDto.toShareTarget(): ShareSheetTarget {
    val firstImg = images.minByOrNull { it.displayOrder }
    val thumb = firstImg?.thumbnailUrl?.takeIf { it.isNotBlank() } ?: firstImg?.imageUrl
    val summaryAuthor = author?.let {
        PostAuthorResponse(
            id = it.id,
            name = it.name,
            profileImageUrl = it.profileImageUrl,
            isVerified = it.isVerified,
            isPrivate = false,
            ownedKitchen = it.ownedKitchen
        )
    }
    return ShareSheetTarget(
        postId = id,
        authorName = author?.name?.takeIf { it.isNotBlank() } ?: "Tab5a member",
        caption = caption,
        category = category,
        isRepostedByMe = isRepostedByMe,
        repostsCount = repostsCount,
        quotesCount = quotesCount,
        quotedSummary = QuotedPostSummaryDto(
            id = id,
            authorId = authorId,
            author = summaryAuthor,
            category = category,
            title = title,
            caption = caption,
            isPublic = isPublic,
            thumbnailUrl = thumb,
            imageCount = images.size,
            createdAt = createdAt
        )
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PostShareSheet(
    target: ShareSheetTarget,
    isRepostPending: Boolean = false,
    onDismiss: () -> Unit,
    onToggleRepost: () -> Unit,
    onQuoteClick: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val postUrl = canonicalPostUrl(target.postId)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Tab5aSurface,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        modifier = Modifier.onPreviewKeyEvent { event ->
            if (event.type == KeyEventType.KeyUp && event.key == Key.Escape) {
                onDismiss()
                true
            } else {
                false
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 4.dp)
        ) {
            ShareActionRow(
                iconRes = R.drawable.ic_repeat,
                title = if (target.isRepostedByMe) "Undo Repost" else "Repost",
                subtitle = if (target.isRepostedByMe) {
                    "Remove this repost from your feed and profile"
                } else {
                    "Share ${target.authorName}'s post with your followers"
                },
                tint = if (target.isRepostedByMe) HarissaRed else Tab5aTextPrimary,
                badgeBackground = if (target.isRepostedByMe) RosewaterWash else Tab5aFieldBackground,
                enabled = !isRepostPending,
                onClick = {
                    onToggleRepost()
                    onDismiss()
                }
            )

            HorizontalDivider(color = Tab5aBorder.copy(alpha = 0.6f))

            ShareActionRow(
                iconRes = R.drawable.ic_format_quote,
                title = "Quote",
                subtitle = "Add your own thoughts above this post",
                tint = Tab5aTextPrimary,
                badgeBackground = Tab5aFieldBackground,
                onClick = {
                    onDismiss()
                    onQuoteClick()
                }
            )

            HorizontalDivider(color = Tab5aBorder.copy(alpha = 0.6f))

            ShareActionRow(
                iconRes = R.drawable.ic_share,
                title = "Share Link",
                subtitle = "Send via another app",
                tint = Tab5aTextPrimary,
                badgeBackground = Tab5aFieldBackground,
                onClick = {
                    val snippet = target.caption?.trim()?.take(120)?.takeIf { it.isNotEmpty() }
                    val shareText = if (snippet != null) {
                        "${target.authorName} on Tab5a: \"$snippet\"\n$postUrl"
                    } else {
                        "Check out ${target.authorName}'s post on Tab5a\n$postUrl"
                    }
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "Tab5a Post")
                        putExtra(Intent.EXTRA_TEXT, shareText)
                    }
                    try {
                        context.startActivity(Intent.createChooser(sendIntent, "Share post"))
                    } catch (_: Exception) {
                        copyLinkToClipboard(context, postUrl)
                    }
                    onDismiss()
                }
            )

            HorizontalDivider(color = Tab5aBorder.copy(alpha = 0.6f))

            ShareActionRow(
                iconRes = R.drawable.ic_content_copy,
                title = "Copy Link",
                subtitle = postUrl,
                tint = Tab5aTextPrimary,
                badgeBackground = Tab5aFieldBackground,
                onClick = {
                    copyLinkToClipboard(context, postUrl)
                    onDismiss()
                }
            )

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

private fun copyLinkToClipboard(context: Context, url: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText("Tab5a Post Link", url))
    Toast.makeText(context, "Link copied!", Toast.LENGTH_SHORT).show()
}

@Composable
private fun ShareActionRow(
    @DrawableRes iconRes: Int,
    title: String,
    subtitle: String,
    tint: Color,
    badgeBackground: Color,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(badgeBackground),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = tint
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Tab5aTextSecondary,
                maxLines = 1
            )
        }
    }
}
