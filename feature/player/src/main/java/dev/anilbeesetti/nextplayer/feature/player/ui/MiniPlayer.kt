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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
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
import androidx.media3.session.MediaController
import dev.anilbeesetti.nextplayer.core.ui.R as coreUiR
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.core.ui.theme.LocalLiquidGlass
import dev.anilbeesetti.nextplayer.core.ui.theme.LocalLiquidGlassAlpha
import dev.anilbeesetti.nextplayer.feature.player.PlayerActivity
import dev.anilbeesetti.nextplayer.feature.player.extensions.isAudioOnlyPlayback
import dev.anilbeesetti.nextplayer.feature.player.state.rememberMediaController
import dev.anilbeesetti.nextplayer.feature.player.utils.PlayerApi

val LocalAudioPlaybackController = compositionLocalOf<MediaController?> { null }

@OptIn(UnstableApi::class)
@Composable
fun ProvideAudioPlaybackController(
    content: @Composable () -> Unit,
) {
    val controller = rememberMediaController(clearSurfaceOnRelease = false)
    androidx.compose.runtime.CompositionLocalProvider(
        LocalAudioPlaybackController provides controller,
        content = content,
    )
}

data class MiniAudioTrack(
    val uri: Uri,
    val title: String,
    val artist: String,
)

private data class MiniAudioState(
    val isActive: Boolean = false,
    val title: String = "",
    val artist: String = "",
    val isPlaying: Boolean = false,
    val artworkBitmap: ImageBitmap? = null,
    val hasPrevious: Boolean = false,
    val hasNext: Boolean = false,
)

@OptIn(UnstableApi::class)
@Composable
private fun rememberMiniAudioState(
    controller: MediaController?,
    onInactive: () -> Unit = {},
): MiniAudioState {
    var title by remember { mutableStateOf("") }
    var artist by remember { mutableStateOf("") }
    var isPlaying by remember { mutableStateOf(false) }
    var isActive by remember { mutableStateOf(false) }
    var artworkBytes by remember { mutableStateOf<ByteArray?>(null) }
    var hasPrevious by remember { mutableStateOf(false) }
    var hasNext by remember { mutableStateOf(false) }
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
                artist = meta.artist?.toString()
                    ?.takeIf {
                        it.isNotBlank() &&
                            !it.equals("<unknown>", ignoreCase = true) &&
                            !it.equals("unknown", ignoreCase = true)
                    }
                    .orEmpty()
                isPlaying = controller.isPlaying
                artworkBytes = meta.artworkData
                hasPrevious = controller.hasPreviousMediaItem()
                hasNext = controller.hasNextMediaItem()
                updateTick++
            } else {
                onInactive()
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
        onDispose { controller.removeListener(listener) }
    }

    val artworkBitmap by produceState<ImageBitmap?>(initialValue = null, artworkBytes) {
        value = artworkBytes?.let { bytes ->
            withContext(Dispatchers.IO) {
                runCatching {
                    val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOpts)
                    var sample = 1
                    val maxDim = maxOf(boundsOpts.outWidth, boundsOpts.outHeight)
                    while (maxDim / sample > 256) sample *= 2
                    val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)?.asImageBitmap()
                }.getOrNull()
            }
        }
    }

    return MiniAudioState(
        isActive = isActive,
        title = title,
        artist = artist,
        isPlaying = isPlaying,
        artworkBitmap = artworkBitmap,
        hasPrevious = hasPrevious,
        hasNext = hasNext,
    )
}

