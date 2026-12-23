package com.tab5a.mobile.feature.kitchen.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.tab5a.mobile.core.network.CustomerMenuItemDto
import com.tab5a.mobile.core.network.MenuSectionDto
import com.tab5a.mobile.feature.kitchen.KitchenFormatters
import com.tab5a.mobile.ui.theme.HarissaRed
import com.tab5a.mobile.ui.theme.PotBrown
import com.tab5a.mobile.ui.theme.Tab5aBackground
import com.tab5a.mobile.ui.theme.Tab5aBorder
import com.tab5a.mobile.ui.theme.Tab5aFieldBackground
import com.tab5a.mobile.ui.theme.Tab5aTextPrimary
import com.tab5a.mobile.ui.theme.Tab5aTextSecondary
import com.tab5a.mobile.ui.theme.TahiniIvory
import com.tab5a.mobile.feature.kitchen.MenuOffers
import kotlinx.coroutines.delay
import java.time.Instant
import java.util.Locale

private val MenuSkeletonGrey = Color(0xFFE5E7EB)

/**
 * Menu part of the kitchen page list (KIT-02 / TAB-181): a sticky category tab row followed by
 * one header and its items per section. Must be the content right after the profile item.
 */
@OptIn(ExperimentalFoundationApi::class)
internal fun LazyListScope.menuSections(
    sections: List<MenuSectionDto>,
    selectedSection: Int,
    onTabClick: (Int) -> Unit,
    onTabBarHeight: (Int) -> Unit,
    onItemClick: (CustomerMenuItemDto) -> Unit,
    now: Instant
) {
    stickyHeader(key = "menu-tabs") {
        MenuTabs(
            titles = sections.map { it.title },
            // KIT-04: the Offers tab shows how many offers there are
            badges = sections.map { if (MenuOffers.isOffersSection(it)) it.items.size else null },
            selected = selectedSection,
            onTabClick = onTabClick,
            modifier = Modifier.onSizeChanged { onTabBarHeight(it.height) }
        )
    }
    sections.forEach { section ->
        item(key = "header-${section.key}") {
            Text(
                text = section.title,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = Tab5aTextPrimary,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 4.dp)
            )
        }
        if (MenuOffers.isOffersSection(section)) {
            // one row of offer cards (MenuListLayout counts it as a single row)
            item(key = "offers-row") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(section.items, key = { "offer-${it.id}" }) { item ->
                        OfferCard(item = item, now = now, onClick = { onItemClick(item) })
                    }
                }
            }
            return@forEach
        }
        itemsIndexed(section.items, key = { _, item -> "item-${section.key}-${item.id}" }) { index, item ->
            MenuItemRow(item = item, onClick = { onItemClick(item) })
            if (index < section.items.lastIndex) {
                HorizontalDivider(color = Tab5aBorder, modifier = Modifier.padding(horizontal = 16.dp))
            }
        }
    }
    item(key = "menu-bottom-space") { Spacer(modifier = Modifier.height(24.dp)) }
}

@Composable
private fun MenuTabs(
    titles: List<String>,
    badges: List<Int?>,
    selected: Int,
    onTabClick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val tabsState: LazyListState = rememberLazyListState()
    // keep the highlighted tab on screen while the menu scrolls
    LaunchedEffect(selected) {
        if (titles.isNotEmpty()) tabsState.animateScrollToItem(selected.coerceIn(0, titles.lastIndex))
    }

    Column(modifier = modifier.background(Tab5aBackground)) {
        LazyRow(
            state = tabsState,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(titles, key = { index, title -> "$index-$title" }) { index, title ->
                val isSelected = index == selected
                Surface(
                    onClick = { onTabClick(index) },
                    shape = RoundedCornerShape(50),
                    color = if (isSelected) HarissaRed else Color.White,
                    border = if (isSelected) null else BorderStroke(1.dp, Tab5aBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = title,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isSelected) Color.White else Tab5aTextPrimary
                        )
                        badges.getOrNull(index)?.let { count ->
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(if (isSelected) Color.White else HarissaRed),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = count.toString(),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) HarissaRed else Color.White
                                )
                            }
                        }
                    }
                }
            }
        }
        HorizontalDivider(color = Tab5aBorder)
    }
}

