package com.tab5a.mobile.feature.community

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.tab5a.mobile.R
import com.tab5a.mobile.core.network.CommentResponse
import com.tab5a.mobile.core.network.MediaUrlResolver
import com.tab5a.mobile.core.network.PostResponse
import com.tab5a.mobile.feature.community.components.MentionText
import com.tab5a.mobile.feature.community.components.PostImageViewerDialog
import com.tab5a.mobile.feature.community.components.PostMediaGrid
import com.tab5a.mobile.feature.community.components.QuotedPostPreview
import com.tab5a.mobile.feature.community.components.ShareSheetTarget
import com.tab5a.mobile.feature.community.components.toShareTarget
import com.tab5a.mobile.feature.profile.ProfileFormatters
import com.tab5a.mobile.ui.components.Tab5aEmptyStateCard
import com.tab5a.mobile.ui.components.Tab5aErrorStateCard
import com.tab5a.mobile.ui.components.Tab5aSkeletonBox
import com.tab5a.mobile.ui.components.Tab5aTokens
import com.tab5a.mobile.ui.theme.HarissaRed
import com.tab5a.mobile.ui.theme.PomegranateRuby
import com.tab5a.mobile.ui.theme.PotBrown
import com.tab5a.mobile.ui.theme.SteamCream
import com.tab5a.mobile.ui.theme.Tab5aBackground
import com.tab5a.mobile.ui.theme.Tab5aBorder
import com.tab5a.mobile.ui.theme.Tab5aFieldBackground
import com.tab5a.mobile.ui.theme.Tab5aSurface
import com.tab5a.mobile.ui.theme.Tab5aTextPrimary
import com.tab5a.mobile.ui.theme.Tab5aTextSecondary
import com.tab5a.mobile.ui.theme.TahiniIvory
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val FullTimestampFormatter = DateTimeFormatter.ofPattern("h:mm a · MMM d, yyyy", Locale.US)

