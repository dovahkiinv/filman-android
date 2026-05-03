package com.filman.player.core.presentation.player

const val PLAYBACK_QUALITY_AUTO = "auto"

private val supportedManualPlaybackVariants = listOf("1080p", "720p")

fun normalizeAvailablePlaybackQualities(values: List<String>): List<String> {
    return values.asSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()
        .toList()
}

fun playbackQualityOptions(availableQualities: List<String>): List<String> {
    val normalizedQualities = normalizeAvailablePlaybackQualities(availableQualities)
    if (normalizedQualities.isEmpty()) {
        return listOf(PLAYBACK_QUALITY_AUTO)
    }
    if (normalizedQualities.size == 1) {
        return normalizedQualities
    }

    val manualOptions = supportedManualPlaybackQualities(normalizedQualities)
    return if (manualOptions.isNotEmpty()) {
        buildList {
            add(PLAYBACK_QUALITY_AUTO)
            addAll(manualOptions)
        }
    } else {
        normalizedQualities
    }
}

fun supportedManualPlaybackQualities(values: List<String>): List<String> {
    return values.asSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .mapNotNull { candidate ->
            supportedManualPlaybackVariants.firstOrNull { it.equals(candidate, ignoreCase = true) }
        }
        .distinct()
        .toList()
}

fun resolvePlaybackQualitySelection(
    selectedQuality: String,
    availableManualQualities: List<String>
): String {
    val normalizedSelection = normalizePlaybackQualityValue(selectedQuality)
    if (normalizedSelection == PLAYBACK_QUALITY_AUTO) {
        return PLAYBACK_QUALITY_AUTO
    }

    return supportedManualPlaybackQualities(availableManualQualities)
        .firstOrNull { it.equals(normalizedSelection, ignoreCase = true) }
        ?: PLAYBACK_QUALITY_AUTO
}

fun normalizePlaybackQualityValue(value: String?): String {
    val normalized = value?.trim().orEmpty()
    if (normalized.isBlank()) {
        return PLAYBACK_QUALITY_AUTO
    }
    if (normalized.equals(PLAYBACK_QUALITY_AUTO, ignoreCase = true)) {
        return PLAYBACK_QUALITY_AUTO
    }

    return supportedManualPlaybackVariants
        .firstOrNull { it.equals(normalized, ignoreCase = true) }
        ?: normalized
}
