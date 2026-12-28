package com.filman.player.core.presentation.player

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import com.filman.player.core.data.api.model.content.RecommendationItemView
import com.filman.player.core.data.api.model.content.SeriesEpisodeView
import com.filman.player.core.data.api.model.content.SeriesView
import com.filman.player.core.data.api.model.content.SignedLinkSourceTarget
import com.filman.player.core.data.preferences.PlaybackSettingsStore
import com.filman.player.core.data.preferences.SeasonSelectionStore
import com.filman.player.core.data.repository.ContentRepository
import com.filman.player.core.i18n.UiText
import com.filman.player.core.presentation.playback.toResumePositionMs
import com.filman.player.core.presentation.series.SeriesSelectionResolver
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@HiltViewModel
@OptIn(UnstableApi::class)
class VideoPlayerViewModel @Inject constructor(
    private val basePlayer: Player,
    private val contentRepository: ContentRepository,
    private val seasonSelectionStore: SeasonSelectionStore,
    private val playbackSettingsStore: PlaybackSettingsStore
) : ViewModel() {
    val player: Player = object : ForwardingPlayer(basePlayer) {
        override fun seekToNext() {
            if (hasNextMediaItem()) {
                seekToNextMediaItem()
            }
        }

        override fun seekToPrevious() {
            if (hasPreviousMediaItem()) {
                seekToPreviousMediaItem()
            }
        }
    }

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    private var currentRequest: PlaybackRequest? = null
    private var currentMovieSession: MoviePlaybackSession? = null
    private var currentSeriesSession: SeriesPlaybackSession? = null
    private var currentSignedPlayback: SignedPlaybackSession? = null
    private var initializationJob: Job? = null
    private var recoveryJob: Job? = null
    private var qualitySwitchJob: Job? = null
    private var playbackProgressSyncJob: Job? = null
    private val autoRetryAttemptsByMediaId = mutableMapOf<String, Int>()
    private val lastSyncedPlaybackSnapshots = mutableMapOf<String, PlaybackProgressSnapshot>()
    private val savedApiProgressSeconds = mutableMapOf<String, Int>()
    private val progressWriteGuard = PlaybackProgressWriteGuard()
    private val watchedEpisodeIds = mutableSetOf<Int>()
    private var lastSyncedActiveEpisode: ActiveEpisodeSelection? = null
    private var pendingInitialSeek: PendingInitialSeek? = null
    private val playerScreenVisibilityController = PlayerScreenVisibilityController()

    private val playerListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            syncCurrentSeriesEpisode()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED) {
                persistCurrentPlaybackProgress(force = true)
                _uiState.update { it.copy(isEnded = true) }
            }

            if (playbackState == Player.STATE_READY) {
                applyPendingInitialSeekIfNeeded()
                basePlayer.currentMediaItem?.mediaId?.let(autoRetryAttemptsByMediaId::remove)
                _uiState.update { currentState ->
                    currentState.copy(
                        isLoading = false,
                        errorMessage = null,
                        isEnded = false
                    )
                }
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) {
                startPlaybackProgressSync()
            } else {
                stopPlaybackProgressSync()
                persistCurrentPlaybackProgress(force = true)
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            val mediaId = basePlayer.currentMediaItem?.mediaId?.takeIf { it.isNotBlank() }
            if (mediaId == null) {
                showPlaybackError(UiText.key("player.error.interrupted"), preserveTitle = true)
                return
            }

            val attempts = autoRetryAttemptsByMediaId[mediaId] ?: 0
            if (attempts >= MAX_AUTO_REFRESH_ATTEMPTS) {
                showPlaybackError(
                    message = UiText.key("player.error.expired_link"),
                    preserveTitle = true
                )
                return
            }

            autoRetryAttemptsByMediaId[mediaId] = attempts + 1
            recoverCurrentPlayback(
                mediaId = mediaId,
                resumePositionMs = basePlayer.currentPosition,
                autoTriggered = true
            )
        }
    }

    init {
        basePlayer.addListener(playerListener)
    }

    fun onPlayerScreenStarted() {
        if (playerScreenVisibilityController.onPlayerScreenStarted() && canResumeVisiblePlayback()) {
            basePlayer.play()
        }
    }

    fun onPlayerScreenStopped() {
        playerScreenVisibilityController.onPlayerScreenStopped(wasPlaying = basePlayer.isPlaying)
        pauseAndPersistForHiddenScreen()
    }

    fun onPlayerScreenExited() {
        playerScreenVisibilityController.onPlayerScreenExited(wasPlaying = basePlayer.isPlaying)
        initializationJob?.cancel()
        recoveryJob?.cancel()
        qualitySwitchJob?.cancel()
        pauseAndPersistForHiddenScreen()
    }

    fun initializePlayback(
        movieId: Int,
        seriesId: Int,
        season: Int,
        episodeId: Int,
        startFromBeginning: Boolean = false
    ) {
        val request = PlaybackRequest(movieId, seriesId, season, episodeId, startFromBeginning)
        initializationJob?.cancel()
        recoveryJob?.cancel()
        qualitySwitchJob?.cancel()
        if (!request.startFromBeginning) {
            // Zwykle wznowienie - nie ma sensu chronic zapisany postep API.
            progressWriteGuard.clear()
        }
        persistCurrentPlaybackProgress(force = true)
        initializationJob = viewModelScope.launch {
            if (currentRequest == request && basePlayer.mediaItemCount > 0 && hasValidCurrentSignedLink()) {
                _uiState.update { currentState ->
                    currentState.copy(
                        isLoading = false,
                        errorMessage = null
                    )
                }
                syncCurrentSeriesEpisode()
                requestPlaybackStart()
                return@launch
            }

            currentRequest = request
            startPlaybackInitialization(request)
        }
    }

    fun playVideo(url: String) {
        initializationJob?.cancel()
        recoveryJob?.cancel()
        qualitySwitchJob?.cancel()
        persistCurrentPlaybackProgress(force = true)
        currentRequest = null
        currentMovieSession = null
        currentSeriesSession = null
        currentSignedPlayback = null
        stopPlaybackProgressSync()
        pendingInitialSeek = null
        lastSyncedPlaybackSnapshots.clear()
        savedApiProgressSeconds.clear()
        progressWriteGuard.clear()
        watchedEpisodeIds.clear()
        lastSyncedActiveEpisode = null
        autoRetryAttemptsByMediaId.clear()
        _uiState.value = PlayerUiState()
        prepareAndPlay(
            mediaItems = listOf(
                MediaItem.Builder()
                    .setMediaId("url:$url")
                    .setUri(url)
                    .build()
            )
        )
    }

    fun retryPlayback() {
        initializationJob?.cancel()
        recoveryJob?.cancel()
        qualitySwitchJob?.cancel()

        val currentMediaId = basePlayer.currentMediaItem?.mediaId?.takeIf { it.isNotBlank() }
        if (currentMediaId != null) {
            autoRetryAttemptsByMediaId.remove(currentMediaId)
            recoverCurrentPlayback(
                mediaId = currentMediaId,
                resumePositionMs = basePlayer.currentPosition,
                autoTriggered = false
            )
            return
        }

        val request = currentRequest ?: return
        initializePlayback(
            movieId = request.movieId,
            seriesId = request.seriesId,
            season = request.season,
            episodeId = request.episodeId,
            startFromBeginning = request.startFromBeginning
        )
    }

    /**
     * Restartuje biezace odtwarzanie od poczatku (jedno klikniecie).
     * Nadpisuje biezaca pozycje odtwarzania, ale nie kasuje postepu
     * zapiszanego w API - zapis jest wstrzymany, az uzytkownik przekroczy
     * poprzednio zapisana pozycje.
     */
    fun restartCurrentPlaybackFromBeginning() {
        if (basePlayer.mediaItemCount == 0) return

        val currentIndex = basePlayer.currentMediaItemIndex.coerceAtLeast(0)
        val currentMediaId = basePlayer.currentMediaItem?.mediaId?.takeIf { it.isNotBlank() }
        pendingInitialSeek = null

        if (currentMediaId != null) {
            val savedPositionSeconds = maxOf(
                savedApiProgressSeconds[currentMediaId] ?: 0,
                lastSyncedPlaybackSnapshots[currentMediaId]?.timeSeconds ?: 0,
                (basePlayer.currentPosition.coerceAtLeast(0L) / 1000L).toInt()
            )
            progressWriteGuard.protect(mediaId = currentMediaId, savedPositionSeconds = savedPositionSeconds)
        }

        if (basePlayer.mediaItemCount <= 1) {
            basePlayer.seekTo(0L)
        } else {
            basePlayer.seekTo(currentIndex, 0L)
        }

        currentMediaId?.let { mediaId ->
            lastSyncedPlaybackSnapshots.remove(mediaId)
        }
        persistCurrentPlaybackProgress(force = true)
    }

    fun selectPlaybackQuality(quality: String) {
        val availableManualQualities = currentAvailableManualPlaybackQualities()
        val resolvedQuality = resolvePlaybackQualitySelection(
            selectedQuality = normalizePlaybackQualityValue(quality),
            availableManualQualities = availableManualQualities
        )
        val previousQuality = uiState.value.selectedPlaybackQuality
        if (resolvedQuality == previousQuality) {
            return
        }

        qualitySwitchJob?.cancel()
        initializationJob?.cancel()
        recoveryJob?.cancel()

        val resumePositionMs = basePlayer.currentPosition.coerceAtLeast(0L)
        val currentMediaId = basePlayer.currentMediaItem?.mediaId
        val currentMediaIndex = basePlayer.currentMediaItemIndex.coerceAtLeast(0)

        qualitySwitchJob = viewModelScope.launch {
            _uiState.update { currentState ->
                currentState.copy(
                    isLoading = true,
                    errorMessage = null,
                    selectedPlaybackQuality = resolvedQuality,
                    availablePlaybackQualities = availableManualQualities
                )
            }

            val switchResult = when {
                currentMovieSession != null -> rebuildMoviePlaybackForQuality(
                    quality = resolvedQuality,
                    resumePositionMs = resumePositionMs
                )

                currentSeriesSession != null -> rebuildSeriesPlaybackForQuality(
                    quality = resolvedQuality,
                    currentMediaId = currentMediaId,
                    currentMediaIndex = currentMediaIndex,
                    resumePositionMs = resumePositionMs
                )

                else -> Result.failure(IllegalStateException("No active playback session"))
            }

            switchResult.onFailure {
                _uiState.update { currentState ->
                    currentState.copy(
                        isLoading = false,
                        errorMessage = UiText.key("player.error.new_link_failed"),
                        selectedPlaybackQuality = previousQuality,
                        availablePlaybackQualities = currentAvailableManualPlaybackQualities()
                    )
                }
            }
        }
    }

    override fun onCleared() {
        initializationJob?.cancel()
        recoveryJob?.cancel()
        qualitySwitchJob?.cancel()
        stopPlaybackProgressSync()
        persistCurrentPlaybackProgress(force = true)
        basePlayer.removeListener(playerListener)
        player.stop()
        player.clearMediaItems()
        player.release()
        super.onCleared()
    }

    private suspend fun startPlaybackInitialization(request: PlaybackRequest) {
        when {
            request.seriesId > 0 -> initializeSeriesPlayback(request)
            request.movieId > 0 -> initializeMoviePlayback(request)
            else -> showPlaybackError(UiText.key("player.error.no_data"))
        }
    }

    private suspend fun initializeMoviePlayback(request: PlaybackRequest) {
        _uiState.value = PlayerUiState(isLoading = true)

        val movie = contentRepository.getMovieDetails(request.movieId).getOrNull()
        val movieTitle = movie?.title
        if (currentRequest != request) return

        val availablePlaybackQualities = normalizeAvailablePlaybackQualities(movie?.availableQualities.orEmpty())
        val selectedPlaybackQuality = resolvePlaybackQualitySelection(
            selectedQuality = _uiState.value.selectedPlaybackQuality,
            availableManualQualities = supportedManualPlaybackQualities(availablePlaybackQualities)
        )

        val signedLink = contentRepository.createSignedLink(
            sourceTarget = SignedLinkSourceTarget.MOVIE,
            sourceId = request.movieId,
            quality = selectedPlaybackQuality
        ).getOrElse {
            showPlaybackError(
                message = UiText.key("player.error.movie_link_unavailable"),
                title = movieTitle
            )
            return
        }
        if (currentRequest != request) return

        val mediaId = movieMediaId(request.movieId)
        savedApiProgressSeconds[mediaId] = maxOf(
            savedApiProgressSeconds[mediaId] ?: 0,
            movie?.playbackProgress?.time ?: 0
        )
        if (request.startFromBeginning) {
            // "Odtworz od nowa" nie moze skasowac postepu zapisanego w API.
            progressWriteGuard.protect(
                mediaId = mediaId,
                savedPositionSeconds = movie?.playbackProgress?.time ?: 0
            )
        }
        currentMovieSession = MoviePlaybackSession(
            movieId = request.movieId,
            title = movieTitle,
            availablePlaybackQualities = availablePlaybackQualities
        )
        currentSeriesSession = null
        currentSignedPlayback = SignedPlaybackSession(
            signaturesByMediaId = mapOf(mediaId to signedLink.signature)
        )
        watchedEpisodeIds.clear()

        prepareAndPlay(
            mediaItems = listOf(
                MediaItem.Builder()
                    .setMediaId(mediaId)
                    .setUri(signedLink.url)
                    .build()
            ),
            startPositionMs = resolvePlaybackStartPositionMs(
                startFromBeginning = request.startFromBeginning,
                playbackProgress = movie?.playbackProgress
            )
        )

        _uiState.value = PlayerUiState(
            title = movieTitle,
            selectedPlaybackQuality = selectedPlaybackQuality,
            availablePlaybackQualities = availablePlaybackQualities,
            isLoading = false
        )

        loadMovieRecommendations(request.movieId)
    }

    private suspend fun initializeSeriesPlayback(request: PlaybackRequest) {
        _uiState.value = PlayerUiState(isLoading = true)

        val series = contentRepository.getSeriesDetails(request.seriesId).getOrElse {
            showPlaybackError(UiText.key("player.error.series_fetch_failed"))
            return
        }
        if (currentRequest != request) return

        val resolvedInitialEpisode = SeriesSelectionResolver.resolveInitialEpisode(
            series = series,
            requestedSeasonKey = request.season.takeIf { it > 0 }?.toString(),
            requestedEpisodeId = request.episodeId.takeIf { it > 0 },
            savedSeason = seasonSelectionStore.getSelectedSeason(request.seriesId),
            savedEpisodeIdForSeason = { seasonKey ->
                seasonSelectionStore.getSelectedEpisodeId(request.seriesId, seasonKey)
            }
        )
        val initialEpisode = resolvedInitialEpisode
            ?.takeIf { it.available }
            ?: resolvedInitialEpisode?.let { requestedEpisode ->
                firstAvailableEpisode(
                    series = series,
                    preferredSeasonKey = requestedEpisode.season.toString()
                )
            }
            ?: firstAvailableEpisode(
                series = series,
                preferredSeasonKey = request.season.takeIf { it > 0 }?.toString()
            )

        if (initialEpisode == null) {
            showPlaybackError(
                message = UiText.key("player.error.no_episodes"),
                title = series.title
            )
            return
        }

        val seasonKey = initialEpisode.season.toString()
        val orderedEpisodesForSeason = SeriesSelectionResolver
            .episodesForSeason(series, seasonKey)
            .filter(SeriesEpisodeView::available)

        if (orderedEpisodesForSeason.isEmpty()) {
            showPlaybackError(
                message = UiText.key("player.error.no_episodes"),
                title = series.title
            )
            return
        }

        val selectedPlaybackQuality = resolvePlaybackQualitySelection(
            selectedQuality = _uiState.value.selectedPlaybackQuality,
            availableManualQualities = supportedManualPlaybackQualities(initialEpisode.availableQualities)
        )

        val startIndex = orderedEpisodesForSeason.indexOfFirst { it.id == initialEpisode.id }.coerceAtLeast(0)

        // Generate signed links only for current episode + 2 next (to avoid rate limiting)
        val episodesToPreload = orderedEpisodesForSeason
            .drop(startIndex)
            .take(PRELOAD_EPISODES_COUNT)

        val signedEpisodes = mutableListOf<SignedEpisodePlayback>()
        for (episode in episodesToPreload) {
            val signedLink = contentRepository.createSignedLink(
                sourceTarget = SignedLinkSourceTarget.SERIES,
                sourceId = episode.id,
                quality = resolvePlaybackQualitySelection(
                    selectedQuality = selectedPlaybackQuality,
                    availableManualQualities = supportedManualPlaybackQualities(
                        episode.availableQualities
                    )
                )
            ).getOrElse {
                showPlaybackError(
                    message = UiText.key("player.error.episode_links_failed"),
                    title = series.title
                )
                return
            }
            if (currentRequest != request) return

            signedEpisodes += SignedEpisodePlayback(
                mediaId = episodeMediaId(episode.id),
                url = signedLink.url,
                signature = signedLink.signature,
                resumePositionMs = episode.playbackProgress.toResumePositionMs()
            )
        }

        currentMovieSession = null
        currentSeriesSession = SeriesPlaybackSession(
            seriesId = request.seriesId,
            episodes = orderedEpisodesForSeason,
            series = series
        )
        watchedEpisodeIds.clear()
        watchedEpisodeIds += series.seasons.values
            .flatten()
            .filter { it.watched }
            .map { it.id }
        currentSignedPlayback = SignedPlaybackSession(
            signaturesByMediaId = signedEpisodes.associate { episode ->
                episode.mediaId to episode.signature
            }
        )
        updateSelectedEpisode(request.seriesId, initialEpisode)

        val autoPlayNextEpisodeEnabled = playbackSettingsStore.isAutoPlayNextEpisodeEnabled()
        val seasonMediaItems = signedEpisodes.map { episode ->
            MediaItem.Builder()
                .setMediaId(episode.mediaId)
                .setUri(episode.url)
                .build()
        }
        val currentMediaItem = seasonMediaItems.getOrNull(0)
        savedApiProgressSeconds[episodeMediaId(initialEpisode.id)] = maxOf(
            savedApiProgressSeconds[episodeMediaId(initialEpisode.id)] ?: 0,
            initialEpisode.playbackProgress?.time ?: 0
        )
        if (request.startFromBeginning) {
            // "Odtworz od nowa" nie moze skasowac postepu zapisanego w API.
            progressWriteGuard.protect(
                mediaId = episodeMediaId(initialEpisode.id),
                savedPositionSeconds = initialEpisode.playbackProgress?.time ?: 0
            )
        }
        prepareAndPlay(
            mediaItems = if (autoPlayNextEpisodeEnabled) {
                seasonMediaItems
            } else {
                listOfNotNull(currentMediaItem)
            },
            startIndex = 0,
            startPositionMs = resolvePlaybackStartPositionMs(
                startFromBeginning = request.startFromBeginning,
                playbackProgress = initialEpisode.playbackProgress
            )
        )

        val previousEpisode = SeriesSelectionResolver.findAdjacentPlayableEpisode(
            series = series,
            currentEpisodeId = initialEpisode.id,
            offset = -1
        )
        val nextEpisode = SeriesSelectionResolver.findAdjacentPlayableEpisode(
            series = series,
            currentEpisodeId = initialEpisode.id,
            offset = 1
        )

        _uiState.value = PlayerUiState(
            title = seriesEpisodeTitle(initialEpisode),
            canGoPrevious = previousEpisode != null,
            canGoNext = nextEpisode != null,
            currentEpisode = initialEpisode,
            previousEpisodeTarget = previousEpisode?.toNavigationTarget(request.seriesId),
            nextEpisodeTarget = nextEpisode?.toNavigationTarget(request.seriesId),
            selectedPlaybackQuality = selectedPlaybackQuality,
            availablePlaybackQualities = normalizeAvailablePlaybackQualities(initialEpisode.availableQualities),
            isLoading = false
        )
        
        // Ensure next content is calculated immediately after state reset
        syncCurrentSeriesEpisode()
    }

    private suspend fun hasValidCurrentSignedLink(): Boolean {
        val mediaId = basePlayer.currentMediaItem?.mediaId?.takeIf { it.isNotBlank() } ?: return false
        val signature = currentSignedPlayback?.signaturesByMediaId?.get(mediaId) ?: return false
        return contentRepository.verifySignedLink(signature).getOrDefault(false)
    }

    private fun prepareAndPlay(
        mediaItems: List<MediaItem>,
        startIndex: Int = 0,
        startPositionMs: Long = 0L,
        shouldAutoPlay: Boolean = true
    ) {
        val safeStartIndex = startIndex.coerceIn(0, mediaItems.lastIndex.coerceAtLeast(0))
        val safeStartPositionMs = startPositionMs.coerceAtLeast(0L)
        basePlayer.stop()
        basePlayer.clearMediaItems()
        if (mediaItems.size == 1) {
            basePlayer.setMediaItem(mediaItems.first(), safeStartPositionMs)
        } else {
            basePlayer.setMediaItems(mediaItems, safeStartIndex, safeStartPositionMs)
        }
        pendingInitialSeek = mediaItems.getOrNull(safeStartIndex)
            ?.mediaId
            ?.takeIf { safeStartPositionMs > 0L }
            ?.let { mediaId ->
                PendingInitialSeek(
                    mediaId = mediaId,
                    index = safeStartIndex,
                    positionMs = safeStartPositionMs
                )
            }
        basePlayer.prepare()
        if (shouldAutoPlay) {
            requestPlaybackStart()
        } else {
            basePlayer.pause()
        }
    }

    private fun showPlaybackError(message: UiText, title: String? = null) {
        showPlaybackError(
            message = message,
            title = title,
            preserveTitle = false
        )
    }

    private fun showPlaybackError(
        message: UiText,
        title: String? = null,
        preserveTitle: Boolean
    ) {
        stopPlaybackProgressSync()
        persistCurrentPlaybackProgress(force = true)
        currentMovieSession = null
        currentSeriesSession = null
        currentSignedPlayback = null
        lastSyncedPlaybackSnapshots.clear()
        savedApiProgressSeconds.clear()
        progressWriteGuard.clear()
        watchedEpisodeIds.clear()
        lastSyncedActiveEpisode = null
        pendingInitialSeek = null
        basePlayer.stop()
        basePlayer.clearMediaItems()
        _uiState.value = PlayerUiState(
            title = title ?: if (preserveTitle) _uiState.value.title else null,
            isLoading = false,
            errorMessage = message
        )
    }

    private fun recoverCurrentPlayback(
        mediaId: String,
        resumePositionMs: Long,
        autoTriggered: Boolean
    ) {
        recoveryJob?.cancel()
        recoveryJob = viewModelScope.launch {
            _uiState.update { currentState ->
                currentState.copy(
                    isLoading = true,
                    errorMessage = if (autoTriggered) UiText.key("player.refreshing_link") else null
                )
            }

            val source = signedLinkSourceForMediaId(mediaId)
            if (source == null) {
                showPlaybackError(UiText.key("player.error.refresh_failed"), preserveTitle = true)
                return@launch
            }

            val signedLink = contentRepository.createSignedLink(
                sourceTarget = source.sourceTarget,
                sourceId = source.sourceId,
                quality = effectivePlaybackQualityForSelection(
                    selectedQuality = _uiState.value.selectedPlaybackQuality,
                    mediaId = mediaId
                )
            ).getOrElse {
                showPlaybackError(
                    message = UiText.key("player.error.new_link_failed"),
                    preserveTitle = true
                )
                return@launch
            }

            val mediaItem = MediaItem.Builder()
                .setMediaId(mediaId)
                .setUri(signedLink.url)
                .build()

            val currentIndex = basePlayer.currentMediaItemIndex.coerceAtLeast(0)
            currentSignedPlayback = currentSignedPlayback
                ?.withUpdatedSignature(mediaId, signedLink.signature)
                ?: SignedPlaybackSession(mapOf(mediaId to signedLink.signature))

            basePlayer.stop()
            if (basePlayer.mediaItemCount <= 1 || currentIndex >= basePlayer.mediaItemCount) {
                basePlayer.clearMediaItems()
                basePlayer.setMediaItem(mediaItem)
                basePlayer.prepare()
                basePlayer.seekTo(resumePositionMs)
            } else {
                basePlayer.replaceMediaItem(currentIndex, mediaItem)
                basePlayer.prepare()
                basePlayer.seekTo(currentIndex, resumePositionMs)
            }
            requestPlaybackStart()
        }
    }

    private fun canResumeVisiblePlayback(): Boolean {
        return basePlayer.mediaItemCount > 0 &&
            basePlayer.playbackState != Player.STATE_IDLE
    }

    private fun requestPlaybackStart() {
        if (playerScreenVisibilityController.shouldPlayImmediately(requestedAutoPlay = true)) {
            basePlayer.play()
        } else {
            basePlayer.pause()
        }
    }

    private fun pauseAndPersistForHiddenScreen() {
        stopPlaybackProgressSync()
        basePlayer.pause()
        persistCurrentPlaybackProgress(force = true)
    }

    private fun syncCurrentSeriesEpisode() {
        val session = currentSeriesSession ?: return
        val currentEpisode = currentSeriesEpisode(session) ?: return
        updateSelectedEpisode(session.seriesId, currentEpisode)
        val previousEpisode = SeriesSelectionResolver.findAdjacentPlayableEpisode(
            series = session.series,
            currentEpisodeId = currentEpisode.id,
            offset = -1
        )
        val nextEpisode = SeriesSelectionResolver.findAdjacentPlayableEpisode(
            series = session.series,
            currentEpisodeId = currentEpisode.id,
            offset = 1
        )
        val availablePlaybackQualities = normalizeAvailablePlaybackQualities(currentEpisode.availableQualities)
        val selectedPlaybackQuality = resolvePlaybackQualitySelection(
            selectedQuality = _uiState.value.selectedPlaybackQuality,
            availableManualQualities = supportedManualPlaybackQualities(availablePlaybackQualities)
        )

        _uiState.update {
            it.copy(
                title = seriesEpisodeTitle(currentEpisode),
                canGoPrevious = previousEpisode != null,
                canGoNext = nextEpisode != null,
                currentEpisode = currentEpisode,
                previousEpisodeTarget = previousEpisode?.toNavigationTarget(session.seriesId),
                nextEpisodeTarget = nextEpisode?.toNavigationTarget(session.seriesId),
                selectedPlaybackQuality = selectedPlaybackQuality,
                availablePlaybackQualities = availablePlaybackQualities,
                isLoading = false,
                errorMessage = null
            )
        }

        viewModelScope.launch {
            if (nextEpisode != null) {
                _uiState.update {
                    it.copy(
                        nextContent = NextContentState.Episode(
                            episodeId = nextEpisode.id,
                            season = nextEpisode.season,
                            episode = nextEpisode.episode,
                            title = seriesEpisodeTitle(nextEpisode),
                            description = nextEpisode.description ?: "",
                            posterUrl = session.series.posterUrl,
                            isNewSeason = nextEpisode.season != currentEpisode.season
                        )
                    )
                }
            } else {
                val recommendationsResult = contentRepository.getRecommendations(
                    sourceType = "series",
                    sourceId = session.seriesId,
                    recommendationType = "similar",
                    page = 1,
                    itemsPerPage = RECOMMENDATIONS_REQUEST_PAGE_SIZE
                )
                recommendationsResult.getOrNull()?.items?.firstOrNull()?.let { recommendedItem ->
                    _uiState.update {
                        it.copy(
                            nextContent = NextContentState.RecommendedSeries(
                                seriesId = recommendedItem.id,
                                title = recommendedItem.title,
                                description = recommendedItem.description,
                                posterUrl = recommendedItem.posterUrl
                            )
                        )
                    }
                }
            }
        }
    }

    private fun currentSeriesEpisode(session: SeriesPlaybackSession): SeriesEpisodeView? {
        val currentMediaId = basePlayer.currentMediaItem?.mediaId
        val episodeIdFromMedia = currentMediaId
            ?.takeIf { it.startsWith("episode:") }
            ?.substringAfter(':')
            ?.toIntOrNull()
        if (episodeIdFromMedia != null) {
            session.episodes.firstOrNull { it.id == episodeIdFromMedia }?.let { return it }
        }

        val currentIndex = basePlayer.currentMediaItemIndex
        return session.episodes.getOrNull(currentIndex)
    }

    private fun firstAvailableEpisode(
        series: SeriesView,
        preferredSeasonKey: String?
    ): SeriesEpisodeView? {
        preferredSeasonKey
            ?.let { SeriesSelectionResolver.episodesForSeason(series, it).firstOrNull(SeriesEpisodeView::available) }
            ?.let { return it }
        return SeriesSelectionResolver.sortedEpisodes(series).firstOrNull(SeriesEpisodeView::available)
    }

    private fun loadMovieRecommendations(movieId: Int) {
        viewModelScope.launch {
            val mergedRecommendations = fetchMovieRecommendations(movieId)
            val activeRequest = currentRequest
            if (activeRequest?.movieId != movieId || activeRequest.seriesId > 0) return@launch

            _uiState.update { currentState ->
                currentState.copy(
                    nextContent = mergedRecommendations
                        .takeIf { it.isNotEmpty() }
                        ?.let(NextContentState::MovieRecommendations)
                )
            }
        }
    }

    private suspend fun fetchMovieRecommendations(movieId: Int): List<PlayerRecommendationItem> {
        val mergedItems = linkedMapOf<String, PlayerRecommendationItem>()

        contentRepository.getRecommendations(
            sourceType = "movie",
            sourceId = movieId,
            recommendationType = RECOMMENDATION_TYPE_COLLECTION,
            page = 1,
            itemsPerPage = RECOMMENDATIONS_REQUEST_PAGE_SIZE
        ).getOrNull()?.items.orEmpty().forEach { item ->
            mergedItems[item.mergeKey()] = item.toPlayerRecommendationItem(isCollection = true)
        }

        contentRepository.getRecommendations(
            sourceType = "movie",
            sourceId = movieId,
            recommendationType = RECOMMENDATION_TYPE_SIMILAR,
            page = 1,
            itemsPerPage = RECOMMENDATIONS_REQUEST_PAGE_SIZE
        ).getOrNull()?.items.orEmpty().forEach { item ->
            mergedItems.putIfAbsent(
                item.mergeKey(),
                item.toPlayerRecommendationItem(isCollection = false)
            )
        }

        return mergedItems.values.take(MAX_MOVIE_RECOMMENDATIONS)
    }

    private fun applyPendingInitialSeekIfNeeded() {
        val pendingSeek = pendingInitialSeek ?: return
        val currentMediaId = basePlayer.currentMediaItem?.mediaId
        if (currentMediaId != pendingSeek.mediaId) return

        pendingInitialSeek = null
        val currentPositionMs = basePlayer.currentPosition.coerceAtLeast(0L)
        if (!shouldReapplyInitialSeek(
                targetPositionMs = pendingSeek.positionMs,
                actualPositionMs = currentPositionMs
            )
        ) {
            return
        }

        if (basePlayer.mediaItemCount <= 1) {
            basePlayer.seekTo(pendingSeek.positionMs)
        } else {
            basePlayer.seekTo(pendingSeek.index, pendingSeek.positionMs)
        }
    }

    private fun updateSelectedEpisode(seriesId: Int, episode: SeriesEpisodeView) {
        val seasonKey = episode.season.toString()
        seasonSelectionStore.setSelectedSeason(seriesId, seasonKey)
        seasonSelectionStore.setSelectedEpisodeId(seriesId, seasonKey, episode.id)
        syncActiveEpisode(seriesId, episode)
    }

    private fun syncActiveEpisode(seriesId: Int, episode: SeriesEpisodeView) {
        val selection = ActiveEpisodeSelection(seriesId = seriesId, episodeId = episode.id)
        if (lastSyncedActiveEpisode == selection) return
        lastSyncedActiveEpisode = selection

        viewModelScope.launch {
            contentRepository.setActiveEpisode(seriesId, episode.id).onFailure {
                if (lastSyncedActiveEpisode == selection) {
                    lastSyncedActiveEpisode = null
                }
            }
        }
    }

    private fun startPlaybackProgressSync() {
        if (playbackProgressSyncJob?.isActive == true) return

        playbackProgressSyncJob = viewModelScope.launch {
            while (isActive) {
                delay(PLAYBACK_PROGRESS_SYNC_INTERVAL_MS)
                persistCurrentPlaybackProgress()
            }
        }
    }

    private fun stopPlaybackProgressSync() {
        playbackProgressSyncJob?.cancel()
        playbackProgressSyncJob = null
    }

    private fun persistCurrentPlaybackProgress(force: Boolean = false) {
        val mediaId = basePlayer.currentMediaItem?.mediaId?.takeIf { it.isNotBlank() } ?: return
        val target = playbackProgressTargetForMediaId(mediaId) ?: return
        val snapshot = currentPlaybackProgressSnapshot() ?: return

        // Restart od poczatku nie moze skasowac postepu zapisanego w API,
        // ale oznaczenie "obejrzane" jest niezalezne od pozycji.
        val shouldWriteProgress = progressWriteGuard.allowsWrite(
            mediaId = mediaId,
            positionSeconds = snapshot.timeSeconds
        )

        if (!shouldWriteProgress) {
            viewModelScope.launch {
                maybeMarkEpisodeAsWatched(target, snapshot)
            }
            return
        }

        if (!force && lastSyncedPlaybackSnapshots[mediaId] == snapshot) return
        lastSyncedPlaybackSnapshots[mediaId] = snapshot

        viewModelScope.launch {
            maybeMarkEpisodeAsWatched(target, snapshot)

            val result = when (target) {
                is PlaybackProgressTarget.Movie -> contentRepository.updateMoviePlaybackProgress(
                    id = target.movieId,
                    timeSeconds = snapshot.timeSeconds,
                    durationSeconds = snapshot.durationSeconds
                )

                is PlaybackProgressTarget.Episode -> contentRepository.updateEpisodePlaybackProgress(
                    seriesId = target.seriesId,
                    episodeId = target.episodeId,
                    timeSeconds = snapshot.timeSeconds,
                    durationSeconds = snapshot.durationSeconds
                )
            }

            result.onFailure {
                if (lastSyncedPlaybackSnapshots[mediaId] == snapshot) {
                    lastSyncedPlaybackSnapshots.remove(mediaId)
                }
            }

            result.onSuccess {
                savedApiProgressSeconds[mediaId] = snapshot.timeSeconds
            }
        }
    }

    private fun maybeMarkEpisodeAsWatched(
        target: PlaybackProgressTarget,
        snapshot: PlaybackProgressSnapshot
    ) {
        if (target !is PlaybackProgressTarget.Episode) return
        if (!shouldMarkEpisodeAsWatched(snapshot.timeSeconds, snapshot.durationSeconds)) return
        if (!watchedEpisodeIds.add(target.episodeId)) return

        viewModelScope.launch {
            contentRepository.markEpisodeAsWatched(target.seriesId, target.episodeId).onFailure {
                watchedEpisodeIds.remove(target.episodeId)
            }
        }
    }

    private fun currentPlaybackProgressSnapshot(): PlaybackProgressSnapshot? {
        val rawTimeSeconds = (basePlayer.currentPosition.coerceAtLeast(0L) / 1000L).toInt()
        val rawDurationMs = basePlayer.duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: 0L
        val durationSeconds = (rawDurationMs / 1000L).toInt()
        val timeSeconds = if (durationSeconds > 0) {
            rawTimeSeconds.coerceAtMost(durationSeconds)
        } else {
            rawTimeSeconds
        }

        if (timeSeconds <= 0 && durationSeconds <= 0) return null

        return PlaybackProgressSnapshot(
            timeSeconds = timeSeconds,
            durationSeconds = durationSeconds
        )
    }

    private fun movieMediaId(movieId: Int): String = "movie:$movieId"

    private fun episodeMediaId(episodeId: Int): String = "episode:$episodeId"

    private fun playbackProgressTargetForMediaId(mediaId: String): PlaybackProgressTarget? {
        return when {
            mediaId.startsWith("movie:") -> mediaId.substringAfter(':').toIntOrNull()?.let { movieId ->
                PlaybackProgressTarget.Movie(movieId)
            }

            mediaId.startsWith("episode:") -> {
                val seriesId = currentSeriesSession?.seriesId ?: return null
                mediaId.substringAfter(':').toIntOrNull()?.let { episodeId ->
                    PlaybackProgressTarget.Episode(
                        seriesId = seriesId,
                        episodeId = episodeId
                    )
                }
            }

            else -> null
        }
    }

    private fun signedLinkSourceForMediaId(mediaId: String): SignedLinkSource? {
        return when {
            mediaId.startsWith("movie:") -> mediaId.substringAfter(':').toIntOrNull()?.let { sourceId ->
                SignedLinkSource(
                    sourceTarget = SignedLinkSourceTarget.MOVIE,
                    sourceId = sourceId
                )
            }

            mediaId.startsWith("episode:") -> mediaId.substringAfter(':').toIntOrNull()?.let { sourceId ->
                SignedLinkSource(
                    sourceTarget = SignedLinkSourceTarget.SERIES,
                    sourceId = sourceId
                )
            }

            else -> null
        }
    }

    private fun seriesEpisodeTitle(episode: SeriesEpisodeView): String =
        "S${episode.season}:E${episode.episode} ${episode.title}".trim()

    private fun SeriesEpisodeView.toNavigationTarget(seriesId: Int) = EpisodeNavigationTarget(
        seriesId = seriesId,
        season = season,
        episodeId = id
    )

    private fun RecommendationItemView.toPlayerRecommendationItem(
        isCollection: Boolean
    ) = PlayerRecommendationItem(
        target = RecommendationNavigationTarget(
            contentType = contentType,
            id = id
        ),
        title = title,
        description = description,
        posterUrl = posterUrl,
        isCollection = isCollection
    )

    private fun RecommendationItemView.mergeKey(): String = "$contentType:$id"

    private fun currentAvailableManualPlaybackQualities(): List<String> {
        currentMovieSession?.let { session ->
            return supportedManualPlaybackQualities(session.availablePlaybackQualities)
        }

        val currentEpisode = currentSeriesSession
            ?.let(::currentSeriesEpisode)
            ?: return emptyList()
        return supportedManualPlaybackQualities(currentEpisode.availableQualities)
    }

    private fun availableManualPlaybackQualitiesForMediaId(mediaId: String): List<String> {
        return when {
            mediaId.startsWith("movie:") -> supportedManualPlaybackQualities(
                currentMovieSession?.availablePlaybackQualities.orEmpty()
            )
            mediaId.startsWith("episode:") -> {
                val episodeId = mediaId.substringAfter(':').toIntOrNull() ?: return emptyList()
                val episode = currentSeriesSession?.episodes?.firstOrNull { it.id == episodeId } ?: return emptyList()
                supportedManualPlaybackQualities(episode.availableQualities)
            }

            else -> emptyList()
        }
    }

    private fun effectivePlaybackQualityForSelection(
        selectedQuality: String,
        mediaId: String
    ): String {
        return resolvePlaybackQualitySelection(
            selectedQuality = selectedQuality,
            availableManualQualities = availableManualPlaybackQualitiesForMediaId(mediaId)
        )
    }

    private suspend fun rebuildMoviePlaybackForQuality(
        quality: String,
        resumePositionMs: Long
    ): Result<Unit> {
        val session = currentMovieSession ?: return Result.failure(IllegalStateException("Missing movie session"))
        val mediaId = movieMediaId(session.movieId)
        val signedLink = contentRepository.createSignedLink(
            sourceTarget = SignedLinkSourceTarget.MOVIE,
            sourceId = session.movieId,
            quality = effectivePlaybackQualityForSelection(
                selectedQuality = quality,
                mediaId = mediaId
            )
        ).getOrElse { return Result.failure(it) }

        currentSignedPlayback = SignedPlaybackSession(
            signaturesByMediaId = mapOf(mediaId to signedLink.signature)
        )
        prepareAndPlay(
            mediaItems = listOf(
                MediaItem.Builder()
                    .setMediaId(mediaId)
                    .setUri(signedLink.url)
                    .build()
            ),
            startPositionMs = resumePositionMs,
            shouldAutoPlay = false
        )
        _uiState.update { currentState ->
            currentState.copy(
                title = session.title,
                selectedPlaybackQuality = quality,
                availablePlaybackQualities = session.availablePlaybackQualities,
                errorMessage = null
            )
        }
        return Result.success(Unit)
    }

    private suspend fun rebuildSeriesPlaybackForQuality(
        quality: String,
        currentMediaId: String?,
        currentMediaIndex: Int,
        resumePositionMs: Long
    ): Result<Unit> {
        val session = currentSeriesSession ?: return Result.failure(IllegalStateException("Missing series session"))
        val signedEpisodes = mutableListOf<SignedEpisodePlayback>()
        for (episode in session.episodes) {
            val mediaId = episodeMediaId(episode.id)
            val signedLink = contentRepository.createSignedLink(
                sourceTarget = SignedLinkSourceTarget.SERIES,
                sourceId = episode.id,
                quality = effectivePlaybackQualityForSelection(
                    selectedQuality = quality,
                    mediaId = mediaId
                )
            ).getOrElse { return Result.failure(it) }

            signedEpisodes += SignedEpisodePlayback(
                mediaId = mediaId,
                url = signedLink.url,
                signature = signedLink.signature,
                resumePositionMs = episode.playbackProgress.toResumePositionMs()
            )
        }

        val autoPlayNextEpisodeEnabled = playbackSettingsStore.isAutoPlayNextEpisodeEnabled()
        val startIndex = signedEpisodes.indexOfFirst { it.mediaId == currentMediaId }
            .takeIf { it >= 0 }
            ?: currentMediaIndex.coerceIn(0, signedEpisodes.lastIndex.coerceAtLeast(0))

        val mediaItems = signedEpisodes.map { episode ->
            MediaItem.Builder()
                .setMediaId(episode.mediaId)
                .setUri(episode.url)
                .build()
        }
        val currentMediaItem = mediaItems.getOrNull(startIndex)

        currentSignedPlayback = SignedPlaybackSession(
            signaturesByMediaId = signedEpisodes.associate { episode ->
                episode.mediaId to episode.signature
            }
        )

        prepareAndPlay(
            mediaItems = if (autoPlayNextEpisodeEnabled) {
                mediaItems
            } else {
                listOfNotNull(currentMediaItem)
            },
            startIndex = if (autoPlayNextEpisodeEnabled) startIndex else 0,
            startPositionMs = resumePositionMs,
            shouldAutoPlay = false
        )

        val currentEpisode = session.episodes.getOrNull(startIndex)
        _uiState.update { currentState ->
            currentState.copy(
                title = currentEpisode?.let(::seriesEpisodeTitle) ?: currentState.title,
                currentEpisode = currentEpisode ?: currentState.currentEpisode,
                selectedPlaybackQuality = quality,
                availablePlaybackQualities = currentEpisode
                    ?.let { normalizeAvailablePlaybackQualities(it.availableQualities) }
                    ?: currentState.availablePlaybackQualities,
                errorMessage = null
            )
        }
        return Result.success(Unit)
    }

    private data class PlaybackRequest(
        val movieId: Int,
        val seriesId: Int,
        val season: Int,
        val episodeId: Int,
        val startFromBeginning: Boolean = false
    )

    private data class MoviePlaybackSession(
        val movieId: Int,
        val title: String?,
        val availablePlaybackQualities: List<String>
    )

    private data class SeriesPlaybackSession(
        val seriesId: Int,
        val episodes: List<SeriesEpisodeView>,
        val series: SeriesView
    )

    private data class SignedPlaybackSession(
        val signaturesByMediaId: Map<String, String>
    ) {
        fun withUpdatedSignature(mediaId: String, signature: String): SignedPlaybackSession =
            copy(signaturesByMediaId = signaturesByMediaId + (mediaId to signature))
    }

    private data class SignedEpisodePlayback(
        val mediaId: String,
        val url: String,
        val signature: String,
        val resumePositionMs: Long
    )

    private data class SignedLinkSource(
        val sourceTarget: SignedLinkSourceTarget,
        val sourceId: Int
    )

    private data class ActiveEpisodeSelection(
        val seriesId: Int,
        val episodeId: Int
    )

    private data class PendingInitialSeek(
        val mediaId: String,
        val index: Int,
        val positionMs: Long
    )

    private sealed interface PlaybackProgressTarget {
        data class Movie(val movieId: Int) : PlaybackProgressTarget
        data class Episode(val seriesId: Int, val episodeId: Int) : PlaybackProgressTarget
    }

    private data class PlaybackProgressSnapshot(
        val timeSeconds: Int,
        val durationSeconds: Int
    )

    private companion object {
        private const val MAX_AUTO_REFRESH_ATTEMPTS = 1
        private const val PRELOAD_EPISODES_COUNT = 3
        private const val PLAYBACK_PROGRESS_SYNC_INTERVAL_MS = 5_000L
        private const val MAX_MOVIE_RECOMMENDATIONS = 6
        private const val RECOMMENDATIONS_REQUEST_PAGE_SIZE = 10
        private const val RECOMMENDATION_TYPE_COLLECTION = "sequel"
        private const val RECOMMENDATION_TYPE_SIMILAR = "similar"
    }
}

