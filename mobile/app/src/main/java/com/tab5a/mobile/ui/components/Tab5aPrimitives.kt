package com.tab5a.mobile.ui.components

import android.provider.Settings
import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tab5a.mobile.ui.theme.HarissaRed
import com.tab5a.mobile.ui.theme.RosewaterWash
import com.tab5a.mobile.ui.theme.Tab5aBorder
import com.tab5a.mobile.ui.theme.Tab5aErrorContainer
import com.tab5a.mobile.ui.theme.Tab5aFieldBackground
import com.tab5a.mobile.ui.theme.Tab5aOnError
import com.tab5a.mobile.ui.theme.Tab5aSurface
import com.tab5a.mobile.ui.theme.Tab5aTextPrimary
import com.tab5a.mobile.ui.theme.Tab5aTextSecondary

/**
 * Canonical design tokens & shared primitives unifying all 4 main tabs
 * (Home, My Kitchen / Orders, Community, Profile) under the Group B + Pomegranate & Pistachio standard.
 */
object Tab5aTokens {
    val ScreenHorizontalPadding = 16.dp
    val SectionSpacing = 14.dp
    val CardRadius = 16.dp
    val CardPadding = 16.dp
    val CardElevation = 2.dp
    val CardBorderColor: Color = Tab5aBorder.copy(alpha = 0.6f)
    val SearchFieldRadius = 16.dp
    val MinTouchTarget = 44.dp
    val TopBarElevation = 2.dp
    val BottomNavClearance = 24.dp
    val FabBottomClearance = 96.dp
    val ScreenContentPadding = PaddingValues(
        start = ScreenHorizontalPadding,
        end = ScreenHorizontalPadding,
        top = 12.dp,
        bottom = BottomNavClearance
    )
}

/**
 * Standard elevated card matching Community's PostCard & Home's warm parchment aesthetic.
 */
@Composable
fun Tab5aCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(Tab5aTokens.CardRadius),
    containerColor: Color = Tab5aSurface,
    borderColor: Color = Tab5aTokens.CardBorderColor,
    shadowElevation: Dp = Tab5aTokens.CardElevation,
    contentPadding: PaddingValues = PaddingValues(Tab5aTokens.CardPadding),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val cardModifier = if (onClick != null) {
        modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClick = onClick)
    } else {
        modifier.fillMaxWidth()
    }
    Surface(
        color = containerColor,
        shape = shape,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = shadowElevation,
        modifier = cardModifier
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

/**
 * Shared top app bar surface with consistent padding, elevation, and bottom hairline divider.
 */
@Composable
fun Tab5aTopBar(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = Tab5aTokens.ScreenHorizontalPadding, vertical = 12.dp),
    showBottomDivider: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        color = Tab5aSurface,
        shadowElevation = Tab5aTokens.TopBarElevation,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(contentPadding),
                content = content
            )
            if (showBottomDivider) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Tab5aBorder)
                )
            }
        }
    }
}

/**
 * Unified filter pill with >= 44.dp touch target and Pomegranate active styling.
 */
@Composable
fun Tab5aFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badgeCount: Int? = null,
    leadingContent: (@Composable RowScope.() -> Unit)? = null
) {
    val bgColor = if (selected) HarissaRed else Tab5aSurface
    val borderColor = if (selected) HarissaRed else Tab5aBorder
    val textColor = if (selected) Tab5aSurface else Tab5aTextPrimary

    Box(
        modifier = modifier
            .heightIn(min = Tab5aTokens.MinTouchTarget)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .semantics {
                role = Role.Tab
                this.selected = selected
                contentDescription = if (badgeCount != null && badgeCount > 0) "$label, $badgeCount" else label
            },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = bgColor,
            shape = CircleShape,
            border = BorderStroke(1.dp, borderColor)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                leadingContent?.invoke(this)
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = textColor
                    ),
                    maxLines = 1,
                    softWrap = false
                )
                if (badgeCount != null && badgeCount > 0) {
                    Box(
                        modifier = Modifier
                            .height(18.dp)
                            .clip(CircleShape)
                            .background(if (selected) Tab5aSurface.copy(alpha = 0.22f) else RosewaterWash)
                            .padding(horizontal = 5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) Tab5aSurface else HarissaRed,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

/**
 * Returns true when system animator duration scale is disabled (reduced motion accessibility setting).
 */
@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        } catch (_: Exception) {
            false
        }
    }
}

/**
 * Shared motion tokens keeping search bar expansion, tab-mode morphing,
 * sliding indicators, and content transitions cohesive across the app.
 */
object Tab5aMotion {
    const val SearchMorphDurationMs = 400
    const val TabSwitchDurationMs = 340
    const val ReducedMotionFadeMs = 90
    val DecelerateEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
    val MorphSlideOffset = 5.dp
}

/**
 * Full-width segmented pill control with a GPU-composited sliding active indicator
 * and optional synchronized dual-mode label morphing ([secondaryLabels] + [morphProgress] in 0f..1f).
 * Respects system reduced-motion preferences and RTL layout direction, with fixed 44.dp height.
 */
