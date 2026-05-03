package com.filman.player.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import com.filman.player.core.i18n.t

@Composable
fun HeroBanner(
    title: String,
    bannerUrl: String?,
    year: Int,
    rate: Double,
    imdbRate: String? = null,
    quality: String? = null,
    version: String? = null,
    isInWatchlist: Boolean,
    modifier: Modifier = Modifier,
    onPlayClick: () -> Unit,
    onMyListClick: () -> Unit,
    onClick: () -> Unit
) {
    val configuration = LocalConfiguration.current
    val outerShape = RoundedCornerShape(12.dp)
    val innerShape = RoundedCornerShape(10.dp)
    val bannerHeight = minOf(625.dp, configuration.screenHeightDp.dp * 0.7f)
    val horizontalPadding = 14.dp
    val titleStyle = MaterialTheme.typography.headlineSmall.copy(
        fontWeight = FontWeight.ExtraBold,
        fontSize = 24.sp
    )
    val myListInteractionSource = remember { MutableInteractionSource() }
    val isMyListPressed by myListInteractionSource.collectIsPressedAsState()
    val myListButtonColor by animateColorAsState(
        targetValue = if (isMyListPressed) Color(0xFFC9C9C9) else Color(0xFF3A3A3A),
        animationSpec = tween(durationMillis = 120),
        label = "myListButtonColor"
    )
    val myListContentColor by animateColorAsState(
        targetValue = if (isMyListPressed) Color.Black else Color.White,
        animationSpec = tween(durationMillis = 120),
        label = "myListContentColor"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .padding(horizontal = horizontalPadding)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(bannerHeight)
                    .clip(outerShape)
                    .clickable { onClick() }
            ) {
                // Graphic ring around the entire banner, including the button section.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            compositingStrategy = CompositingStrategy.Offscreen
                        }
                        .drawWithCache {
                            val inset = 2.dp.toPx()
                            val outerRadius = 12.dp.toPx()
                            val innerRadius = (outerRadius - inset).coerceAtLeast(0f)
                            val innerSize = Size(
                                width = (size.width - inset * 2f).coerceAtLeast(0f),
                                height = (size.height - inset * 2f).coerceAtLeast(0f)
                            )
                            onDrawWithContent {
                                drawContent()
                                drawRoundRect(
                                    color = Color.Transparent,
                                    topLeft = Offset(inset, inset),
                                    size = innerSize,
                                    cornerRadius = CornerRadius(innerRadius, innerRadius),
                                    blendMode = BlendMode.Clear
                                )
                            }
                        }
                ) {
                    AsyncImage(
                        model = bannerUrl,
                        contentDescription = null,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = 1.12f
                                scaleY = 1.12f
                            }
                            .blur(28.dp),
                        contentScale = ContentScale.Crop
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.14f))
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(2.dp)
                        .clip(innerShape)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                compositingStrategy = CompositingStrategy.Offscreen
                            }
                            .drawWithCache {
                                val fadeMask = Brush.verticalGradient(
                                    colorStops = arrayOf(
                                        0.0f to Color.Black,
                                        0.62f to Color.Black,
                                        0.8f to Color.Black.copy(alpha = 0.72f),
                                        1.0f to Color.Black.copy(alpha = 0.1f)
                                    )
                                )
                                onDrawWithContent {
                                    drawContent()
                                    drawRect(brush = fadeMask, blendMode = BlendMode.DstIn)
                                }
                            }
                    ) {
                        AsyncImage(
                            model = bannerUrl,
                            contentDescription = title,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.06f))
                        )
                    }

                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp)
                            .padding(bottom = 12.dp)
                    ) {
                        HeroMetadataRow(
                            year = year,
                            rate = rate,
                            imdbRate = imdbRate,
                            quality = quality,
                            version = version
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedBannerTitle(
                            title = title,
                            style = titleStyle
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Button(
                                onClick = onPlayClick,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(28.dp),
                                shape = RoundedCornerShape(4.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.White,
                                    contentColor = Color.Black
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    tint = Color.Black
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = t("details.play"),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }

                            Button(
                                onClick = onMyListClick,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(28.dp),
                                shape = RoundedCornerShape(4.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = myListButtonColor,
                                    contentColor = myListContentColor
                                ),
                                interactionSource = myListInteractionSource,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                            ) {
                                Icon(
                                    imageVector = if (isInWatchlist) Icons.Default.Check else Icons.Default.Add,
                                    contentDescription = null,
                                    tint = myListContentColor
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = t("details.watchlist"),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = myListContentColor
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroMetadataRow(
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
    val metadataTextStyle = MaterialTheme.typography.labelMedium

    Row(
        modifier = Modifier
            .horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            color = Color.DarkGray.copy(alpha = 0.5f),
            shape = RoundedCornerShape(6.dp)
        ) {
            Text(
                text = year.toString(),
                color = Color.White,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                style = metadataTextStyle,
                fontWeight = FontWeight.SemiBold
            )
        }

        if (resolvedQuality != null) {
            Spacer(modifier = Modifier.width(8.dp))
            HeroValueBadge(text = resolvedQuality)
        }
        if (resolvedVersion != null) {
            Spacer(modifier = Modifier.width(8.dp))
            HeroValueBadge(text = resolvedVersion)
        }
        if (resolvedImdbRate != null) {
            Spacer(modifier = Modifier.width(8.dp))
            HeroImdbBadge(rate = resolvedImdbRate)
        }

        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = "\u2605 $rate",
            color = Color.White,
            fontWeight = FontWeight.Bold,
            style = metadataTextStyle
        )
        trailingContent()
    }
}

@Composable
private fun HeroImdbBadge(rate: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            modifier = Modifier.zIndex(1f),
            color = Color(0xFFF3C317),
            shape = RoundedCornerShape(6.dp)
        ) {
            Text(
                text = "IMDb",
                color = Color.Black,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                style = MaterialTheme.typography.labelMedium
            )
        }

        Surface(
            modifier = Modifier.offset(x = (-6).dp),
            shape = RoundedCornerShape(
                topStart = 2.dp,
                bottomStart = 2.dp,
                topEnd = 6.dp,
                bottomEnd = 6.dp
            ),
            color = Color.Transparent,
            border = BorderStroke(0.6.dp, Color.White)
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
private fun HeroValueBadge(text: String) {
    Surface(
        color = Color.DarkGray.copy(alpha = 0.5f),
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
private fun OutlinedBannerTitle(
    title: String,
    style: TextStyle
) {
    Box {
        Text(
            text = title,
            style = style.copy(drawStyle = Stroke(width = 0.5f)),
            color = Color.Black,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = title,
            style = style,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