@Composable
internal fun MenuItemRow(item: CustomerMenuItemDto, onClick: () -> Unit) {
    val hasOffer = item.offerPrice != null && item.offerPrice < item.price
    val soldOut = item.isSoldOut || (item.remainingDailyPortions != null && item.remainingDailyPortions <= 0)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !soldOut, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .alpha(if (soldOut) 0.5f else 1f),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = item.name,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = Tab5aTextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (item.description.isNotBlank()) {
                Text(
                    text = item.description,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = Tab5aTextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = KitchenFormatters.money(if (hasOffer) item.offerPrice!! else item.price),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (hasOffer) HarissaRed else Tab5aTextPrimary
                )
                if (hasOffer) {
                    Text(
                        text = KitchenFormatters.money(item.price),
                        fontSize = 12.sp,
                        color = Tab5aTextSecondary,
                        textDecoration = TextDecoration.LineThrough
                    )
                }
                if (soldOut) {
                    Surface(color = Tab5aFieldBackground, shape = RoundedCornerShape(50)) {
                        Text(
                            text = "Sold out",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Tab5aTextSecondary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                } else if (item.dailyBatchLimit != null && item.remainingDailyPortions != null) {
                    Surface(color = Color(0xFFFEF3C7), shape = RoundedCornerShape(50)) {
                        Text(
                            text = "${item.remainingDailyPortions} left today",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF92400E),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
        MenuItemImage(item)
    }
}

/** Offer card (KIT-04.2 / TAB-229): photo with countdown and discount, name, offer price and old price. */
@Composable
private fun OfferCard(item: CustomerMenuItemDto, now: Instant, onClick: () -> Unit) {
    val endsIn = MenuOffers.endsInLabel(MenuOffers.parseEndsAt(item.offerEndsAt), now)
    val discount = MenuOffers.discountPercent(item)
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Tab5aBorder),
        modifier = Modifier.width(240.dp)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(130.dp)
                    .background(TahiniIvory),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = item.name.take(1).uppercase(Locale.getDefault()),
                    fontSize = 36.sp,
                    fontWeight = FontWeight.Bold,
                    color = PotBrown.copy(alpha = 0.5f)
                )
                if (!item.imageUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = item.imageUrl,
                        contentDescription = item.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                if (endsIn != null) {
                    OfferChip(
                        text = endsIn,
                        background = HarissaRed,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                    )
                }
                if (discount != null) {
                    OfferChip(
                        text = "-$discount%",
                        background = PotBrown,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                    )
                }
            }
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = item.name,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Tab5aTextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = KitchenFormatters.money(item.offerPrice ?: item.price),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = HarissaRed
                    )
                    Text(
                        text = KitchenFormatters.money(item.price),
                        fontSize = 12.sp,
                        color = Tab5aTextSecondary,
                        textDecoration = TextDecoration.LineThrough
                    )
                }
            }
        }
    }
}

@Composable
private fun OfferChip(text: String, background: Color, modifier: Modifier = Modifier) {
    Surface(color = background, shape = RoundedCornerShape(50), modifier = modifier) {
        Text(
            text = text,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

/** The current time, updated every [periodMillis] so offer countdowns tick. */
@Composable
internal fun rememberTickingNow(periodMillis: Long = 15_000L): Instant {
    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(periodMillis)
            now = Instant.now()
        }
    }
    return now
}

@Composable
private fun MenuItemImage(item: CustomerMenuItemDto) {
    Box(
        modifier = Modifier
            .size(96.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(TahiniIvory),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = item.name.take(1).uppercase(Locale.getDefault()),
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = PotBrown.copy(alpha = 0.5f)
        )
        if (!item.imageUrl.isNullOrBlank()) {
            AsyncImage(
                model = item.imageUrl,
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
internal fun MenuSkeleton() {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(3) {
                Box(
                    modifier = Modifier
                        .width(90.dp)
                        .height(32.dp)
                        .clip(RoundedCornerShape(50))
                        .background(MenuSkeletonGrey)
                )
            }
        }
        repeat(3) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SkeletonBar(0.6f, 16)
                    SkeletonBar(0.9f, 12)
                    SkeletonBar(0.3f, 14)
                }
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MenuSkeletonGrey)
                )
            }
        }
    }
}

@Composable
private fun SkeletonBar(widthFraction: Float, height: Int) {
    Box(
        modifier = Modifier
            .fillMaxWidth(widthFraction)
            .height(height.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(MenuSkeletonGrey)
    )
}

/** "No items yet", or a menu load error with Retry. */
@Composable
internal fun MenuMessage(message: String, onRetry: (() -> Unit)? = null) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(text = message, fontSize = 14.sp, color = Tab5aTextSecondary)
        if (onRetry != null) {
            OutlinedButton(
                onClick = onRetry,
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, HarissaRed)
            ) {
                Text(text = "Retry", color = HarissaRed, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
