package dev.anilbeesetti.nextplayer.feature.player.ui

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import dev.anilbeesetti.nextplayer.core.ui.R as coreUiR
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.core.ui.theme.LocalLiquidGlass
import dev.anilbeesetti.nextplayer.feature.player.PlayerActivity
import dev.anilbeesetti.nextplayer.feature.player.extensions.isAudioOnlyPlayback
import dev.anilbeesetti.nextplayer.feature.player.state.rememberMediaController
import dev.anilbeesetti.nextplayer.feature.player.utils.PlayerApi

data class MiniAudioTrack(
    val uri: Uri,
    val title: String,
    val artist: String,
)

@OptIn(UnstableApi::class)
@Composable
fun rememberAudioQueuePlayer(): (List<MiniAudioTrack>, Int) -> Unit {
    val context = LocalContext.current
    val controller = rememberMediaController(clearSurfaceOnRelease = false)

    return remember(controller, context) {
        fn@{ tracks, startIndex ->
            if (tracks.isEmpty()) return@fn
            val safeIndex = startIndex.coerceIn(tracks.indices)
            val activeController = controller
            if (activeController != null) {
                val items = tracks.map { track ->
                    MediaItem.Builder()
                        .setUri(track.uri)
                        .setMediaId(track.uri.toString())
                        .setMediaMetadata(
                            MediaMetadata.Builder()
                                .setTitle(track.title)
                                .setArtist(track.artist)
                                .build(),
                        )
                        .build()
                }
                activeController.setMediaItems(items, safeIndex, 0L)
                activeController.prepare()
                activeController.play()
            } else {
                val target = tracks[safeIndex]
                val uris = tracks.map { it.uri }.toTypedArray()
                context.startActivity(
                    Intent(context, PlayerActivity::class.java).apply {
                        data = target.uri
                        putExtra(PlayerApi.API_PLAYLIST, uris)
                    },
                )
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
fun MiniPlayer(
    modifier: Modifier = Modifier,
    onOpenFullPlayer: () -> Unit = {},
) {
    val context = LocalContext.current
    val controller = rememberMediaController(clearSurfaceOnRelease = false)

    var title by remember { mutableStateOf("") }
    var artist by remember { mutableStateOf("") }
    var isPlaying by remember { mutableStateOf(false) }
    var isVisible by remember { mutableStateOf(false) }
    var artworkBytes by remember { mutableStateOf<ByteArray?>(null) }
    var hasNext by remember { mutableStateOf(false) }
    var updateTick by remember { mutableIntStateOf(0) }

    DisposableEffect(controller) {
        if (controller == null) {
            isVisible = false
            return@DisposableEffect onDispose {}
        }

        fun syncState() {
            val item = controller.currentMediaItem
            val active = item != null &&
                controller.playbackState != Player.STATE_IDLE &&
                controller.playbackState != Player.STATE_ENDED &&
                controller.isAudioOnlyPlayback()
            isVisible = active
            if (active) {
                val meta = controller.mediaMetadata
                title = meta.title?.toString()?.takeIf { it.isNotBlank() }
                    ?: item?.localConfiguration?.uri?.lastPathSegment.orEmpty()
                artist = meta.artist?.toString().orEmpty()
                isPlaying = controller.isPlaying
                artworkBytes = meta.artworkData
                hasNext = controller.hasNextMediaItem()
                updateTick++
            }
        }

        syncState()
        val listener = object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                if (events.containsAny(
                        Player.EVENT_MEDIA_ITEM_TRANSITION,
                        Player.EVENT_IS_PLAYING_CHANGED,
                        Player.EVENT_PLAYBACK_STATE_CHANGED,
                        Player.EVENT_MEDIA_METADATA_CHANGED,
                        Player.EVENT_TRACKS_CHANGED,
                        Player.EVENT_TIMELINE_CHANGED,
                    )
                ) {
                    syncState()
                }
            }
        }
        controller.addListener(listener)
        onDispose {
            controller.removeListener(listener)
        }
    }

    val artworkBitmap = remember(artworkBytes, updateTick) {
        artworkBytes?.let { bytes ->
            runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull()
        }
    }

    val isGlass = LocalLiquidGlass.current

    AnimatedVisibility(
        visible = isVisible && controller != null,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 },
        modifier = modifier,
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(24.dp))
                .clickable {
                    onOpenFullPlayer()
                },
            shape = RoundedCornerShape(24.dp),
            color = if (isGlass) {
                Color(0xD90E1814)
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
            border = if (isGlass) {
                BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
            } else {
                null
            },
            tonalElevation = 4.dp,
            shadowElevation = if (isGlass) 0.dp else 4.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    if (artworkBitmap != null) {
                        Image(
                            bitmap = artworkBitmap,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(40.dp),
                        )
                    } else {
                        Icon(
                            imageVector = NextIcons.Audio,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title.ifBlank { "Audio" },
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (artist.isNotBlank()) {
                        Text(
                            text = artist,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                IconButton(
                    onClick = {
                        controller?.let {
                            if (it.isPlaying) it.pause() else it.play()
                        }
                    },
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        painter = painterResource(
                            if (isPlaying) coreUiR.drawable.ic_pause else coreUiR.drawable.ic_play,
                        ),
                        contentDescription = stringResource(coreUiR.string.play_pause),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }

                if (hasNext) {
                    IconButton(
                        onClick = { controller?.seekToNext() },
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            painter = painterResource(coreUiR.drawable.ic_skip_next),
                            contentDescription = null,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                IconButton(
                    onClick = {
                        controller?.let {
                            it.stop()
                            it.clearMediaItems()
                        }
                        isVisible = false
                    },
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        imageVector = NextIcons.Close,
                        contentDescription = stringResource(coreUiR.string.cancel),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
fun MiniPlayerFullOverlay(
    visible: Boolean,
    onDismiss: () -> Unit,
) {
    val controller = rememberMediaController(clearSurfaceOnRelease = false)
    var title by remember { mutableStateOf("") }
    var artist by remember { mutableStateOf("") }
    var isPlaying by remember { mutableStateOf(false) }
    var isActive by remember { mutableStateOf(false) }
    var artworkBytes by remember { mutableStateOf<ByteArray?>(null) }
    var updateTick by remember { mutableIntStateOf(0) }

    DisposableEffect(controller) {
        if (controller == null) {
            isActive = false
            return@DisposableEffect onDispose {}
        }
        fun syncState() {
            val item = controller.currentMediaItem
            val active = item != null &&
                controller.playbackState != Player.STATE_IDLE &&
                controller.playbackState != Player.STATE_ENDED &&
                controller.isAudioOnlyPlayback()
            isActive = active
            if (active) {
                val meta = controller.mediaMetadata
                title = meta.title?.toString()?.takeIf { it.isNotBlank() }
                    ?: item?.localConfiguration?.uri?.lastPathSegment.orEmpty()
                artist = meta.artist?.toString().orEmpty()
                isPlaying = controller.isPlaying
                artworkBytes = meta.artworkData
                updateTick++
            } else {
                onDismiss()
            }
        }
        syncState()
        val listener = object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                if (events.containsAny(
                        Player.EVENT_MEDIA_ITEM_TRANSITION,
                        Player.EVENT_IS_PLAYING_CHANGED,
                        Player.EVENT_PLAYBACK_STATE_CHANGED,
                        Player.EVENT_MEDIA_METADATA_CHANGED,
                        Player.EVENT_TRACKS_CHANGED,
                    )
                ) {
                    syncState()
                }
            }
        }
        controller.addListener(listener)
        onDispose { controller.removeListener(listener) }
    }

    val artworkBitmap = remember(artworkBytes, updateTick) {
        artworkBytes?.let { bytes ->
            runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull()
        }
    }

    val enterEasing = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }
    AnimatedVisibility(
        visible = visible && isActive && controller != null,
        enter = slideInVertically(
            animationSpec = tween(durationMillis = 380, easing = enterEasing),
        ) { it / 4 } +
            scaleIn(
                animationSpec = tween(durationMillis = 380, easing = enterEasing),
                initialScale = 0.94f,
            ) +
            fadeIn(animationSpec = tween(durationMillis = 280)),
        exit = slideOutVertically(
            animationSpec = tween(durationMillis = 280, easing = FastOutLinearInEasing),
        ) { it / 4 } +
            scaleOut(
                animationSpec = tween(durationMillis = 280, easing = FastOutLinearInEasing),
                targetScale = 0.94f,
            ) +
            fadeOut(animationSpec = tween(durationMillis = 220)),
    ) {
        controller?.let {
            NowPlayingAudioSheet(
                controller = it,
                title = title,
                artist = artist,
                artworkBitmap = artworkBitmap,
                isPlaying = isPlaying,
                onDismiss = onDismiss,
            )
        }
    }
}
