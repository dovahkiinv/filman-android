package com.filman.player.tv.ui.components

import androidx.compose.ui.zIndex

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val PosterBadgeOverlap = 6.dp
private val PosterBadgeVerticalSpacing = 4.dp
private val PosterBadgeTextVerticalPadding = 2.dp
private val QualityBadgeStartPadding = 7.dp
private val QualityBadgeEndPadding = 8.dp
private val VersionBadgeSingleStartPadding = 7.dp
private val VersionBadgeConnectedStartPadding = 12.dp
private val VersionBadgeEndPadding = 8.dp

private val PosterBadgeShape = RoundedCornerShape(
    topStart = 0.dp,
    bottomStart = 0.dp,
    topEnd = 999.dp,
    bottomEnd = 999.dp
)

@Composable
fun TvPosterInfoBadge(
    quality: String?,
    version: String?,
    modifier: Modifier = Modifier
) {
    val resolvedQuality = quality?.trim()?.takeIf { it.isNotEmpty() }
    val resolvedVersion = version?.trim()?.takeIf { it.isNotEmpty() }

    if (resolvedQuality == null && resolvedVersion == null) {
        return
    }

    val badgeTextStyle = MaterialTheme.typography.labelSmall.copy(
        fontSize = MaterialTheme.typography.labelSmall.fontSize * 0.9f,
        lineHeight = MaterialTheme.typography.labelSmall.lineHeight * 0.9f
    )
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current

    BoxWithConstraints(modifier = modifier) {
        val qualityWidth = remember(resolvedQuality, badgeTextStyle, density) {
            resolvedQuality?.let {
                with(density) {
                    textMeasurer.measure(
                        text = AnnotatedString(it),
                        style = badgeTextStyle
                    ).size.width.toDp() + QualityBadgeStartPadding + QualityBadgeEndPadding
                }
            } ?: 0.dp
        }
        val versionWidth = remember(resolvedVersion, resolvedQuality, badgeTextStyle, density) {
            resolvedVersion?.let {
                with(density) {
                    textMeasurer.measure(
                        text = AnnotatedString(it),
                        style = badgeTextStyle
                    ).size.width.toDp() +
                        (if (resolvedQuality != null) {
                            VersionBadgeConnectedStartPadding
                        } else {
                            VersionBadgeSingleStartPadding
                        }) +
                        VersionBadgeEndPadding
                }
            } ?: 0.dp
        }
        val shouldStack = resolvedQuality != null &&
            resolvedVersion != null &&
            (qualityWidth + versionWidth - PosterBadgeOverlap) > maxWidth
        val badgeMaxWidth = maxWidth

        if (shouldStack) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(PosterBadgeVerticalSpacing)
            ) {
                QualityBadge(
                    text = resolvedQuality,
                    textStyle = badgeTextStyle,
                    badgeMaxWidth = badgeMaxWidth
                )
                VersionBadge(
                    text = resolvedVersion,
                    textStyle = badgeTextStyle,
                    isConnectedToQuality = false,
                    badgeMaxWidth = badgeMaxWidth
                )
            }
        } else {
            Row {
                if (resolvedQuality != null) {
                    QualityBadge(
                        text = resolvedQuality,
                        textStyle = badgeTextStyle,
                        badgeMaxWidth = badgeMaxWidth
                    )
                }
                if (resolvedVersion != null) {
                    VersionBadge(
                        text = resolvedVersion,
                        textStyle = badgeTextStyle,
                        isConnectedToQuality = resolvedQuality != null,
                        badgeMaxWidth = badgeMaxWidth,
                        modifier = if (resolvedQuality != null) {
                            Modifier.offset(x = -PosterBadgeOverlap)
                        } else {
                            Modifier
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun QualityBadge(
    text: String,
    textStyle: androidx.compose.ui.text.TextStyle,
    badgeMaxWidth: Dp,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .zIndex(1f)
            .widthIn(max = badgeMaxWidth),
        colors = androidx.tv.material3.SurfaceDefaults.colors(containerColor = Color.White, contentColor = Color.Black),
        shape = PosterBadgeShape,
        tonalElevation = 3.dp
    ) {
        Text(
            text = text,
            style = textStyle,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(
                start = QualityBadgeStartPadding,
                end = QualityBadgeEndPadding,
                top = PosterBadgeTextVerticalPadding,
                bottom = PosterBadgeTextVerticalPadding
            )
        )
    }
}

@Composable
private fun VersionBadge(
    text: String,
    textStyle: androidx.compose.ui.text.TextStyle,
    isConnectedToQuality: Boolean,
    badgeMaxWidth: Dp,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.widthIn(max = badgeMaxWidth),
        colors = androidx.tv.material3.SurfaceDefaults.colors(containerColor = MaterialTheme.colorScheme.primary, contentColor = Color.White),
        shape = PosterBadgeShape
    ) {
        Text(
            text = text,
            style = textStyle,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(
                start = if (isConnectedToQuality) {
                    VersionBadgeConnectedStartPadding
                } else {
                    VersionBadgeSingleStartPadding
                },
                end = VersionBadgeEndPadding,
                top = PosterBadgeTextVerticalPadding,
                bottom = PosterBadgeTextVerticalPadding
            )
        )
    }
}