sealed interface NextContentState {
    data class Episode(
        val episodeId: Int,
        val season: Int,
        val episode: Int,
        val title: String,
        val description: String,
        val posterUrl: String?,
        val isNewSeason: Boolean
    ) : NextContentState

    data class RecommendedSeries(
        val seriesId: Int,
        val title: String,
        val description: String,
        val posterUrl: String?
    ) : NextContentState

    data class MovieRecommendations(
        val items: List<PlayerRecommendationItem>
    ) : NextContentState
}

data class PlayerUiState(
    val title: String? = null,
    val canGoPrevious: Boolean = false,
    val canGoNext: Boolean = false,
    val currentEpisode: SeriesEpisodeView? = null,
    val previousEpisodeTarget: EpisodeNavigationTarget? = null,
    val nextEpisodeTarget: EpisodeNavigationTarget? = null,
    val nextContent: NextContentState? = null,
    val selectedPlaybackQuality: String = PLAYBACK_QUALITY_AUTO,
    val availablePlaybackQualities: List<String> = emptyList(),
    val isEnded: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: UiText? = null
)

data class EpisodeNavigationTarget(
    val seriesId: Int,
    val season: Int,
    val episodeId: Int
)

data class RecommendationNavigationTarget(
    val contentType: String,
    val id: Int
)

data class PlayerRecommendationItem(
    val target: RecommendationNavigationTarget,
    val title: String,
    val description: String,
    val posterUrl: String?,
    val isCollection: Boolean
)