@OptIn(UnstableApi::class)
@Composable
fun RememberAudioPlaybackPersistence(
    prefsLoaded: Boolean,
    lastUri: String,
    lastTitle: String,
    lastArtist: String,
    lastPositionMs: Long,
    lastQueueUris: List<String>,
    onPersist: (uri: String, title: String, artist: String, positionMs: Long, queueUris: List<String>) -> Unit,
) {
    val controller = LocalAudioPlaybackController.current ?: return
    val lifecycleOwner = LocalLifecycleOwner.current
    var restored by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(controller, prefsLoaded) {
        if (!prefsLoaded) return@LaunchedEffect
        if (!restored) {
            restored = true
            if (controller.mediaItemCount == 0 && lastUri.isNotBlank()) {
                val queueUris = lastQueueUris.ifEmpty { listOf(lastUri) }
                val startIndex = queueUris.indexOf(lastUri).coerceAtLeast(0)
                val items = queueUris.map { uriStr ->
                    val parsed = Uri.parse(uriStr)
                    val metaBuilder = MediaMetadata.Builder()
                    if (uriStr == lastUri) {
                        if (lastTitle.isNotBlank()) metaBuilder.setTitle(lastTitle)
                        if (lastArtist.isNotBlank()) metaBuilder.setArtist(lastArtist)
                    } else {
                        parsed.lastPathSegment?.let { metaBuilder.setTitle(it) }
                    }
                    MediaItem.Builder()
                        .setUri(parsed)
                        .setMediaId(uriStr)
                        .setMediaMetadata(metaBuilder.build())
                        .build()
                }
                controller.setMediaItems(items, startIndex, lastPositionMs.coerceAtLeast(0L))
                controller.prepare()
            }
        }
    }

    fun persistCurrentAudio() {
        val item = controller.currentMediaItem ?: return
        if (controller.playbackState == Player.STATE_IDLE ||
            controller.playbackState == Player.STATE_ENDED ||
            !controller.isAudioOnlyPlayback()
        ) {
            return
        }
        val uri = item.mediaId.ifBlank { item.localConfiguration?.uri?.toString().orEmpty() }
        if (uri.isBlank()) return
        val meta = controller.mediaMetadata
        val title = meta.title?.toString()?.takeIf { it.isNotBlank() }
            ?: item.localConfiguration?.uri?.lastPathSegment.orEmpty()
        val artist = meta.artist?.toString().orEmpty()
        val pos = controller.currentPosition.coerceAtLeast(0L)
        val queueUris = (0 until controller.mediaItemCount).mapNotNull { idx ->
            val m = controller.getMediaItemAt(idx)
            m.mediaId.ifBlank { m.localConfiguration?.uri?.toString() }
        }
        onPersist(uri, title, artist, pos, queueUris)
    }

    DisposableEffect(controller, lifecycleOwner) {
        val listener = object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                if (events.containsAny(
                        Player.EVENT_MEDIA_ITEM_TRANSITION,
                        Player.EVENT_IS_PLAYING_CHANGED,
                        Player.EVENT_PLAYBACK_STATE_CHANGED,
                    )
                ) {
                    persistCurrentAudio()
                }
            }
        }
        val lifecycleObserver = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP || event == Lifecycle.Event.ON_PAUSE) {
                persistCurrentAudio()
            }
        }
        controller.addListener(listener)
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)
        onDispose {
            persistCurrentAudio()
            controller.removeListener(listener)
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
        }
    }

    LaunchedEffect(controller) {
        while (isActive) {
            delay(3000L)
            if (controller.isPlaying && controller.isAudioOnlyPlayback()) {
                persistCurrentAudio()
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
fun rememberAudioQueuePlayer(): (List<MiniAudioTrack>, Int) -> Unit {
    val playWithPosition = rememberAudioQueuePlayerWithPosition()
    return remember(playWithPosition) {
        { tracks, startIndex -> playWithPosition(tracks, startIndex, 0L) }
    }
}

@OptIn(UnstableApi::class)
@Composable
fun rememberAudioQueuePlayerWithPosition(): (List<MiniAudioTrack>, Int, Long) -> Unit {
    val context = LocalContext.current
    val controller = LocalAudioPlaybackController.current ?: rememberMediaController(clearSurfaceOnRelease = false)

    return remember(controller, context) {
        fn@{ tracks, startIndex, startPositionMs ->
            if (tracks.isEmpty()) return@fn
            val safeIndex = startIndex.coerceIn(tracks.indices)
            val safePos = startPositionMs.coerceAtLeast(0L)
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
                activeController.setMediaItems(items, safeIndex, safePos)
                activeController.prepare()
                activeController.play()
            } else {
                val target = tracks[safeIndex]
                val uris = tracks.map { it.uri }.toTypedArray()
                context.startActivity(
                    Intent(context, PlayerActivity::class.java).apply {
                        data = target.uri
                        putExtra(PlayerApi.API_PLAYLIST, uris)
                        if (safePos > 0L) {
                            putExtra(PlayerApi.API_POSITION, safePos.toInt())
                        }
                    },
                )
            }
        }
    }
}

@Composable
fun rememberMiniPlayerVisible(): Boolean {
    val controller = LocalAudioPlaybackController.current
    return rememberMiniAudioState(controller).isActive && controller != null
}

@OptIn(UnstableApi::class)
@Composable
fun MiniPlayer(
    modifier: Modifier = Modifier,
    onOpenFullPlayer: () -> Unit = {},
) {
    val controller = LocalAudioPlaybackController.current
    val audioState = rememberMiniAudioState(controller)
    val isGlass = LocalLiquidGlass.current
    val glassAlpha = LocalLiquidGlassAlpha.current

    AnimatedVisibility(
        visible = audioState.isActive && controller != null,
        enter = fadeIn(tween(260, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f))) +
            slideInVertically(tween(280, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f))) { it / 2 },
        exit = fadeOut(tween(180)) +
            slideOutVertically(tween(200, easing = FastOutLinearInEasing)) { it / 2 },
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
                Color(0xFF0E1814).copy(alpha = glassAlpha)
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
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (audioState.artworkBitmap != null) {
                            Image(
                                bitmap = audioState.artworkBitmap,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(34.dp),
                            )
                        } else {
                            Icon(
                                imageVector = NextIcons.Audio,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = audioState.title.ifBlank { "Audio" },
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (audioState.artist.isNotBlank()) {
                            Text(
                                text = audioState.artist,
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
                                it.stop()
                                it.clearMediaItems()
                            }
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

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = { controller?.seekToPreviousMediaItem() },
                        enabled = audioState.hasPrevious,
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            painter = painterResource(coreUiR.drawable.ic_skip_prev),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface.copy(
                                alpha = if (audioState.hasPrevious) 1f else 0.35f,
                            ),
                            modifier = Modifier.size(22.dp),
                        )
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
                                if (audioState.isPlaying) coreUiR.drawable.ic_pause else coreUiR.drawable.ic_play,
                            ),
                            contentDescription = stringResource(coreUiR.string.play_pause),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp),
                        )
                    }

                    IconButton(
                        onClick = { controller?.seekToNext() },
                        enabled = audioState.hasNext,
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            painter = painterResource(coreUiR.drawable.ic_skip_next),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface.copy(
                                alpha = if (audioState.hasNext) 1f else 0.35f,
                            ),
                            modifier = Modifier.size(22.dp),
                        )
                    }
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
    val controller = LocalAudioPlaybackController.current
    val audioState = rememberMiniAudioState(controller, onInactive = onDismiss)

    val enterEasing = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }
    AnimatedVisibility(
        visible = visible && audioState.isActive && controller != null,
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
                title = audioState.title,
                artist = audioState.artist,
                artworkBitmap = audioState.artworkBitmap,
                isPlaying = audioState.isPlaying,
                onDismiss = onDismiss,
            )
        }
    }
}