@Composable
fun PostDetailScreen(
    postId: Long,
    focusComposerOnOpen: Boolean = false,
    currentUserId: Long? = null,
    currentUserName: String = "",
    currentUserAvatarUrl: String? = null,
    viewModel: PostDetailViewModel = remember(postId) { PostDetailViewModel() },
    onBack: () -> Unit,
    onAuthorClick: (Long) -> Unit,
    onAvatarClick: (displayName: String, imageUrl: String?, userId: Long) -> Unit,
    onKitchenClick: (Long) -> Unit,
    onOpenPost: (Long) -> Unit,
    onOpenShareSheet: (ShareSheetTarget) -> Unit,
    onEditPost: (PostResponse) -> Unit = {},
    onPostDeleted: () -> Unit = {}
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val composerFocusRequester = remember { FocusRequester() }
    var draftComment by rememberSaveable(postId) { mutableStateOf("") }
    var replyingTo by remember(postId) { mutableStateOf<CommentResponse?>(null) }
    var editingCommentId by remember(postId) { mutableStateOf<Long?>(null) }
    var editingCommentDraft by remember(postId) { mutableStateOf("") }
    var commentToDelete by remember { mutableStateOf<CommentResponse?>(null) }
    var confirmDeletePost by remember { mutableStateOf(false) }
    var viewerStartIndex by remember { mutableStateOf<Int?>(null) }
    var didAutoFocus by rememberSaveable(postId) { mutableStateOf(false) }

    BackHandler(onBack = onBack)

    LaunchedEffect(postId) {
        viewModel.load(postId)
    }

    LaunchedEffect(uiState.post != null, focusComposerOnOpen, didAutoFocus) {
        if (focusComposerOnOpen && !didAutoFocus && uiState.post != null) {
            didAutoFocus = true
            try {
                composerFocusRequester.requestFocus()
            } catch (_: Exception) {
                // Ignore if composer not yet attached
            }
        }
    }

    LaunchedEffect(uiState.toastMessage) {
        uiState.toastMessage?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            viewModel.clearToast()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Tab5aBackground)
            .statusBarsPadding()
    ) {
        // Unified Top Bar
        Surface(color = Tab5aSurface, shadowElevation = Tab5aTokens.TopBarElevation) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Tab5aFieldBackground,
                        modifier = Modifier.size(44.dp)
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = Tab5aTextPrimary
                            )
                        }
                    }
                    Text(
                        text = "Post",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = Tab5aTextPrimary
                    )
                }
                HorizontalDivider(color = Tab5aBorder, thickness = 1.dp)
            }
        }

        when {
            uiState.isLoadingPost && uiState.post == null -> {
                PostDetailSkeleton(modifier = Modifier.weight(1f))
            }
            uiState.isUnavailable -> {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Tab5aEmptyStateCard(
                        iconRes = R.drawable.ic_forum,
                        title = "This post is no longer available",
                        subtitle = "It may have been deleted or made private by its author.",
                        actionLabel = "Go back",
                        onAction = onBack
                    )
                }
            }
            uiState.postError != null && uiState.post == null -> {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Tab5aErrorStateCard(
                        title = "Couldn't load post",
                        message = uiState.postError!!,
                        onRetry = { viewModel.load(postId, force = true) }
                    )
                }
            }
            uiState.post != null -> {
                val post = uiState.post!!
                val resolvedImages = remember(post.images) {
                    post.images.mapNotNull { img ->
                        MediaUrlResolver.resolve(img.imageUrl?.takeIf { it.isNotBlank() } ?: img.thumbnailUrl)
                    }
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    item(key = "detail_post") {
                        FullPostSection(
                            post = post,
                            imageUrls = resolvedImages,
                            isOwnPost = currentUserId != null && post.author.id == currentUserId,
                            isLikePending = uiState.isLikePending,
                            isBookmarkPending = uiState.isBookmarkPending,
                            isFollowPending = uiState.isFollowPending,
                            onAuthorClick = { onAuthorClick(post.author.id) },
                            onUserMentionClick = onAuthorClick,
                            onAvatarClick = {
                                onAvatarClick(post.author.name, post.author.profileImageUrl, post.author.id)
                            },
                            onKitchenClick = onKitchenClick,
                            onFollowClick = { viewModel.toggleFollow(currentUserId) },
                            onImageClick = { idx -> viewerStartIndex = idx },
                            onQuotedPostClick = onOpenPost,
                            onLikeClick = viewModel::toggleLike,
                            onCommentClick = {
                                try {
                                    composerFocusRequester.requestFocus()
                                } catch (_: Exception) {
                                }
                            },
                            onShareClick = { onOpenShareSheet(post.toShareTarget()) },
                            onBookmarkClick = viewModel::toggleBookmark,
                            onEditPostClick = { onEditPost(post) },
                            onDeletePostClick = { confirmDeletePost = true }
                        )
                    }

                    item(key = "comments_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Replies (${post.commentsCount})",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = Tab5aTextPrimary
                            )
                        }
                    }

                    when {
                        uiState.isLoadingComments && uiState.comments.isEmpty() -> {
                            items(3) { CommentRowSkeleton() }
                        }
                        uiState.commentsError != null && uiState.comments.isEmpty() -> {
                            item(key = "comments_error") {
                                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                                    Tab5aErrorStateCard(
                                        title = "Couldn't load replies",
                                        message = uiState.commentsError!!,
                                        onRetry = viewModel::retryComments
                                    )
                                }
                            }
                        }
                        uiState.comments.isEmpty() -> {
                            item(key = "comments_empty") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 24.dp, vertical = 28.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "No replies yet. Be the first to comment!",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Tab5aTextSecondary
                                    )
                                }
                            }
                        }
                        else -> {
                            items(uiState.comments, key = { "c_${it.id}" }) { comment ->
                                val isExpanded = comment.id in uiState.expandedThreadIds
                                val startReply: (CommentResponse) -> Unit = { target ->
                                    replyingTo = target
                                    try {
                                        composerFocusRequester.requestFocus()
                                    } catch (_: Exception) {
                                    }
                                }
                                CommentRow(
                                    comment = comment,
                                    isReply = false,
                                    canEdit = currentUserId != null && comment.author.id == currentUserId,
                                    canDelete = currentUserId != null &&
                                        (comment.author.id == currentUserId || post.author.id == currentUserId),
                                    isEditingInline = editingCommentId == comment.id,
                                    editDraft = if (editingCommentId == comment.id) editingCommentDraft else "",
                                    isSavingEdit = comment.id in uiState.editingCommentIds,
                                    isDeleting = comment.id in uiState.deletingCommentIds,
                                    onAuthorClick = { onAuthorClick(comment.author.id) },
                                    onAvatarClick = {
                                        onAvatarClick(comment.author.name, comment.author.profileImageUrl, comment.author.id)
                                    },
                                    onKitchenClick = onKitchenClick,
                                    onReplyToUserClick = onAuthorClick,
                                    onReplyClick = { startReply(comment) },
                                    onStartEdit = {
                                        editingCommentId = comment.id
                                        editingCommentDraft = comment.content
                                    },
                                    onEditDraftChange = { next ->
                                        if (next.length <= PostDetailViewModel.MAX_COMMENT_LENGTH) {
                                            editingCommentDraft = next
                                        }
                                    },
                                    onCancelEdit = {
                                        editingCommentId = null
                                        editingCommentDraft = ""
                                    },
                                    onSaveEdit = {
                                        viewModel.editComment(comment.id, editingCommentDraft) {
                                            editingCommentId = null
                                            editingCommentDraft = ""
                                        }
                                    },
                                    onDeleteClick = { commentToDelete = comment }
                                )

                                if (comment.replies.isNotEmpty()) {
                                    val replyCount = comment.replies.size
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 58.dp, end = 16.dp, bottom = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        TextButton(
                                            onClick = { viewModel.toggleThreadExpanded(comment.id) },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                            modifier = Modifier.heightIn(min = 36.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .width(18.dp)
                                                    .height(1.dp)
                                                    .background(Tab5aBorder)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = if (isExpanded) {
                                                    "Hide replies"
                                                } else {
                                                    "View $replyCount ${if (replyCount == 1) "reply" else "replies"}"
                                                },
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = HarissaRed
                                            )
                                        }
                                    }

                                    if (isExpanded) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 24.dp, bottom = 4.dp)
                                        ) {
                                            comment.replies.forEach { reply ->
                                                    CommentRow(
                                                        comment = reply,
                                                        isReply = true,
                                                        canEdit = currentUserId != null && reply.author.id == currentUserId,
                                                        canDelete = currentUserId != null &&
                                                            (reply.author.id == currentUserId || post.author.id == currentUserId),
                                                        isEditingInline = editingCommentId == reply.id,
                                                        editDraft = if (editingCommentId == reply.id) editingCommentDraft else "",
                                                        isSavingEdit = reply.id in uiState.editingCommentIds,
                                                        isDeleting = reply.id in uiState.deletingCommentIds,
                                                        onAuthorClick = { onAuthorClick(reply.author.id) },
                                                        onAvatarClick = {
                                                            onAvatarClick(reply.author.name, reply.author.profileImageUrl, reply.author.id)
                                                        },
                                                        onKitchenClick = onKitchenClick,
                                                        onReplyToUserClick = onAuthorClick,
                                                        onReplyClick = { startReply(reply) },
                                                        onStartEdit = {
                                                            editingCommentId = reply.id
                                                            editingCommentDraft = reply.content
                                                        },
                                                        onEditDraftChange = { next ->
                                                            if (next.length <= PostDetailViewModel.MAX_COMMENT_LENGTH) {
                                                                editingCommentDraft = next
                                                            }
                                                        },
                                                        onCancelEdit = {
                                                            editingCommentId = null
                                                            editingCommentDraft = ""
                                                        },
                                                        onSaveEdit = {
                                                            viewModel.editComment(reply.id, editingCommentDraft) {
                                                                editingCommentId = null
                                                                editingCommentDraft = ""
                                                            }
                                                        },
                                                        onDeleteClick = { commentToDelete = reply }
                                                    )
                                                }
                                        }
                                    }
                                }

                                HorizontalDivider(
                                    color = Tab5aBorder.copy(alpha = 0.45f),
                                    modifier = Modifier.padding(start = 66.dp, end = 16.dp)
                                )
                            }

                            if (uiState.commentsHasNext) {
                                item(key = "load_more_comments") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 12.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (uiState.isLoadingMoreComments) {
                                            CircularProgressIndicator(
                                                color = HarissaRed,
                                                modifier = Modifier.size(24.dp),
                                                strokeWidth = 2.5.dp
                                            )
                                        } else {
                                            OutlinedButton(
                                                onClick = viewModel::loadMoreComments,
                                                shape = CircleShape,
                                                border = BorderStroke(1.dp, Tab5aBorder)
                                            ) {
                                                Text(
                                                    text = "Load more comments",
                                                    color = HarissaRed,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Sticky Bottom Reply Composer
                Surface(
                    color = Tab5aSurface,
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        HorizontalDivider(color = Tab5aBorder, thickness = 1.dp)
                        replyingTo?.let { target ->
                            val label = target.author.handle?.takeIf { it.isNotBlank() }?.let { "@$it" }
                                ?: target.author.name
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Tab5aFieldBackground)
                                    .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Replying to $label",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = Tab5aTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { replyingTo = null },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Cancel reply",
                                        tint = Tab5aTextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            HorizontalDivider(color = Tab5aBorder.copy(alpha = 0.5f), thickness = 1.dp)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val myAvatar = remember(currentUserAvatarUrl) {
                                MediaUrlResolver.resolve(currentUserAvatarUrl)
                            }
                            Box(
                                modifier = Modifier
                                    .padding(bottom = 4.dp)
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(SteamCream),
                                contentAlignment = Alignment.Center
                            ) {
                                if (!myAvatar.isNullOrBlank()) {
                                    AsyncImage(
                                        model = myAvatar,
                                        contentDescription = "Your avatar",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Text(
                                        text = currentUserName.ifBlank { "U" }.take(1).uppercase(),
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PotBrown
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = draftComment,
                                onValueChange = { next ->
                                    if (next.length <= PostDetailViewModel.MAX_COMMENT_LENGTH) {
                                        draftComment = next
                                    }
                                },
                                placeholder = {
                                    Text(
                                        text = if (replyingTo != null) "Write a reply..." else "Post your reply...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Tab5aTextSecondary
                                    )
                                },
                                enabled = !uiState.isSubmittingComment,
                                maxLines = 4,
                                shape = RoundedCornerShape(22.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = Tab5aFieldBackground,
                                    unfocusedContainerColor = Tab5aFieldBackground,
                                    focusedBorderColor = HarissaRed,
                                    unfocusedBorderColor = Tab5aBorder,
                                    focusedTextColor = Tab5aTextPrimary,
                                    unfocusedTextColor = Tab5aTextPrimary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .focusRequester(composerFocusRequester)
                            )

                            val canSend = draftComment.trim().isNotEmpty() && !uiState.isSubmittingComment
                            Button(
                                onClick = {
                                    val parentId = replyingTo?.id
                                    viewModel.addComment(draftComment, parentCommentId = parentId) {
                                        draftComment = ""
                                        replyingTo = null
                                        if (parentId == null) {
                                            scope.launch {
                                                val lastIdx = (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                                                listState.animateScrollToItem(lastIdx)
                                            }
                                        }
                                    }
                                },
                                enabled = canSend,
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = HarissaRed,
                                    contentColor = TahiniIvory
                                ),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .padding(bottom = 2.dp)
                                    .height(44.dp)
                            ) {
                                if (uiState.isSubmittingComment) {
                                    CircularProgressIndicator(
                                        color = TahiniIvory,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp)
                                    )
                                } else {
                                    Text("Reply", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                viewerStartIndex?.let { start ->
                    PostImageViewerDialog(
                        imageUrls = resolvedImages,
                        initialIndex = start,
                        onDismiss = { viewerStartIndex = null }
                    )
                }
            }
        }
    }

    commentToDelete?.let { target ->
        val replyCount = if (target.parentCommentId == null) target.replies.size else 0
        val message = if (replyCount > 0) {
            "This will permanently remove this comment and $replyCount ${if (replyCount == 1) "reply" else "replies"}."
        } else {
            "This reply will be permanently removed."
        }
        AlertDialog(
            onDismissRequest = { commentToDelete = null },
            title = { Text(if (target.parentCommentId == null) "Delete comment?" else "Delete reply?", fontWeight = FontWeight.Bold) },
            text = { Text(message) },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteComment(target.id)
                        commentToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = HarissaRed)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { commentToDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (confirmDeletePost) {
        AlertDialog(
            onDismissRequest = { confirmDeletePost = false },
            title = { Text("Delete post?", fontWeight = FontWeight.Bold) },
            text = { Text("This post will be permanently removed.") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDeletePost = false
                        viewModel.deletePost {
                            Toast.makeText(context, "Post deleted", Toast.LENGTH_SHORT).show()
                            onPostDeleted()
                        }
                    },
                    enabled = !uiState.isDeletingPost,
                    colors = ButtonDefaults.buttonColors(containerColor = HarissaRed)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeletePost = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun FullPostSection(
    post: PostResponse,
    imageUrls: List<String>,
    isOwnPost: Boolean,
    isLikePending: Boolean,
    isBookmarkPending: Boolean,
    isFollowPending: Boolean,
    onAuthorClick: () -> Unit,
    onUserMentionClick: (Long) -> Unit = {},
    onAvatarClick: () -> Unit,
    onKitchenClick: (Long) -> Unit,
    onFollowClick: () -> Unit,
    onImageClick: (Int) -> Unit,
    onQuotedPostClick: (Long) -> Unit,
    onLikeClick: () -> Unit,
    onCommentClick: () -> Unit,
    onShareClick: () -> Unit,
    onBookmarkClick: () -> Unit,
    onEditPostClick: () -> Unit = {},
    onDeletePostClick: () -> Unit = {}
) {
    val avatarUrl = remember(post.author.profileImageUrl) {
        MediaUrlResolver.resolve(post.author.profileImageUrl)
    }
    val kitchen = post.author.ownedKitchen?.takeIf { it.name.isNotBlank() }
    val fullTimestamp = remember(post.createdAt) {
        try {
            FullTimestampFormatter.format(Instant.parse(post.createdAt).atZone(ZoneId.systemDefault()))
        } catch (_: Exception) {
            ProfileFormatters.formatRelativeTime(post.createdAt)
        }
    }

    Surface(color = Tab5aSurface, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(SteamCream)
                        .clickable(onClick = onAvatarClick),
                    contentAlignment = Alignment.Center
                ) {
                    if (!avatarUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = avatarUrl,
                            contentDescription = "${post.author.name} profile photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text(
                            text = post.author.name.take(1).uppercase(),
                            style = MaterialTheme.typography.titleMedium,
                            color = PotBrown
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .clickable(onClick = onAuthorClick)
                    ) {
                        Text(
                            text = post.author.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Tab5aTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (post.author.isVerified) {
                            Icon(
                                painter = painterResource(R.drawable.ic_verified),
                                contentDescription = "Verified",
                                tint = HarissaRed,
                                modifier = Modifier.size(16.dp)
                            )
                        } else if (post.author.isPrivate) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = "Private Account",
                                tint = Tab5aTextSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    if (kitchen != null) {
                        val kid = kitchen.id
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = if (kid != null) {
                                Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .clickable { onKitchenClick(kid) }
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
                                text = kitchen.name,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = PomegranateRuby,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (!isOwnPost) {
                    val (label, bg, fg) = when {
                        post.authorFollowStatus == "ACCEPTED" -> Triple("Following", Tab5aFieldBackground, Tab5aTextPrimary)
                        post.authorFollowStatus == "PENDING" -> Triple("Requested", Tab5aFieldBackground, Tab5aTextSecondary)
                        post.author.isPrivate -> Triple("Request", Tab5aFieldBackground, Tab5aTextPrimary)
                        else -> Triple("+ Follow", HarissaRed, TahiniIvory)
                    }
                    TextButton(
                        onClick = onFollowClick,
                        enabled = !isFollowPending,
                        shape = CircleShape,
                        colors = ButtonDefaults.textButtonColors(containerColor = bg, contentColor = fg),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.heightIn(min = 38.dp)
                    ) {
                        Text(label, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, maxLines = 1, softWrap = false)
                    }
                } else {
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
                        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                            DropdownMenuItem(
                                text = { Text("Edit Post") },
                                onClick = {
                                    menuExpanded = false
                                    onEditPostClick()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Delete Post", color = HarissaRed) },
                                onClick = {
                                    menuExpanded = false
                                    onDeletePostClick()
                                }
                            )
                        }
                    }
                }
            }

            if (!post.title.isNullOrBlank()) {
                Text(
                    text = post.title,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = Tab5aTextPrimary
                )
            }

            if (!post.caption.isNullOrBlank()) {
                MentionText(
                    text = post.caption,
                    mentions = post.mentions,
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp, lineHeight = 24.sp),
                    color = Tab5aTextPrimary,
                    onUserMentionClick = onUserMentionClick,
                    onKitchenMentionClick = onKitchenClick
                )
            }

            if (imageUrls.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Tab5aFieldBackground)
                ) {
                    PostMediaGrid(imageUrls = imageUrls, onImageClick = onImageClick)
                }
            }

            if (post.hasQuotedPost) {
                QuotedPostPreview(
                    quoted = post.quotedPost,
                    onClick = onQuotedPostClick,
                    onUserMentionClick = onUserMentionClick,
                    onKitchenMentionClick = onKitchenClick
                )
            }

            val isEdited = post.isEdited || post.editedAt != null
            if (fullTimestamp.isNotEmpty() || isEdited) {
                Text(
                    text = when {
                        fullTimestamp.isNotEmpty() && isEdited -> "$fullTimestamp · Edited"
                        isEdited -> "Edited"
                        else -> fullTimestamp
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Tab5aTextSecondary
                )
            }

            HorizontalDivider(color = Tab5aBorder.copy(alpha = 0.6f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatChip(count = post.repostsCount, label = if (post.repostsCount == 1) "Repost" else "Reposts")
                StatChip(count = post.quotesCount, label = if (post.quotesCount == 1) "Quote" else "Quotes")
                StatChip(count = post.likesCount, label = if (post.likesCount == 1) "Like" else "Likes")
                StatChip(count = post.commentsCount, label = if (post.commentsCount == 1) "Reply" else "Replies")
            }

            HorizontalDivider(color = Tab5aBorder.copy(alpha = 0.6f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onCommentClick, modifier = Modifier.size(44.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_chat_bubble_outline),
                        contentDescription = "Reply",
                        tint = Tab5aTextSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                IconButton(
                    onClick = onShareClick,
                    modifier = Modifier
                        .size(44.dp)
                        .semantics { stateDescription = if (post.isRepostedByMe) "Reposted" else "Not reposted" }
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_repeat),
                        contentDescription = "Repost or share",
                        tint = if (post.isRepostedByMe) HarissaRed else Tab5aTextSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                IconButton(
                    onClick = onLikeClick,
                    enabled = !isLikePending,
                    modifier = Modifier
                        .size(44.dp)
                        .semantics { stateDescription = if (post.isLikedByMe) "Liked" else "Not liked" }
                ) {
                    Icon(
                        imageVector = if (post.isLikedByMe) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = if (post.isLikedByMe) "Unlike" else "Like",
                        tint = if (post.isLikedByMe) HarissaRed else Tab5aTextSecondary,
                        modifier = Modifier.size(23.dp)
                    )
                }
                IconButton(
                    onClick = onBookmarkClick,
                    enabled = !isBookmarkPending,
                    modifier = Modifier
                        .size(44.dp)
                        .semantics { stateDescription = if (post.isBookmarked) "Saved" else "Not saved" }
                ) {
                    Icon(
                        painter = painterResource(
                            if (post.isBookmarked) R.drawable.ic_bookmark_filled else R.drawable.ic_bookmark_border
                        ),
                        contentDescription = if (post.isBookmarked) "Remove bookmark" else "Bookmark",
                        tint = if (post.isBookmarked) HarissaRed else Tab5aTextSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
        HorizontalDivider(color = Tab5aBorder, thickness = 1.dp)
        }
    }
}

@Composable
private fun StatChip(count: Int, label: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = ProfileFormatters.formatCompactCount(count.toLong()),
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = Tab5aTextPrimary
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = Tab5aTextSecondary
        )
    }
}

@Composable
private fun CommentRow(
    comment: CommentResponse,
    isReply: Boolean,
    canEdit: Boolean,
    canDelete: Boolean,
    isEditingInline: Boolean,
    editDraft: String,
    isSavingEdit: Boolean,
    isDeleting: Boolean,
    onAuthorClick: () -> Unit,
    onAvatarClick: () -> Unit,
    onKitchenClick: (Long) -> Unit,
    onReplyToUserClick: (Long) -> Unit,
    onReplyClick: () -> Unit,
    onStartEdit: () -> Unit,
    onEditDraftChange: (String) -> Unit,
    onCancelEdit: () -> Unit,
    onSaveEdit: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val avatarUrl = remember(comment.author.profileImageUrl) {
        MediaUrlResolver.resolve(comment.author.profileImageUrl)
    }
    val kitchen = comment.author.ownedKitchen?.takeIf { it.name.isNotBlank() }
    val relativeTime = remember(comment.createdAt) {
        ProfileFormatters.formatRelativeTime(comment.createdAt)
    }
    val isEdited = comment.isEdited || comment.editedAt != null
    val avatarSize = if (isReply) 30.dp else 40.dp
    val showMenu = canEdit || canDelete

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = if (isReply) 10.dp else 16.dp,
                end = 8.dp,
                top = if (isReply) 8.dp else 12.dp,
                bottom = 6.dp
            ),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        if (isReply) {
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .height(34.dp)
                    .background(Tab5aBorder)
            )
        }
        Box(
            modifier = Modifier
                .size(avatarSize)
                .clip(CircleShape)
                .background(SteamCream)
                .clickable(onClick = onAvatarClick),
            contentAlignment = Alignment.Center
        ) {
            if (!avatarUrl.isNullOrBlank()) {
                AsyncImage(
                    model = avatarUrl,
                    contentDescription = "${comment.author.name} avatar",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    text = comment.author.name.take(1).uppercase(),
                    fontSize = if (isReply) 12.sp else 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = PotBrown
                )
            }
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = comment.author.name,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = Tab5aTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .clip(RoundedCornerShape(4.dp))
                        .clickable(onClick = onAuthorClick)
                )
                if (comment.author.isVerified) {
                    Icon(
                        painter = painterResource(R.drawable.ic_verified),
                        contentDescription = "Verified",
                        tint = HarissaRed,
                        modifier = Modifier.size(14.dp)
                    )
                }
                val meta = buildString {
                    if (relativeTime.isNotEmpty()) append("· $relativeTime")
                    if (isEdited) append(" · Edited")
                }
                if (meta.isNotEmpty()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = Tab5aTextSecondary,
                        maxLines = 1
                    )
                }
            }
            if (kitchen != null) {
                val kid = kitchen.id
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = if (kid != null) {
                        Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .clickable { onKitchenClick(kid) }
                    } else {
                        Modifier
                    }
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_storefront),
                        contentDescription = null,
                        tint = PomegranateRuby,
                        modifier = Modifier.size(11.dp)
                    )
                    Text(
                        text = kitchen.name,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = PomegranateRuby,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (isReply) {
                val replyLabel = comment.replyToAuthorHandle?.takeIf { it.isNotBlank() }?.let { "@$it" }
                    ?: comment.replyToAuthorName?.takeIf { it.isNotBlank() }
                if (replyLabel != null) {
                    val rid = comment.replyToUserId
                    Text(
                        text = "Replying to $replyLabel",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = HarissaRed,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = if (rid != null && rid > 0L) {
                            Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable { onReplyToUserClick(rid) }
                        } else Modifier
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            if (isEditingInline) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = editDraft,
                        onValueChange = onEditDraftChange,
                        enabled = !isSavingEdit,
                        maxLines = 4,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Tab5aFieldBackground,
                            unfocusedContainerColor = Tab5aFieldBackground,
                            focusedBorderColor = HarissaRed,
                            unfocusedBorderColor = Tab5aBorder,
                            focusedTextColor = Tab5aTextPrimary,
                            unfocusedTextColor = Tab5aTextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = onSaveEdit,
                            enabled = !isSavingEdit && editDraft.trim().isNotEmpty(),
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = HarissaRed, contentColor = TahiniIvory),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                            modifier = Modifier.height(36.dp)
                        ) {
                            if (isSavingEdit) {
                                CircularProgressIndicator(color = TahiniIvory, strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                            } else {
                                Text("Save", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        TextButton(
                            onClick = onCancelEdit,
                            enabled = !isSavingEdit,
                            modifier = Modifier.height(36.dp)
                        ) {
                            Text("Cancel", fontSize = 12.sp, color = Tab5aTextSecondary)
                        }
                    }
                }
            } else {
                Text(
                    text = comment.content,
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                    color = Tab5aTextPrimary
                )
                TextButton(
                    onClick = onReplyClick,
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                    modifier = Modifier.heightIn(min = 32.dp)
                ) {
                    Text(
                        text = "Reply",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Tab5aTextSecondary
                    )
                }
            }
        }

        if (showMenu) {
            var menuExpanded by remember { mutableStateOf(false) }
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    enabled = !isDeleting && !isSavingEdit,
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Comment options",
                        tint = if (isDeleting) Color.Gray else Tab5aTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    if (canEdit) {
                        DropdownMenuItem(
                            text = { Text("Edit") },
                            onClick = {
                                menuExpanded = false
                                onStartEdit()
                            }
                        )
                    }
                    if (canDelete) {
                        DropdownMenuItem(
                            text = { Text("Delete", color = HarissaRed) },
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
private fun PostDetailSkeleton(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Tab5aSkeletonBox(shape = CircleShape, modifier = Modifier.size(48.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Tab5aSkeletonBox(modifier = Modifier.width(140.dp).height(14.dp))
                Tab5aSkeletonBox(modifier = Modifier.width(90.dp).height(11.dp))
            }
        }
        Tab5aSkeletonBox(modifier = Modifier.fillMaxWidth().height(16.dp))
        Tab5aSkeletonBox(modifier = Modifier.fillMaxWidth(0.8f).height(16.dp))
        Tab5aSkeletonBox(shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().height(180.dp))
    }
}

@Composable
private fun CommentRowSkeleton() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Tab5aSkeletonBox(shape = CircleShape, modifier = Modifier.size(40.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
            Tab5aSkeletonBox(modifier = Modifier.width(110.dp).height(12.dp))
            Tab5aSkeletonBox(modifier = Modifier.fillMaxWidth(0.9f).height(12.dp))
        }
    }
}
