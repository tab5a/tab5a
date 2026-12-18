package com.tab5a.mobile.feature.discovery.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.draw.alpha
import com.tab5a.mobile.feature.discovery.KitchenAvailabilityLabels
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.remember
import coil.compose.AsyncImage
import com.tab5a.mobile.core.network.CulinaryCategoryOption
import com.tab5a.mobile.core.network.MediaUrlResolver
import com.tab5a.mobile.core.network.PopularKitchenDto
import com.tab5a.mobile.ui.components.Tab5aTokens
import com.tab5a.mobile.ui.theme.HarissaRed
import com.tab5a.mobile.ui.theme.PotBrown
import com.tab5a.mobile.ui.theme.RosewaterWash
import com.tab5a.mobile.ui.theme.SaffronGold
import com.tab5a.mobile.ui.theme.SteamCream
import com.tab5a.mobile.ui.theme.Tab5aBorder
import com.tab5a.mobile.ui.theme.Tab5aSurface
import com.tab5a.mobile.ui.theme.Tab5aTextPrimary
import com.tab5a.mobile.ui.theme.Tab5aTextSecondary
import com.tab5a.mobile.ui.theme.TahiniIvory
import java.util.Locale

private val CardRatingAmber = SaffronGold

/**
 * Reusable Kitchen Card Component (DISC-01.1 / TAB-194, reused in DISC-02).
 * Displays rating (count), primary category, kitchen emblem, name, bio, neighborhood area, and follower count.
 */
@Composable
fun KitchenCard(
    kitchen: PopularKitchenDto,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    // ORD-01 (TAB-311): a kitchen that isn't taking orders is greyed out with a badge; it still opens
    val badge = KitchenAvailabilityLabels.badge(kitchen.availability)
    Card(
        shape = RoundedCornerShape(Tab5aTokens.CardRadius),
        colors = CardDefaults.cardColors(containerColor = Tab5aSurface),
        border = BorderStroke(1.dp, Tab5aTokens.CardBorderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = Tab5aTokens.CardElevation),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
      Box {
        Column(modifier = Modifier.fillMaxWidth().alpha(if (badge != null) 0.6f else 1f)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(RosewaterWash, TahiniIvory, SteamCream)
                        )
                    )
            ) {
                val resolvedImageUrl = remember(kitchen.imageUrl) {
                    MediaUrlResolver.resolve(kitchen.imageUrl)
                }
                if (!resolvedImageUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = resolvedImageUrl,
                        contentDescription = kitchen.name,
                        contentScale = ContentScale.Crop,
                        colorFilter = if (badge != null) GreyedOut else null,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp)
                ) {
                    // Top-left: Rating pill ★ 4.9 (184)
                    Surface(
                        color = Tab5aSurface.copy(alpha = 0.95f),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.align(Alignment.TopStart)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = "Rating",
                                tint = CardRatingAmber,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = String.format(Locale.US, "%.1f", kitchen.rating),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Tab5aTextPrimary
                            )
                            Text(
                                text = "(${kitchen.ratingCount})",
                                fontSize = 11.5.sp,
                                color = Tab5aTextSecondary
                            )
                        }
                    }

                    // Top-right: Primary category pill
                    Surface(
                        color = Tab5aSurface.copy(alpha = 0.95f),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.align(Alignment.TopEnd)
                    ) {
                        Text(
                            text = CulinaryCategoryOption.fromApiValue(kitchen.primaryCategory).title,
                            color = PotBrown,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }

                    // Bottom-right: Circular kitchen emblem
                    Surface(
                        shape = CircleShape,
                        color = Tab5aSurface,
                        shadowElevation = 3.dp,
                        border = BorderStroke(1.dp, Tab5aBorder),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = kitchen.name.take(1).uppercase(Locale.getDefault()),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = HarissaRed
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = kitchen.name,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = Tab5aTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                val subtitle = kitchen.bio?.takeIf { it.isNotBlank() } ?: kitchen.primaryCategory
                Text(
                    text = subtitle,
                    fontSize = 13.sp,
                    color = Tab5aTextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(2.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = Tab5aTextSecondary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = kitchen.neighborhoodArea,
                            fontSize = 12.sp,
                            color = Tab5aTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Text(
                        text = "${kitchen.followerCount} followers",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = PotBrown
                    )
                }
            }
        }
        if (badge != null) {
            KitchenAvailabilityBadge(text = badge, modifier = Modifier.align(Alignment.TopCenter).padding(top = 52.dp))
        }
      }
    }
}

/** ORD-01 (TAB-311): "Closed · opens 9:00 AM" / "Busy · back around 8:30 PM". */
@Composable
internal fun KitchenAvailabilityBadge(text: String, modifier: Modifier = Modifier) {
    Surface(color = Color(0xE6292524), shape = RoundedCornerShape(50), modifier = modifier) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

/** Greys out a kitchen that isn't taking orders. */
internal val GreyedOut: ColorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
