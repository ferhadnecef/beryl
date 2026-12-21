package dev.anilbeesetti.nextplayer.navigation

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import dev.anilbeesetti.nextplayer.core.data.repository.PlaylistRepository
import dev.anilbeesetti.nextplayer.core.data.repository.PreferencesRepository
import dev.anilbeesetti.nextplayer.core.model.ApplicationPreferences
import dev.anilbeesetti.nextplayer.core.model.PlaylistType
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.feature.player.PlayerActivity
import dev.anilbeesetti.nextplayer.feature.player.utils.PlayerApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import org.koin.compose.koinInject
import java.io.File

@Serializable
data object AudioRoute : NavKey

data class AudioTrackItem(
    val uri: Uri,
    val title: String,
    val artist: String,
    val folder: String,
    val durationMs: Long,
)

fun EntryProviderScope<NavKey>.audioNavGraph(
    context: Context,
    backStack: NavBackStack<NavKey>,
) {
    entry<AudioRoute> {
        AudioLibraryScreen(
            onPlayTracks = { tracks, startIndex ->
                if (tracks.isEmpty()) return@AudioLibraryScreen
                val target = tracks[startIndex.coerceIn(tracks.indices)]
                val uris = tracks.map { it.uri }.toTypedArray()
                val intent = Intent(context, PlayerActivity::class.java).apply {
                    data = target.uri
                    putExtra(PlayerApi.API_PLAYLIST, uris)
                }
                context.startActivity(intent)
            },
        )
    }
}

