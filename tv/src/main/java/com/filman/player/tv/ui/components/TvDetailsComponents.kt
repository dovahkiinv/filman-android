package com.filman.player.tv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil3.compose.AsyncImage

fun decodeHtml(text: String): String {
    return text.replace("&quot;", "\"")
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&nbsp;", " ")
        .replace("&#039;", "'")
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvExpandableDescription(
    text: String,
    collapsedMaxLength: Int = 150
) {
    var isExpanded by remember { mutableStateOf(false) }
    val collapsedText = remember(text, collapsedMaxLength) {
        if (text.length <= collapsedMaxLength) {
            text
        } else {
            text.take(collapsedMaxLength).trimEnd() + "..."
        }
    }
    val isExpandable = text.length > collapsedMaxLength

    Column(modifier = Modifier.clickable { isExpanded = !isExpanded }) {
        Text(
            text = if (isExpanded || !isExpandable) text else collapsedText,
            style = MaterialTheme.typography.bodyMedium,
            color = Color.LightGray,
            overflow = TextOverflow.Ellipsis
        )
        if (isExpandable) {
            Text(
                text = if (isExpanded) "pokaz mniej" else "pokaz wiecej",
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                color = Color.Gray,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

@Composable
fun TvDetailsImdbBadge(rate: String) {
    Row(
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
    ) {
        androidx.tv.material3.Surface(
            modifier = Modifier.zIndex(1f),
            colors = androidx.tv.material3.SurfaceDefaults.colors(containerColor = Color(0xFFF3C317)),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(6.dp)
        ) {
            Text(
                text = "IMDb",
                color = Color.Black,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                style = MaterialTheme.typography.labelMedium
            )
        }

        androidx.tv.material3.Surface(
            modifier = Modifier.offset(x = (-6).dp),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(
                topStart = 2.dp,
                bottomStart = 2.dp,
                topEnd = 6.dp,
                bottomEnd = 6.dp
            ),
            colors = androidx.tv.material3.SurfaceDefaults.colors(containerColor = Color.Transparent),
            border = androidx.tv.material3.Border(androidx.compose.foundation.BorderStroke(0.6.dp, Color.White))
        ) {
            Text(
                text = rate,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(start = 18.dp, end = 12.dp, top = 5.dp, bottom = 5.dp)
            )
        }
    }
}

@Composable
fun TvDetailsMetadataRow(
    year: Int,
    rate: Double,
    imdbRate: String? = null,
    quality: String? = null,
    version: String? = null,
    trailingContent: @Composable RowScope.() -> Unit = {}
) {
    val resolvedImdbRate = imdbRate?.trim()?.takeIf { it.isNotEmpty() }
    val resolvedQuality = quality?.trim()?.takeIf { it.isNotEmpty() }
    val resolvedVersion = version?.trim()?.takeIf { it.isNotEmpty() }

    Row(
        modifier = Modifier
            .padding(vertical = 20.dp)
            .horizontalScroll(rememberScrollState()),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
    ) {
        var hasPreviousBadge = false

        if (resolvedQuality != null) {
            TvDetailsValueBadge(text = resolvedQuality)
            hasPreviousBadge = true
        }
        if (resolvedVersion != null) {
            if (hasPreviousBadge) {
                Spacer(modifier = Modifier.width(8.dp))
            }
            TvDetailsValueBadge(text = resolvedVersion)
            hasPreviousBadge = true
        }

        if (hasPreviousBadge) {
            Spacer(modifier = Modifier.width(8.dp))
        }

        androidx.tv.material3.Surface(
            colors = androidx.tv.material3.SurfaceDefaults.colors(containerColor = Color.DarkGray.copy(alpha = 0.5f)),
            shape = RoundedCornerShape(6.dp)
        ) {
            Text(
                text = year.toString(),
                color = Color.White,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
        }

        if (resolvedImdbRate != null) {
            Spacer(modifier = Modifier.width(8.dp))
            TvDetailsImdbBadge(rate = resolvedImdbRate)
        }

        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = "\u2605 $rate",
            color = Color.White,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.labelMedium
        )
        trailingContent()
    }
}

@Composable
private fun TvDetailsValueBadge(text: String) {
    androidx.tv.material3.Surface(
        colors = androidx.tv.material3.SurfaceDefaults.colors(containerColor = Color.DarkGray.copy(alpha = 0.5f)),
        shape = RoundedCornerShape(6.dp)
    ) {
        Text(
            text = text,
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelMedium
        )
    }
}

@Composable
fun TvDetailsPoster(
    posterUrl: String?,
    fallbackUrl: String?,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF343434),
                        Color(0xFF141414)
                    )
                )
            )
    ) {
        AsyncImage(
            model = posterUrl ?: fallbackUrl,
            contentDescription = contentDescription,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.18f)
                        )
                    )
                )
        )
    }
}
