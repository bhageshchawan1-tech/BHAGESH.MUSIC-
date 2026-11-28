package com.example.ui.components

import android.content.Context
import android.content.Intent
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.PlayableTrack
import java.util.Locale

@DrawableRes
fun resolveArtworkDrawable(key: String?): Int = when (key?.lowercase(Locale.ROOT)) {
    "banner" -> R.drawable.img_featured_banner
    "acoustic" -> R.drawable.img_album_acoustic
    "classical" -> R.drawable.img_album_classical
    else -> R.drawable.img_album_cosmic
}

@Composable
fun MusicArtwork(
    artworkKey: String?,
    artworkUrl: String?,
    contentDescription: String,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 14.dp
) {
    val fallbackRes = resolveArtworkDrawable(artworkKey)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(
                Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.primaryContainer,
                        MaterialTheme.colorScheme.surfaceVariant
                    )
                )
            )
    ) {
        if (!artworkUrl.isNullOrBlank() && (artworkUrl.startsWith("http://") || artworkUrl.startsWith("https://"))) {
            AsyncImage(
                model = artworkUrl,
                contentDescription = contentDescription,
                placeholder = painterResource(fallbackRes),
                error = painterResource(fallbackRes),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Image(
                painter = painterResource(fallbackRes),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

fun formatDuration(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0L) / 1000L).toInt()
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format(Locale.US, "%d:%02d", minutes, seconds)
}

fun parseHexColor(hex: String, fallback: Color = Color(0xFF9D4EDD)): Color {
    return runCatching {
        Color(android.graphics.Color.parseColor(hex))
    }.getOrDefault(fallback)
}

fun shareTrackIntent(context: Context, track: PlayableTrack) {
    val text = "Listening to \"${track.title}\" by ${track.artistName} on BHAGESH MUSIC — Your Music. Your World. Your Vibe."
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "${track.title} • BHAGESH MUSIC")
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, "Share Song"))
}

fun sharePlaylistIntent(context: Context, title: String, trackNames: List<String>) {
    val preview = trackNames.take(8).joinToString("\n• ", prefix = "• ")
    val text = "Check out the playlist \"$title\" on BHAGESH MUSIC:\n$preview"
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "$title • BHAGESH MUSIC Playlist")
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, "Share Playlist"))
}
