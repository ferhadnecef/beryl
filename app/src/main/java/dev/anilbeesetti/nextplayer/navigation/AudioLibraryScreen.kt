package dev.anilbeesetti.nextplayer.navigation

import android.Manifest
import android.app.Activity
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.unit.sp
import dev.anilbeesetti.nextplayer.core.ui.components.LocalTopLevelBottomBarVisibleSetter
import dev.anilbeesetti.nextplayer.core.ui.theme.LocalLiquidGlass
import dev.anilbeesetti.nextplayer.core.ui.theme.LocalLiquidGlassAlpha
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items as listItems
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.saveable.rememberSaveable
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
import dev.anilbeesetti.nextplayer.feature.player.ui.MiniAudioTrack
import dev.anilbeesetti.nextplayer.feature.player.ui.rememberAudioQueuePlayer
import dev.anilbeesetti.nextplayer.feature.player.ui.rememberAudioQueuePlayerWithPosition
import dev.anilbeesetti.nextplayer.feature.player.ui.rememberMiniPlayerVisible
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
    val dateAdded: Long = 0L,
    val albumId: Long = 0L,
    val formatLabel: String = "",
)

fun EntryProviderScope<NavKey>.audioNavGraph(
    context: Context,
    backStack: NavBackStack<NavKey>,
) {
    entry<AudioRoute> {
        val playAudioQueue = rememberAudioQueuePlayerWithPosition()
        val preferencesRepository: PreferencesRepository = koinInject()
        val appPrefs by preferencesRepository.applicationPreferences.collectAsState(
            initial = ApplicationPreferences(),
        )
        AudioLibraryScreen(
            onPlayTracks = { tracks, startIndex ->
                if (tracks.isEmpty()) return@AudioLibraryScreen
                val target = tracks.getOrNull(startIndex)
                val resumePos = if (target != null &&
                    target.uri.toString() == appPrefs.lastAudioUri &&
                    appPrefs.lastAudioPositionMs > 0L
                ) {
                    appPrefs.lastAudioPositionMs
                } else {
                    0L
                }
                playAudioQueue(
                    tracks.map { MiniAudioTrack(it.uri, it.title, it.artist) },
                    startIndex,
                    resumePos,
                )
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AudioLibraryScreen(
    onPlayTracks: (List<AudioTrackItem>, Int) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val preferencesRepository: PreferencesRepository = koinInject()
    val playlistRepository: PlaylistRepository = koinInject()
    val loadedAppPrefs by preferencesRepository.applicationPreferences.collectAsState(
        initial = null,
    )
    val appPrefs = loadedAppPrefs ?: ApplicationPreferences()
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

    var tracks by remember { mutableStateOf(cachedAudioTracks) }
    var loading by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var showSearch by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var groupByFolder by remember(appPrefs.audioFoldersFirst) { mutableStateOf(appPrefs.audioFoldersFirst) }
    var selectedFolder by rememberSaveable { mutableStateOf<String?>(null) }
    var restoredAudioFolder by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(loadedAppPrefs) {
        val prefs = loadedAppPrefs ?: return@LaunchedEffect
        if (!restoredAudioFolder) {
            restoredAudioFolder = true
            if (selectedFolder == null && prefs.lastAudioFolder != null) {
                selectedFolder = prefs.lastAudioFolder
            }
        }
    }
    LaunchedEffect(selectedFolder, restoredAudioFolder) {
        if (!restoredAudioFolder) return@LaunchedEffect
        if (loadedAppPrefs?.lastAudioFolder != selectedFolder) {
            preferencesRepository.updateApplicationPreferences {
                it.copy(lastAudioFolder = selectedFolder)
            }
        }
    }
    var selectedFolderNames by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedTrackUris by remember { mutableStateOf<Set<String>>(emptySet()) }
    var infoTrack by remember { mutableStateOf<AudioTrackItem?>(null) }
    var pendingDeleteTracks by remember { mutableStateOf<List<AudioTrackItem>>(emptyList()) }

    val deleteLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            scope.launch {
                val loaded = loadAudioTracks(context)
                cachedAudioTracks = loaded
                tracks = loaded
            }
        }
    }

    val isFolderMode = groupByFolder && selectedFolder == null && query.isBlank()
    val isSelectionMode = selectedFolderNames.isNotEmpty() || selectedTrackUris.isNotEmpty()
    val setBottomBarVisible = LocalTopLevelBottomBarVisibleSetter.current

    androidx.compose.runtime.DisposableEffect(isSelectionMode) {
        setBottomBarVisible?.invoke(!isSelectionMode)
        onDispose {
            setBottomBarVisible?.invoke(true)
        }
    }

    BackHandler(enabled = isSelectionMode) {
        selectedFolderNames = emptySet()
        selectedTrackUris = emptySet()
    }

    LaunchedEffect(hasPerm) {
        if (!hasPerm || cachedAudioTracks.isNotEmpty()) return@LaunchedEffect
        loading = true
        val loaded = loadAudioTracks(context)
        cachedAudioTracks = loaded
        tracks = loaded
        loading = false
    }

    val pinnedTracks = appPrefs.pinnedAudioTracks
    val filtered = remember(
        tracks,
        query,
        selectedFolder,
        pinnedTracks,
        appPrefs.audioSortBy,
        appPrefs.audioSortAsc,
    ) {
        val base = tracks.filter { item ->
            val matchFolder = selectedFolder == null || item.folder == selectedFolder
            val q = query.trim()
            val matchQ = q.isEmpty() ||
                item.title.contains(q, ignoreCase = true) ||
                item.artist.contains(q, ignoreCase = true) ||
                item.folder.contains(q, ignoreCase = true)
            matchFolder && matchQ
        }
        val comparator = when (appPrefs.audioSortBy) {
            "DURATION" -> compareBy<AudioTrackItem> { it.durationMs }
            "DATE" -> compareBy<AudioTrackItem> { it.dateAdded }
            else -> compareBy<AudioTrackItem> { it.title.lowercase() }
        }.let { if (appPrefs.audioSortAsc) it else it.reversed() }

        base.sortedWith(
            compareByDescending<AudioTrackItem> { it.uri.toString() in pinnedTracks }
                .then(comparator),
        )
    }
    val pinnedFolders = appPrefs.pinnedAudioFolders
    val folders = remember(tracks, pinnedFolders, appPrefs.audioSortBy, appPrefs.audioSortAsc) {
        val folderComparator = when (appPrefs.audioSortBy) {
            "DURATION" -> compareBy<Map.Entry<String, List<AudioTrackItem>>> { e ->
                e.value.sumOf { it.durationMs }
            }
            "DATE" -> compareBy<Map.Entry<String, List<AudioTrackItem>>> { e ->
                e.value.maxOfOrNull { it.dateAdded } ?: 0L
            }
            else -> compareBy<Map.Entry<String, List<AudioTrackItem>>> { it.key.lowercase() }
        }.let { if (appPrefs.audioSortAsc) it else it.reversed() }

        tracks.groupBy { it.folder }.entries.sortedWith(
            compareByDescending<Map.Entry<String, List<AudioTrackItem>>> {
                it.key in pinnedFolders
            }.then(folderComparator),
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer),
    ) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            if (isSelectionMode) {
                val totalCount = if (isFolderMode) folders.size else filtered.size
                val selectedCount = if (isFolderMode) selectedFolderNames.size else selectedTrackUris.size
                Surface(
                    onClick = {
                        selectedFolderNames = emptySet()
                        selectedTrackUris = emptySet()
                    },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = NextIcons.Close,
                            contentDescription = stringResource(R.string.cancel),
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.m_n_selected, selectedCount, totalCount),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
                FilledTonalIconButton(
                    onClick = {
                        if (isFolderMode) {
                            selectedFolderNames = if (selectedFolderNames.size == folders.size) {
                                emptySet()
                            } else {
                                folders.map { it.key }.toSet()
                            }
                        } else {
                            selectedTrackUris = if (selectedTrackUris.size == filtered.size) {
                                emptySet()
                            } else {
                                filtered.map { it.uri.toString() }.toSet()
                            }
                        }
                    },
                ) {
                    Icon(
                        imageVector = if (selectedCount != totalCount) {
                            NextIcons.SelectAll
                        } else {
                            NextIcons.DeselectAll
                        },
                        contentDescription = null,
                    )
                }
            } else {
                Text(
                    text = stringResource(R.string.audio),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (tracks.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                if (showSearch) {
                                    showSearch = false
                                    query = ""
                                } else {
                                    showSearch = true
                                }
                            },
                        ) {
                            Icon(
                                imageVector = if (showSearch) NextIcons.Close else NextIcons.Search,
                                contentDescription = stringResource(R.string.search_audio_hint),
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        IconButton(
                            onClick = { showSortMenu = true },
                        ) {
                            Icon(
                                imageVector = NextIcons.Reorder,
                                contentDescription = stringResource(R.string.audio_sort_by),
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                            DropdownMenu(
                                expanded = showSortMenu,
                                onDismissRequest = { showSortMenu = false },
                            ) {
                                val sortOptions = listOf(
                                    "TITLE" to R.string.title,
                                    "DURATION" to R.string.duration,
                                    "DATE" to R.string.date,
                                )
                                sortOptions.forEach { (key, labelRes) ->
                                    DropdownMenuItem(
                                        text = { Text(stringResource(labelRes)) },
                                        trailingIcon = {
                                            if (appPrefs.audioSortBy == key) {
                                                Icon(
                                                    imageVector = if (appPrefs.audioSortAsc) {
                                                        NextIcons.ArrowUpward
                                                    } else {
                                                        NextIcons.ArrowDownward
                                                    },
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                )
                                            }
                                        },
                                        onClick = {
                                            showSortMenu = false
                                            scope.launch {
                                                preferencesRepository.updateApplicationPreferences { prefs ->
                                                    val asc = if (prefs.audioSortBy == key) !prefs.audioSortAsc else true
                                                    prefs.copy(audioSortBy = key, audioSortAsc = asc)
                                                }
                                            }
                                        },
                                    )
                                }
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.audio_swap_tabs)) },
                                    trailingIcon = {
                                        if (appPrefs.audioFoldersFirst) {
                                            Icon(
                                                imageVector = NextIcons.Check,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    },
                                    onClick = {
                                        showSortMenu = false
                                        scope.launch {
                                            preferencesRepository.updateApplicationPreferences { prefs ->
                                                prefs.copy(audioFoldersFirst = !prefs.audioFoldersFirst)
                                            }
                                        }
                                    },
                                )
                            }
                        }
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
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .background(MaterialTheme.colorScheme.background),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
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

        AnimatedVisibility(visible = showSearch || query.isNotEmpty()) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                singleLine = true,
                shape = RoundedCornerShape(99.dp),
                leadingIcon = { Icon(NextIcons.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(NextIcons.Close, contentDescription = null)
                        }
                    }
                },
                placeholder = { Text(stringResource(R.string.search_audio_hint)) },
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val allTracksChip: @Composable () -> Unit = {
                FilterChip(
                    selected = !groupByFolder,
                    onClick = {
                        groupByFolder = false
                        selectedFolder = null
                        selectedFolderNames = emptySet()
                        selectedTrackUris = emptySet()
                    },
                    label = { Text(stringResource(R.string.all_tracks)) },
                )
            }
            val foldersChip: @Composable () -> Unit = {
                FilterChip(
                    selected = groupByFolder,
                    onClick = {
                        groupByFolder = true
                        selectedFolderNames = emptySet()
                        selectedTrackUris = emptySet()
                    },
                    label = { Text(stringResource(R.string.folders)) },
                )
            }
            if (appPrefs.audioFoldersFirst) {
                foldersChip()
                allTracksChip()
            } else {
                allTracksChip()
                foldersChip()
            }
            if (selectedFolder != null) {
                FilterChip(
                    selected = true,
                    onClick = {
                        selectedFolder = null
                        selectedTrackUris = emptySet()
                    },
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

        val isWideScreen = LocalConfiguration.current.screenWidthDp >= 600
        if (isFolderMode) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(if (isWideScreen) 2 else 1),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 160.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(folders, key = { it.key }, contentType = { "audio_folder" }) { (folderName, itemsInFolder) ->
                    val isPinned = folderName in pinnedFolders

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(76.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .combinedClickable(
                                onClick = {
                                    if (isSelectionMode) {
                                        selectedFolderNames = if (folderName in selectedFolderNames) {
                                            selectedFolderNames - folderName
                                        } else {
                                            selectedFolderNames + folderName
                                        }
                                    } else {
                                        selectedFolder = folderName
                                    }
                                },
                                onLongClick = {
                                    selectedFolderNames = selectedFolderNames + folderName
                                },
                            ),
                        color = if (folderName in selectedFolderNames) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Row(
                                modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = ImageVector.vectorResource(id = R.drawable.folder_thumb),
                                        contentDescription = null,
                                        tint = if (isPinned) {
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.32f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerHigh
                                        },
                                        modifier = Modifier
                                            .width(56.dp)
                                            .aspectRatio(20 / 17f),
                                    )
                                    if (isPinned) {
                                        Icon(
                                            imageVector = NextIcons.Pin,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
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
        } else {
            val density = LocalDensity.current
            val playlistTriggerPx = with(density) { 52.dp.toPx() }
            val maxLeftPx = with(density) { 88.dp.toPx() }

            LazyVerticalGrid(
                columns = GridCells.Fixed(if (isWideScreen) 2 else 1),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 160.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(filtered.indices.toList(), key = { filtered[it].uri.toString() }, contentType = { "audio_track" }) { idx ->
                    val track = filtered[idx]
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(76.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .combinedClickable(
                                onClick = {
                                    val key = track.uri.toString()
                                    if (isSelectionMode) {
                                        selectedTrackUris = if (key in selectedTrackUris) {
                                            selectedTrackUris - key
                                        } else {
                                            selectedTrackUris + key
                                        }
                                    } else {
                                        onPlayTracks(filtered, idx)
                                    }
                                },
                                onLongClick = {
                                    selectedTrackUris = selectedTrackUris + track.uri.toString()
                                },
                            ),
                        color = if (track.uri.toString() in selectedTrackUris) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AudioTrackArtwork(
                                albumId = track.albumId,
                                formatLabel = track.formatLabel,
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (track.artist.isNotBlank()) {
                                    Text(
                                        text = track.artist,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            if (track.uri.toString() in pinnedTracks) {
                                Icon(
                                    imageVector = NextIcons.Pin,
                                    contentDescription = stringResource(R.string.pinned),
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Spacer(Modifier.width(4.dp))
                            }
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
    }

    val isGlass = LocalLiquidGlass.current
    val isTablet = LocalConfiguration.current.smallestScreenWidthDp >= 600
    val isMiniPlayerVisible = rememberMiniPlayerVisible()
    val selectionCapsuleBottomPadding by animateDpAsState(
        targetValue = if (isMiniPlayerVisible) 84.dp else 12.dp,
        animationSpec = tween(240, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)),
        label = "selectionCapsuleBottomPadding",
    )
    val capsuleIconBtnSize = if (isTablet) 48.dp else 40.dp
    val capsuleIconSize = if (isTablet) 24.dp else 20.dp
    AnimatedVisibility(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .padding(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = selectionCapsuleBottomPadding,
            ),
        visible = isSelectionMode,
        enter = fadeIn(tween(220, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f))) +
            scaleIn(tween(240, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)), initialScale = 0.92f) +
            slideInVertically(tween(240, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f))) { it / 3 },
        exit = fadeOut(tween(170)) +
            scaleOut(tween(180), targetScale = 0.92f) +
            slideOutVertically(tween(180)) { it / 3 },
    ) {
        val selectedTracks = remember(tracks, selectedFolderNames, selectedTrackUris, isFolderMode) {
            if (isFolderMode) {
                tracks.filter { it.folder in selectedFolderNames }
            } else {
                tracks.filter { it.uri.toString() in selectedTrackUris }
            }
        }
        Row(
            modifier = Modifier
                .clip(shape = CircleShape)
                .background(
                    if (isGlass) Color(0xB80E161E) else MaterialTheme.colorScheme.surfaceContainerHigh,
                )
                .padding(
                    horizontal = if (isTablet) 14.dp else 10.dp,
                    vertical = if (isTablet) 6.dp else 4.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (isTablet) 6.dp else 1.dp),
        ) {
            IconButton(
                onClick = {
                    if (selectedTracks.isNotEmpty()) {
                        onPlayTracks(selectedTracks, 0)
                    }
                    selectedFolderNames = emptySet()
                    selectedTrackUris = emptySet()
                },
                modifier = Modifier.size(capsuleIconBtnSize),
            ) {
                Icon(
                    imageVector = NextIcons.Play,
                    contentDescription = stringResource(R.string.play),
                    modifier = Modifier.size(capsuleIconSize),
                )
            }
            IconButton(
                onClick = {
                    if (selectedTracks.isNotEmpty()) {
                        pendingPlaylistTracks = selectedTracks
                    }
                    selectedFolderNames = emptySet()
                    selectedTrackUris = emptySet()
                },
                modifier = Modifier.size(capsuleIconBtnSize),
            ) {
                Icon(
                    imageVector = NextIcons.PlaylistAdd,
                    contentDescription = stringResource(R.string.add_to_playlist),
                    modifier = Modifier.size(capsuleIconSize),
                )
            }
            IconButton(
                onClick = {
                    if (selectedTracks.isNotEmpty()) {
                        val shareIntent = if (selectedTracks.size == 1) {
                            Intent(Intent.ACTION_SEND).apply {
                                type = "audio/*"
                                putExtra(Intent.EXTRA_STREAM, selectedTracks.first().uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                        } else {
                            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                                type = "audio/*"
                                putParcelableArrayListExtra(
                                    Intent.EXTRA_STREAM,
                                    ArrayList(selectedTracks.map { it.uri }),
                                )
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                        }
                        context.startActivity(Intent.createChooser(shareIntent, null))
                    }
                    selectedFolderNames = emptySet()
                    selectedTrackUris = emptySet()
                },
                modifier = Modifier.size(capsuleIconBtnSize),
            ) {
                Icon(
                    imageVector = NextIcons.Share,
                    contentDescription = stringResource(R.string.share),
                    modifier = Modifier.size(capsuleIconSize),
                )
            }
            if (!isFolderMode && selectedTracks.size == 1) {
                IconButton(
                    onClick = {
                        infoTrack = selectedTracks.first()
                        selectedTrackUris = emptySet()
                    },
                    modifier = Modifier.size(capsuleIconBtnSize),
                ) {
                    Icon(
                        imageVector = NextIcons.Info,
                        contentDescription = stringResource(R.string.info),
                        modifier = Modifier.size(capsuleIconSize),
                    )
                }
            }
            if ((isFolderMode && selectedFolderNames.isNotEmpty()) || (!isFolderMode && selectedTrackUris.isNotEmpty())) {
                IconButton(
                    onClick = {
                        if (isFolderMode) {
                            val targetFolders = selectedFolderNames
                            scope.launch {
                                preferencesRepository.updateApplicationPreferences { prefs ->
                                    val allPinned = targetFolders.all { it in prefs.pinnedAudioFolders }
                                    val updated = if (allPinned) {
                                        prefs.pinnedAudioFolders - targetFolders
                                    } else {
                                        prefs.pinnedAudioFolders + targetFolders
                                    }
                                    prefs.copy(pinnedAudioFolders = updated)
                                }
                            }
                            selectedFolderNames = emptySet()
                        } else {
                            val targetUris = selectedTrackUris
                            scope.launch {
                                preferencesRepository.updateApplicationPreferences { prefs ->
                                    val allPinned = targetUris.all { it in prefs.pinnedAudioTracks }
                                    val updated = if (allPinned) {
                                        prefs.pinnedAudioTracks - targetUris
                                    } else {
                                        prefs.pinnedAudioTracks + targetUris
                                    }
                                    prefs.copy(pinnedAudioTracks = updated)
                                }
                            }
                            selectedTrackUris = emptySet()
                        }
                    },
                    modifier = Modifier.size(capsuleIconBtnSize),
                ) {
                    Icon(
                        imageVector = NextIcons.Pin,
                        contentDescription = stringResource(R.string.pin_folder),
                        modifier = Modifier.size(capsuleIconSize),
                    )
                }
            }
            IconButton(
                onClick = {
                    if (selectedTracks.isNotEmpty()) {
                        pendingDeleteTracks = selectedTracks
                    }
                },
                modifier = Modifier.size(capsuleIconBtnSize),
            ) {
                Icon(
                    imageVector = NextIcons.Delete,
                    contentDescription = stringResource(R.string.delete),
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(capsuleIconSize),
                )
            }
        }
    }
    }

    infoTrack?.let { item ->
        AlertDialog(
            onDismissRequest = { infoTrack = null },
            title = { Text(text = item.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(text = "${item.artist} · ${item.folder}", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = formatAudioDuration(item.durationMs),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { infoTrack = null }) {
                    Text(stringResource(android.R.string.ok))
                }
            },
        )
    }

    if (pendingDeleteTracks.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { pendingDeleteTracks = emptyList() },
            title = { Text(text = stringResource(R.string.delete)) },
            text = { Text(text = "${pendingDeleteTracks.size}") },
            confirmButton = {
                TextButton(
                    onClick = {
                        val toDelete = pendingDeleteTracks
                        pendingDeleteTracks = emptyList()
                        selectedFolderNames = emptySet()
                        selectedTrackUris = emptySet()
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            val pi = MediaStore.createDeleteRequest(
                                context.contentResolver,
                                toDelete.map { it.uri },
                            )
                            deleteLauncher.launch(IntentSenderRequest.Builder(pi.intentSender).build())
                        } else {
                            scope.launch {
                                withContext(Dispatchers.IO) {
                                    toDelete.forEach {
                                        runCatching { context.contentResolver.delete(it.uri, null, null) }
                                    }
                                }
                                tracks = loadAudioTracks(context)
                            }
                        }
                    },
                ) {
                    Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteTracks = emptyList() }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (pendingPlaylistTracks.isNotEmpty()) {
        val addedMessage = stringResource(R.string.added_to_playlist)
        AlertDialog(
            onDismissRequest = {
                pendingPlaylistTracks = emptyList()
                newPlaylistName = ""
            },
            containerColor = if (LocalLiquidGlass.current) Color(0xFF0E1814).copy(alpha = LocalLiquidGlassAlpha.current) else MaterialTheme.colorScheme.surfaceContainerHigh,
            title = {
                Text(
                    text = stringResource(R.string.add_to_playlist),
                    style = MaterialTheme.typography.titleMedium,
                )
            },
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
                            shape = RoundedCornerShape(99.dp),
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.playlist_name),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                        )
                        Button(
                            enabled = newPlaylistName.isNotBlank(),
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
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
                            Text(stringResource(android.R.string.ok))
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
                                .heightIn(max = 170.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            listItems(localPlaylists, key = { it.id }) { playlist ->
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

@Volatile
private var cachedAudioTracks: List<AudioTrackItem> = emptyList()

private val audioArtworkCache = LruCache<Long, ImageBitmap>(120)
private val missingAudioArtworkIds = java.util.Collections.synchronizedSet(HashSet<Long>())

@Composable
private fun AudioTrackArtwork(
    albumId: Long,
    formatLabel: String,
) {
    val context = LocalContext.current
    var artwork by remember(albumId) {
        mutableStateOf(if (albumId > 0L) audioArtworkCache.get(albumId) else null)
    }

    LaunchedEffect(albumId) {
        if (albumId > 0L &&
            artwork == null &&
            albumId !in missingAudioArtworkIds &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
        ) {
            val loaded = withContext(Dispatchers.IO) {
                runCatching {
                    val albumUri = ContentUris.withAppendedId(
                        Uri.parse("content://media/external/audio/albumart"),
                        albumId,
                    )
                    context.contentResolver.loadThumbnail(albumUri, Size(128, 128), null).asImageBitmap()
                }.getOrNull()
            }
            if (loaded != null) {
                audioArtworkCache.put(albumId, loaded)
                artwork = loaded
            } else {
                missingAudioArtworkIds.add(albumId)
            }
        }
    }

    Box(modifier = Modifier.size(44.dp)) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            if (artwork != null) {
                Image(
                    bitmap = artwork!!,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = NextIcons.Audio,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (formatLabel.isNotBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .clip(RoundedCornerShape(4.dp))
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.88f))
                    .padding(horizontal = 3.dp, vertical = 1.dp),
            ) {
                Text(
                    text = formatLabel,
                    fontSize = 8.sp,
                    lineHeight = 9.sp,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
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
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.ALBUM_ID,
        )
        val sort = "${MediaStore.Audio.Media.TITLE} ASC"
        val nomediaCache = HashMap<String, Boolean>()
        fun hasNomediaInHierarchy(dir: File?): Boolean {
            var cur = dir
            while (cur != null) {
                val key = cur.absolutePath
                nomediaCache[key]?.let { return it }
                if (File(cur, ".nomedia").exists()) {
                    nomediaCache[key] = true
                    return true
                }
                if (key == "/storage" || key == "/storage/emulated" || key == "/") {
                    nomediaCache[key] = false
                    return false
                }
                cur = cur.parentFile
            }
            if (dir != null) nomediaCache[dir.absolutePath] = false
            return false
        }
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
                val dateCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                val albumCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                while (c.moveToNext()) {
                    val id = c.getLong(idCol)
                    val uri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        id,
                    )
                    val title = c.getString(titleCol).orEmpty().ifBlank { "Audio" }
                    val artist = c.getString(artistCol).orEmpty()
                        .takeIf { it.isNotBlank() && it != "<unknown>" }.orEmpty()
                    val dur = c.getLong(durCol)
                    val path = c.getString(dataCol).orEmpty()
                    val file = File(path)
                    if (hasNomediaInHierarchy(file.parentFile)) continue
                    val folder = file.parentFile?.name ?: "Audio"
                    val formatLabel = file.extension.uppercase().take(4)
                    val dateAdded = c.getLong(dateCol)
                    val albumId = c.getLong(albumCol)
                    list.add(AudioTrackItem(uri, title, artist, folder, dur, dateAdded, albumId, formatLabel))
                }
            }
        }
        list
    }