@Composable
fun AudioLibraryScreen(
    onPlayTracks: (List<AudioTrackItem>, Int) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val preferencesRepository: PreferencesRepository = koinInject()
    val playlistRepository: PlaylistRepository = koinInject()
    val appPrefs by preferencesRepository.applicationPreferences.collectAsState(
        initial = ApplicationPreferences(),
    )
    val allPlaylists by playlistRepository.observePlaylists().collectAsState(
        initial = emptyList(),
    )
    val localPlaylists = remember(allPlaylists) {
        allPlaylists.filter { it.type == PlaylistType.LOCAL }
    }
    var pendingPlaylistTracks by remember { mutableStateOf<List<AudioTrackItem>>(emptyList()) }
    var newPlaylistName by remember { mutableStateOf("") }
    val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    var hasPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED,
        )
    }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted -> hasPerm = granted }

    var tracks by remember { mutableStateOf<List<AudioTrackItem>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var groupByFolder by remember { mutableStateOf(false) }
    var selectedFolder by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(hasPerm) {
        if (!hasPerm) return@LaunchedEffect
        loading = true
        tracks = loadAudioTracks(context)
        loading = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 16.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.audio),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (tracks.isNotEmpty()) {
                IconButton(
                    onClick = {
                        val shuffled = tracks.shuffled()
                        onPlayTracks(shuffled, 0)
                    },
                ) {
                    Icon(
                        imageVector = NextIcons.Play,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        if (!hasPerm) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = NextIcons.Audio,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = stringResource(R.string.audio_permission_prompt),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Button(onClick = { launcher.launch(permission) }) {
                        Text(stringResource(R.string.grant_permission))
                    }
                }
            }
            return@Column
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            singleLine = true,
            shape = RoundedCornerShape(99.dp),
            leadingIcon = { Icon(NextIcons.Search, contentDescription = null) },
            placeholder = { Text(stringResource(R.string.search_audio_hint)) },
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = !groupByFolder,
                onClick = {
                    groupByFolder = false
                    selectedFolder = null
                },
                label = { Text(stringResource(R.string.all_tracks)) },
            )
            FilterChip(
                selected = groupByFolder,
                onClick = { groupByFolder = true },
                label = { Text(stringResource(R.string.folders)) },
            )
            if (selectedFolder != null) {
                FilterChip(
                    selected = true,
                    onClick = { selectedFolder = null },
                    label = { Text(selectedFolder!!) },
                )
            }
        }

        if (loading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Column
        }

        val filtered = remember(tracks, query, selectedFolder) {
            tracks.filter { item ->
                val matchFolder = selectedFolder == null || item.folder == selectedFolder
                val q = query.trim()
                val matchQ = q.isEmpty() ||
                    item.title.contains(q, ignoreCase = true) ||
                    item.artist.contains(q, ignoreCase = true) ||
                    item.folder.contains(q, ignoreCase = true)
                matchFolder && matchQ
            }
        }

        if (groupByFolder && selectedFolder == null && query.isBlank()) {
            val pinnedFolders = appPrefs.pinnedAudioFolders
            val folders = remember(tracks, pinnedFolders) {
                tracks.groupBy { it.folder }.entries.sortedWith(
                    compareByDescending<Map.Entry<String, List<AudioTrackItem>>> {
                        it.key in pinnedFolders
                    }.thenBy { it.key.lowercase() },
                )
            }
            val density = LocalDensity.current
            val pinRevealPx = with(density) { 64.dp.toPx() }
            val pinThresholdPx = with(density) { 32.dp.toPx() }
            val playlistTriggerPx = with(density) { 52.dp.toPx() }
            val maxLeftPx = with(density) { 88.dp.toPx() }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(folders, key = { it.key }) { (folderName, itemsInFolder) ->
                    val isPinned = folderName in pinnedFolders
                    val offsetX = remember(folderName) { Animatable(0f) }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp)),
                    ) {
                        if (offsetX.value > 2f) {
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .padding(start = 8.dp),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                IconButton(
                                    onClick = {
                                        scope.launch {
                                            preferencesRepository.updateApplicationPreferences { prefs ->
                                                val updated = if (isPinned) {
                                                    prefs.pinnedAudioFolders - folderName
                                                } else {
                                                    prefs.pinnedAudioFolders + folderName
                                                }
                                                prefs.copy(pinnedAudioFolders = updated)
                                            }
                                            offsetX.animateTo(0f, tween(200))
                                        }
                                    },
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                ) {
                                    Icon(
                                        imageVector = NextIcons.Pin,
                                        contentDescription = stringResource(
                                            if (isPinned) R.string.unpin_folder else R.string.pin_folder,
                                        ),
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        } else if (offsetX.value < -2f) {
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .padding(end = 16.dp),
                                contentAlignment = Alignment.CenterEnd,
                            ) {
                                Icon(
                                    imageVector = NextIcons.PlaylistAdd,
                                    contentDescription = stringResource(R.string.add_to_playlist),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                                .draggable(
                                    orientation = Orientation.Horizontal,
                                    state = rememberDraggableState { delta ->
                                        scope.launch {
                                            val next = (offsetX.value + delta).coerceIn(-maxLeftPx, pinRevealPx)
                                            offsetX.snapTo(next)
                                        }
                                    },
                                    onDragStopped = {
                                        scope.launch {
                                            when {
                                                offsetX.value >= pinThresholdPx -> {
                                                    offsetX.animateTo(pinRevealPx, tween(180))
                                                }
                                                offsetX.value <= -playlistTriggerPx -> {
                                                    pendingPlaylistTracks = itemsInFolder
                                                    offsetX.animateTo(0f, tween(200))
                                                }
                                                else -> {
                                                    offsetX.animateTo(0f, tween(180))
                                                }
                                            }
                                        }
                                    },
                                )
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    if (offsetX.value != 0f) {
                                        scope.launch { offsetX.animateTo(0f, tween(180)) }
                                    } else {
                                        selectedFolder = folderName
                                    }
                                },
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isPinned) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.primaryContainer
                                            },
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = NextIcons.Folder,
                                        contentDescription = null,
                                        tint = if (isPinned) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        },
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = folderName,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = if (isPinned) {
                                            "${itemsInFolder.size} · ${stringResource(R.string.pinned)}"
                                        } else {
                                            "${itemsInFolder.size}"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isPinned) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            val density = LocalDensity.current
            val playlistTriggerPx = with(density) { 52.dp.toPx() }
            val maxLeftPx = with(density) { 88.dp.toPx() }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(filtered.indices.toList(), key = { filtered[it].uri.toString() }) { idx ->
                    val track = filtered[idx]
                    val offsetX = remember(track.uri.toString()) { Animatable(0f) }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp)),
                    ) {
                        if (offsetX.value < -2f) {
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .padding(end = 16.dp),
                                contentAlignment = Alignment.CenterEnd,
                            ) {
                                Icon(
                                    imageVector = NextIcons.PlaylistAdd,
                                    contentDescription = stringResource(R.string.add_to_playlist),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                                .draggable(
                                    orientation = Orientation.Horizontal,
                                    state = rememberDraggableState { delta ->
                                        scope.launch {
                                            val next = (offsetX.value + delta).coerceIn(-maxLeftPx, 0f)
                                            offsetX.snapTo(next)
                                        }
                                    },
                                    onDragStopped = {
                                        scope.launch {
                                            if (offsetX.value <= -playlistTriggerPx) {
                                                pendingPlaylistTracks = listOf(track)
                                            }
                                            offsetX.animateTo(0f, tween(200))
                                        }
                                    },
                                )
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onPlayTracks(filtered, idx) },
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = NextIcons.Audio,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = track.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${track.artist} · ${track.folder}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = formatAudioDuration(track.durationMs),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (pendingPlaylistTracks.isNotEmpty()) {
        val addedMessage = stringResource(R.string.added_to_playlist)
        AlertDialog(
            onDismissRequest = {
                pendingPlaylistTracks = emptyList()
                newPlaylistName = ""
            },
            title = { Text(text = stringResource(R.string.add_to_playlist)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = newPlaylistName,
                            onValueChange = { newPlaylistName = it },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            label = { Text(stringResource(R.string.playlist_name)) },
                        )
                        Button(
                            enabled = newPlaylistName.isNotBlank(),
                            onClick = {
                                val name = newPlaylistName.trim()
                                val items = pendingPlaylistTracks
                                pendingPlaylistTracks = emptyList()
                                newPlaylistName = ""
                                scope.launch {
                                    runCatching {
                                        withContext(Dispatchers.IO) {
                                            val playlistId = playlistRepository.create(name = name)
                                            playlistRepository.addAudioItems(
                                                playlistId = playlistId,
                                                items = items.map { it.uri.toString() to "${it.title} — ${it.artist}" },
                                            )
                                        }
                                    }.onSuccess {
                                        Toast.makeText(context, addedMessage, Toast.LENGTH_SHORT).show()
                                    }.onFailure { err ->
                                        Toast.makeText(context, err.message ?: "Error", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                        ) {
                            Text(stringResource(R.string.create_playlist))
                        }
                    }
                    if (localPlaylists.isEmpty()) {
                        Text(
                            text = stringResource(R.string.no_playlists),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 240.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            items(localPlaylists, key = { it.id }) { playlist ->
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            val items = pendingPlaylistTracks
                                            pendingPlaylistTracks = emptyList()
                                            newPlaylistName = ""
                                            scope.launch {
                                                runCatching {
                                                    withContext(Dispatchers.IO) {
                                                        playlistRepository.addAudioItems(
                                                            playlistId = playlist.id,
                                                            items = items.map { it.uri.toString() to "${it.title} — ${it.artist}" },
                                                        )
                                                    }
                                                }.onSuccess {
                                                    Toast.makeText(context, addedMessage, Toast.LENGTH_SHORT).show()
                                                }.onFailure { err ->
                                                    Toast.makeText(context, err.message ?: "Error", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        },
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = playlist.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Text(
                                            text = "${playlist.itemCount}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingPlaylistTracks = emptyList()
                        newPlaylistName = ""
                    },
                ) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

private fun formatAudioDuration(ms: Long): String {
    val totalSec = (ms / 1000).coerceAtLeast(0)
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) {
        "%d:%02d:%02d".format(h, m, s)
    } else {
        "%02d:%02d".format(m, s)
    }
}

private suspend fun loadAudioTracks(context: Context): List<AudioTrackItem> =
    withContext(Dispatchers.IO) {
        val list = mutableListOf<AudioTrackItem>()
        val proj = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATA,
        )
        val sort = "${MediaStore.Audio.Media.TITLE} ASC"
        runCatching {
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                proj,
                "${MediaStore.Audio.Media.DURATION} > 2000",
                null,
                sort,
            )?.use { c ->
                val idCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val durCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val dataCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
                while (c.moveToNext()) {
                    val id = c.getLong(idCol)
                    val uri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        id,
                    )
                    val title = c.getString(titleCol).orEmpty().ifBlank { "Audio" }
                    val artist = c.getString(artistCol).orEmpty()
                        .takeIf { it.isNotBlank() && it != "<unknown>" } ?: "Unknown"
                    val dur = c.getLong(durCol)
                    val path = c.getString(dataCol).orEmpty()
                    val folder = File(path).parentFile?.name ?: "Audio"
                    list.add(AudioTrackItem(uri, title, artist, folder, dur))
                }
            }
        }
        list
    }
