package com.lorypants.musicplayer.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision

/**
 * Displays album/track artwork or a styled fallback icon when no artwork URI is available.
 * Downsamples thumbnails to exact pixel dimensions and uses RGB_565 for small list icons.
 */
@Composable
fun ArtworkImage(
    artworkUri: String?,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    shape: Shape = RoundedCornerShape(8.dp),
    fallbackIcon: ImageVector = Icons.Default.MusicNote,
    isHighlighted: Boolean = false,
    contentDescription: String? = null
) {
    if (!artworkUri.isNullOrBlank()) {
        val context = LocalContext.current
        val sizePx = with(LocalDensity.current) { size.roundToPx().coerceAtLeast(1) }
        val bitmapConfig = if (size <= 80.dp) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
        val imageRequest = remember(context, artworkUri, sizePx, bitmapConfig) {
            ImageRequest.Builder(context)
                .data(artworkUri)
                .size(sizePx)
                .precision(Precision.INEXACT)
                .bitmapConfig(bitmapConfig)
                .memoryCacheKey("${artworkUri}_$sizePx")
                .crossfade(false)
                .build()
        }
        AsyncImage(
            model = imageRequest,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(size)
                .clip(shape)
        )
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(
                    if (isHighlighted) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = fallbackIcon,
                contentDescription = contentDescription,
                modifier = Modifier.size(size * 0.5f),
                tint = if (isHighlighted) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSecondaryContainer
                }
            )
        }
    }
}
