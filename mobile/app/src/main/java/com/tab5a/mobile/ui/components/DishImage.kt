package com.tab5a.mobile.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import coil.compose.AsyncImage
import com.tab5a.mobile.R
import com.tab5a.mobile.core.network.MediaUrlResolver

@Composable
fun DishImage(
    imageUrl: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val placeholderPainter = painterResource(id = R.drawable.ic_dish_placeholder)
    val sanitizedUrl = MediaUrlResolver.resolve(imageUrl?.takeIf { it.isNotBlank() })

    AsyncImage(
        model = sanitizedUrl,
        contentDescription = contentDescription,
        placeholder = placeholderPainter,
        error = placeholderPainter,
        fallback = placeholderPainter,
        contentScale = contentScale,
        modifier = modifier
    )
}