@Composable
fun Tab5aSegmentedControl(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    secondaryLabels: List<String>? = null,
    morphProgress: Float = 0f,
    indicatorDurationMs: Int = Tab5aMotion.TabSwitchDurationMs
) {
    if (labels.isEmpty()) return
    val reducedMotion = rememberReducedMotion()
    val density = LocalDensity.current
    val dirSign = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1f else 1f
    val safeIndex = selectedIndex.coerceIn(0, labels.lastIndex)
    val clampedMorph = morphProgress.coerceIn(0f, 1f)
    val morphOffsetPx = with(density) { Tab5aMotion.MorphSlideOffset.toPx() }
    val gap = 4.dp

    Surface(
        color = Tab5aFieldBackground,
        shape = CircleShape,
        modifier = modifier.fillMaxWidth()
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp)
        ) {
            val segmentWidth = (maxWidth - gap * (labels.size - 1)) / labels.size
            val targetOffset = (segmentWidth + gap) * safeIndex
            val indicatorOffset by animateDpAsState(
                targetValue = targetOffset,
                animationSpec = if (reducedMotion) {
                    snap()
                } else {
                    tween(durationMillis = indicatorDurationMs, easing = Tab5aMotion.DecelerateEasing)
                },
                label = "SegmentedIndicatorOffset"
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(Tab5aTokens.MinTouchTarget)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .width(segmentWidth)
                        .fillMaxHeight()
                        .graphicsLayer {
                            translationX = with(density) { indicatorOffset.toPx() } * dirSign
                        }
                        .clip(CircleShape)
                        .background(HarissaRed)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight()
                        .semantics {
                            collectionInfo = CollectionInfo(rowCount = 1, columnCount = labels.size)
                        },
                    horizontalArrangement = Arrangement.spacedBy(gap)
                ) {
                    labels.forEachIndexed { index, label ->
                        val isSelected = index == safeIndex
                        val secondary = secondaryLabels?.getOrNull(index)
                        val activeA11yLabel = if (secondary != null && clampedMorph >= 0.5f) secondary else label
                        val textColor by animateColorAsState(
                            targetValue = if (isSelected) Tab5aSurface else Tab5aTextSecondary,
                            animationSpec = if (reducedMotion) {
                                snap()
                            } else {
                                tween(durationMillis = (indicatorDurationMs * 0.6f).toInt(), easing = Tab5aMotion.DecelerateEasing)
                            },
                            label = "SegmentedTextColor"
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .clickable { onSelect(index) }
                                .semantics {
                                    role = Role.Tab
                                    selected = isSelected
                                    contentDescription = activeA11yLabel
                                }
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (secondary == null || clampedMorph == 0f) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = textColor
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            } else {
                                val primaryAlpha = (1f - clampedMorph * 1.6f).coerceIn(0f, 1f)
                                val secondaryAlpha = ((clampedMorph - 0.15f) / 0.85f).coerceIn(0f, 1f)
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = textColor
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.graphicsLayer {
                                        alpha = primaryAlpha
                                        translationY = if (reducedMotion) 0f else -clampedMorph * morphOffsetPx
                                    }
                                )
                                Text(
                                    text = secondary,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = textColor
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.graphicsLayer {
                                        alpha = secondaryAlpha
                                        translationY = if (reducedMotion) 0f else (1f - clampedMorph) * morphOffsetPx
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Canonical rounded search field matching Home's search bar (16.dp radius, Tab5aFieldBackground).
 */
@Composable
fun Tab5aSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    trailingExtra: (@Composable () -> Unit)? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = {
            Text(
                text = placeholder,
                style = MaterialTheme.typography.bodyMedium,
                color = Tab5aTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = "Search",
                tint = Tab5aTextSecondary
            )
        },
        trailingIcon = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (value.isNotEmpty()) {
                    IconButton(onClick = { onValueChange("") }) {
                        Icon(
                            imageVector = Icons.Default.Clear,
                            contentDescription = "Clear search",
                            tint = Tab5aTextSecondary
                        )
                    }
                }
                trailingExtra?.invoke()
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(Tab5aTokens.SearchFieldRadius),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = Tab5aSurface,
            unfocusedContainerColor = Tab5aFieldBackground,
            focusedBorderColor = HarissaRed,
            unfocusedBorderColor = Tab5aBorder,
            focusedTextColor = Tab5aTextPrimary,
            unfocusedTextColor = Tab5aTextPrimary
        ),
        modifier = modifier.fillMaxWidth()
    )
}

/**
 * Compact status/category pill badge.
 */
@Composable
fun Tab5aStatusBadge(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = containerColor,
        shape = CircleShape,
        modifier = modifier
    ) {
        Text(
            text = text,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            color = contentColor,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}

/**
 * Consistent placeholder block for loading skeletons.
 */
@Composable
fun Tab5aSkeletonBox(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(8.dp),
    color: Color = Tab5aFieldBackground
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(color)
    )
}

/**
 * Consistent empty state card across all tabs.
 */
@Composable
fun Tab5aEmptyStateCard(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    @DrawableRes iconRes: Int? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Tab5aCard(
        modifier = modifier,
        shadowElevation = 1.dp,
        contentPadding = PaddingValues(24.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (iconRes != null) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(RosewaterWash),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = iconRes),
                        contentDescription = null,
                        tint = HarissaRed,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = Tab5aTextPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = Tab5aTextSecondary,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedButton(
                    onClick = onAction,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, Tab5aBorder),
                    modifier = Modifier.heightIn(min = Tab5aTokens.MinTouchTarget)
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = HarissaRed
                    )
                }
            }
        }
    }
}

/**
 * Consistent error banner/card with Retry CTA across all tabs.
 */
@Composable
fun Tab5aErrorStateCard(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    title: String = "Something went wrong",
    retryLabel: String = "Try again"
) {
    Tab5aCard(
        modifier = modifier,
        containerColor = Tab5aErrorContainer.copy(alpha = 0.55f),
        borderColor = Tab5aOnError.copy(alpha = 0.25f),
        shadowElevation = 0.dp,
        contentPadding = PaddingValues(18.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = Tab5aOnError,
                textAlign = TextAlign.Center
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = Tab5aTextPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(2.dp))
            Button(
                onClick = onRetry,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = HarissaRed,
                    contentColor = Tab5aSurface
                ),
                modifier = Modifier.heightIn(min = Tab5aTokens.MinTouchTarget)
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = retryLabel,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                )
            }
        }
    }
}
