package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.MediaScannerService
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.StudioAmber

@Composable
fun TrackArtwork(
    albumArtUri: String?,
    contentDescription: String,
    size: Dp,
    modifier: Modifier = Modifier,
    contentUri: String? = null,
    cornerRadius: Dp = 14.dp,
    showAmbientGlow: Boolean = false,
) {
    val context = LocalContext.current
    val coverArtBytes by produceState<ByteArray?>(
        initialValue = null,
        key1 = contentUri,
        key2 = albumArtUri,
    ) {
        value = if (!contentUri.isNullOrBlank()) {
            MediaScannerService.loadCoverArtBytes(
                context = context,
                contentUri = contentUri,
                albumArtUri = albumArtUri,
            )
        } else {
            null
        }
    }

    val imageModel: Any? = coverArtBytes ?: albumArtUri
    val shape = RoundedCornerShape(cornerRadius)

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        if (showAmbientGlow) {
            Box(
                modifier = Modifier
                    .size(size + 28.dp)
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                StudioAmber.copy(alpha = 0.24f),
                                Color.Transparent,
                            )
                        )
                    )
            )
        }
        Surface(
            modifier = Modifier
                .size(size)
                .clip(shape)
                .border(BorderStroke(1.dp, HairlineBorder), shape),
            shape = shape,
            color = ObsidianBg,
        ) {
            AsyncImage(
                model = imageModel,
                contentDescription = contentDescription,
                placeholder = painterResource(id = R.drawable.img_vinyl_placeholder),
                error = painterResource(id = R.drawable.img_vinyl_placeholder),
                fallback = painterResource(id = R.drawable.img_vinyl_placeholder),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
