package dev.anilbeesetti.nextplayer.core.model

import kotlinx.serialization.Serializable

@Serializable
data class ApplicationPreferences(
    val sortBy: Sort.By = Sort.By.TITLE,
    val sortOrder: Sort.Order = Sort.Order.ASCENDING,
    val themeConfig: ThemeConfig = ThemeConfig.SYSTEM,
    val useHighContrastDarkTheme: Boolean = false,
    val useLiquidGlass: Boolean = false,
    val liquidGlassAlpha: Float = 0.72f,
    val useDynamicColors: Boolean = false,
    val tabOrder: List<String> = DEFAULT_TAB_ORDER,
    val hiddenTabs: Set<String> = DEFAULT_HIDDEN_TABS,
    val pinnedAudioFolders: Set<String> = emptySet(),
    val pinnedAudioTracks: Set<String> = emptySet(),
    val audioSortBy: String = "TITLE",
    val audioSortAsc: Boolean = true,
    val audioFoldersFirst: Boolean = false,
    val markLastPlayedMedia: Boolean = true,
    val isHistoryPaused: Boolean = false,
    val includeNetworkWatchHistory: Boolean = true,
    val excludeFolders: List<String> = emptyList(),
    val mediaViewMode: MediaViewMode = MediaViewMode.FOLDERS,
    val mediaLayoutMode: MediaLayoutMode = MediaLayoutMode.LIST,

    // Network browser
    val networkSortBy: Sort.By = Sort.By.TITLE,
    val networkSortOrder: Sort.Order = Sort.Order.ASCENDING,
    val networkMediaLayoutMode: MediaLayoutMode = MediaLayoutMode.LIST,

    // Fields
    val showDurationField: Boolean = true,
    val showFolderDurationField: Boolean = true,
    val showExtensionField: Boolean = false,
    val showPathField: Boolean = true,
    val showResolutionField: Boolean = false,
    val showSizeField: Boolean = false,
    val showThumbnailField: Boolean = true,
    val showPlayedProgress: Boolean = true,

    val newVideoThresholdDays: Int = 7,

    // Thumbnail generation
    val thumbnailGenerationStrategy: ThumbnailGenerationStrategy =
        ThumbnailGenerationStrategy.FRAME_AT_PERCENTAGE,
    val thumbnailFramePosition: Float = DEFAULT_THUMBNAIL_FRAME_POSITION,

    // Last playback / navigation state
    val lastTopLevelTab: String = "MEDIA",
    val lastVideoFolderPath: String? = null,
    val lastAudioFolder: String? = null,
    val lastAudioUri: String = "",
    val lastAudioTitle: String = "",
    val lastAudioArtist: String = "",
    val lastAudioPositionMs: Long = 0L,
    val lastAudioQueueUris: List<String> = emptyList(),
) {

    companion object {
        const val DEFAULT_THUMBNAIL_FRAME_POSITION = 0.33f
        val DEFAULT_TAB_ORDER = listOf("MEDIA", "AUDIO", "PLAYLISTS", "NETWORK", "MORE")
        val DEFAULT_HIDDEN_TABS = setOf("NETWORK")
    }
}
