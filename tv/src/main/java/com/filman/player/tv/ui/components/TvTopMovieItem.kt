package com.filman.player.tv.ui.components

import com.filman.player.tv.ui.components.TvPosterInfoBadge

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil3.compose.AsyncImage

private val TopPosterInset = 50.dp
private val TopPosterWidth = 140.dp
private val TopItemWidth = TopPosterWidth + TopPosterInset
private val TopRankYOffset = (-8).dp

private val SingleDigitRankOffsets = mapOf(
    1 to 6.dp,
    2 to 10.dp,
    3 to 10.dp,
    4 to 8.dp,
    5 to 10.dp,
    6 to 10.dp,
    7 to 10.dp,
    8 to 10.dp,
    9 to 10.dp
)

private val RankTenFirstDigitOffset = (-4).dp
private val RankTenSecondDigitOffset = 30.dp

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvTopMovieItem(
    rank: Int,
    title: String,
    posterUrl: String?,
    quality: String? = null,
    version: String? = null,
    progressPercentage: Int? = null,
    modifier: Modifier = Modifier,
    cardModifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier.width(TopItemWidth)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 2.dp)
        ) {
            RankNumber(
                rank = rank,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .offset(y = TopRankYOffset)
            )

            Card(
                onClick = onClick,
                modifier = cardModifier
                    .width(TopPosterWidth)
                    .height(210.dp) // Proporcje plakatu 2:3 dla 140.dp
                    .align(Alignment.TopEnd),
                shape = CardDefaults.shape(RoundedCornerShape(8.dp))
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    AsyncImage(
                        model = posterUrl,
                        contentDescription = title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )

                    TvPosterInfoBadge(
                        quality = quality,
                        version = version,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .fillMaxWidth()
                            .padding(top = 8.dp, end = 8.dp)
                    )
                }
            }

            TvPlaybackProgressBar(
                progressPercentage = progressPercentage,
                modifier = Modifier
                    .width(TopPosterWidth)
                    .align(Alignment.BottomEnd)
                    .padding(horizontal = 6.dp, vertical = 6.dp)
                    .height(4.dp)
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 40.dp)
                .padding(start = TopPosterInset, top = 8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                maxLines = 2,
                minLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RankNumber(
    rank: Int,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier) {
        if (rank == 10) {
            RankDigit(
                text = "1",
                modifier = Modifier.offset(x = RankTenFirstDigitOffset)
            )
            RankDigit(
                text = "0",
                modifier = Modifier.offset(x = RankTenSecondDigitOffset)
            )
        } else {
            RankDigit(
                text = rank.toString(),
                modifier = Modifier.offset(x = SingleDigitRankOffsets[rank] ?: 0.dp)
            )
        }
    }
}

@Composable
private fun RankDigit(
    text: String,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val rankTextStyle = TextStyle(
        fontSize = 120.sp,
        lineHeight = 98.sp,
        fontWeight = FontWeight.Black
    )
    val outlineRadius = with(density) { 3f.toDp() }
    val outlineOffsets = remember(outlineRadius) {
        listOf(
            DpOffset(-outlineRadius, 0.dp),
            DpOffset(outlineRadius, 0.dp),
            DpOffset(0.dp, -outlineRadius),
            DpOffset(0.dp, outlineRadius),
            DpOffset(-outlineRadius, -outlineRadius),
            DpOffset(-outlineRadius, outlineRadius),
            DpOffset(outlineRadius, -outlineRadius),
            DpOffset(outlineRadius, outlineRadius)
        )
    }

    Box(modifier = modifier) {
        outlineOffsets.forEach { offset ->
            Text(
                text = text,
                style = rankTextStyle,
                color = Color.White,
                modifier = Modifier.offset(x = offset.x, y = offset.y)
            )
        }
        Text(
            text = text,
            style = rankTextStyle,
            color = Color.Black
        )
    }
}
