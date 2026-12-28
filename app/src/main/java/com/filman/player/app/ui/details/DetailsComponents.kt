package com.filman.player.app.ui.details

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import com.filman.player.core.data.api.model.content.RecommendationItemView
import com.filman.player.core.i18n.resolveUiText
import com.filman.player.core.i18n.t
import com.filman.player.core.presentation.details.DetailsRecommendationListItem
import com.filman.player.core.presentation.details.DetailsRecommendationsState

@Composable
fun DetailsScreenScaffold(
    onBackClick: () -> Unit,
    onSearchClick: () -> Unit,
    content: @Composable (PaddingValues) -> Unit
) {
    Scaffold(
        topBar = {
            DetailsTopBar(
                onBackClick = onBackClick,
                onSearchClick = onSearchClick
            )
        },
        containerColor = Color.Black,
        content = content
    )
}

@Composable
fun DetailsLoadingState() {
    Box(modifier = Modifier.fillMaxSize()) {
        CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
    }
}

@Composable
fun DetailsErrorState(message: String) {
    Box(modifier = Modifier.fillMaxSize()) {
        Text(
            text = message,
            color = Color.White,
            modifier = Modifier.align(Alignment.Center)
        )
    }
}

fun LazyListScope.detailsBannerItem(bannerUrl: String?) {
    item {
        DetailsBanner(bannerUrl = bannerUrl)
    }
}

@Composable
private fun DetailsBanner(bannerUrl: String?) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(250.dp)
    ) {
        AsyncImage(
            model = bannerUrl,
            contentDescription = null,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    compositingStrategy = CompositingStrategy.Offscreen
                }
                .drawWithCache {
                    val fadeMask = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Black,
                            0.38f to Color.Black,
                            0.62f to Color.Black.copy(alpha = 0.88f),
                            0.82f to Color.Black.copy(alpha = 0.46f),
                            0.94f to Color.Black.copy(alpha = 0.14f),
                            1.0f to Color.Transparent
                        )
                    )
                    onDrawWithContent {
                        drawContent()
                        drawRect(brush = fadeMask, blendMode = BlendMode.DstIn)
                    }
                },
            contentScale = ContentScale.Crop
        )
    }
}

fun LazyListScope.detailsBodyItem(content: @Composable () -> Unit) {
    item {
        Column(modifier = Modifier.padding(24.dp)) {
            content()
        }
    }
}

@Composable
fun DetailsTitleBlock(
    title: String,
    categoryNames: String
) {
    Text(
        text = title,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Black,
        color = Color.White
    )

    if (categoryNames.isNotBlank()) {
        Text(
            text = categoryNames,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

@Composable
fun DetailsMetadataRow(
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
            .padding(top = 8.dp)
            .horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically
    ) {
        var hasPreviousBadge = false

        if (resolvedQuality != null) {
            DetailsValueBadge(text = resolvedQuality)
            hasPreviousBadge = true
        }
        if (resolvedVersion != null) {
            if (hasPreviousBadge) {
                Spacer(modifier = Modifier.width(8.dp))
            }
            DetailsValueBadge(text = resolvedVersion)
            hasPreviousBadge = true
        }

        if (hasPreviousBadge) {
            Spacer(modifier = Modifier.width(8.dp))
        }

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

        if (resolvedImdbRate != null) {
            Spacer(modifier = Modifier.width(8.dp))
            DetailsImdbBadge(rate = resolvedImdbRate)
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
private fun DetailsImdbBadge(rate: String) {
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
private fun DetailsValueBadge(text: String) {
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
fun DetailsPrimaryButton(
    enabled: Boolean,
    text: String,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp),
        shape = RoundedCornerShape(2.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (enabled) Color.White else Color.DarkGray,
            contentColor = if (enabled) Color.Black else Color.Gray,
            disabledContainerColor = Color.DarkGray,
            disabledContentColor = Color.Gray
        )
    ) {
        Icon(
            imageVector = if (enabled) Icons.Default.PlayArrow else Icons.Default.Lock,
            contentDescription = null
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(text = text, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun DetailsSecondaryButton(
    text: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp),
        shape = RoundedCornerShape(2.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.7f)),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = Color.White,
            disabledContentColor = Color.Gray
        )
    ) {
        Icon(
            imageVector = Icons.Default.Replay,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(text = text, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun DetailsActionsRow(
    content: @Composable RowScope.() -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceAround,
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

@Composable
fun DetailsRecommendationsSection(
    recommendationsState: DetailsRecommendationsState,
    onItemClick: (RecommendationItemView) -> Unit
) {
    Text(
        text = t("details.recommendations.similar.title"),
        color = Color.White,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold
    )
    Spacer(modifier = Modifier.height(16.dp))
    DetailsRecommendationsContent(
        recommendationsState = recommendationsState,
        onItemClick = onItemClick
    )
}

@Composable
fun DetailsTabbedSection(
    tabs: List<String>,
    content: @Composable (selectedTabIndex: Int, selectedTabTitle: String) -> Unit
) {
    var selectedTabIndex by remember { mutableIntStateOf(0) }

    Column(modifier = Modifier.fillMaxWidth()) {
        TabRow(
            selectedTabIndex = selectedTabIndex,
            containerColor = Color.Black,
            contentColor = Color.White,
            indicator = { tabPositions ->
                TabRowDefaults.SecondaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTabIndex]),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        ) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTabIndex == index,
                    onClick = { selectedTabIndex = index },
                    text = {
                        Text(
                            text = title,
                            color = if (selectedTabIndex == index) Color.White else Color.Gray
                        )
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        content(selectedTabIndex, tabs[selectedTabIndex])
    }
}

@Composable
fun DetailsTabChips(
    options: List<String>,
    selectedOption: String,
    onOptionSelected: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { option ->
            val isSelected = option == selectedOption

            Surface(
                onClick = { onOptionSelected(option) },
                color = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else Color(0xFF161616),
                shape = RoundedCornerShape(999.dp)
            ) {
                Text(
                    text = option,
                    color = if (isSelected) Color.White else Color.LightGray,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }
    }
}

@Composable
fun DetailsRecommendationsContent(
    recommendationsState: DetailsRecommendationsState,
    onItemClick: (RecommendationItemView) -> Unit
) {
    val tabState = recommendationsState.mergedRecommendations()
    val errorMessage = tabState.errorMessage

    when {
        tabState.items.isNotEmpty() -> {
            DetailsRecommendationsGrid(
                items = tabState.items,
                onItemClick = onItemClick
            )
        }

        tabState.isLoading -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 180.dp)
            ) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            }
        }

        errorMessage != null && tabState.items.isEmpty() -> {
            DetailsRecommendationMessage(
                message = resolveUiText(errorMessage).orEmpty()
            )
        }

        else -> {
            DetailsRecommendationMessage(
                message = t("details.recommendations.similar.empty")
            )
        }
    }
}

@Composable
fun DetailsEmptyStateMessage(message: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 76.dp)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.Info,
            contentDescription = null,
            tint = Color.Gray,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = message,
            color = Color.LightGray,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun DetailsRecommendationMessage(message: String) {
    DetailsEmptyStateMessage(message = message)
}

@Composable
private fun DetailsRecommendationsGrid(
    items: List<DetailsRecommendationListItem>,
    onItemClick: (RecommendationItemView) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items.chunked(3).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                rowItems.forEach { recommendation ->
                    DetailsRecommendationCard(
                        recommendation = recommendation,
                        modifier = Modifier.weight(1f),
                        onClick = { onItemClick(recommendation.item) }
                    )
                }

                repeat(3 - rowItems.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun DetailsRecommendationCard(
    recommendation: DetailsRecommendationListItem,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val item = recommendation.item

    Column(
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.68f)
                .clip(RoundedCornerShape(10.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF3C3C3C),
                            Color(0xFF171717)
                        )
                    )
                )
        ) {
            AsyncImage(
                model = item.posterUrl,
                contentDescription = item.title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )

            Surface(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp),
                shape = RoundedCornerShape(999.dp),
                color = Color.Black.copy(alpha = 0.7f),
                contentColor = Color.White
            ) {
                Text(
                    text = if (item.contentType == "series") t("details.media_type.series") else t("details.media_type.movie"),
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }

            if (recommendation.isCollection) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp),
                    shape = RoundedCornerShape(6.dp),
                    color = Color.Black.copy(alpha = 0.78f),
                    contentColor = Color.White
                ) {
                    Text(
                        text = t("details.recommendations.collection_badge"),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        Text(
            text = item.title,
            color = Color.White,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 2,
            minLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp)
        )

        val metadata = buildList {
            if (item.year > 0) add(item.year.toString())
            if (item.rate > 0.0) add("\u2605 ${item.rate}")
        }.joinToString("  ")

        if (metadata.isNotBlank()) {
            Text(
                text = metadata,
                color = Color.Gray,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailsTopBar(
    onBackClick: () -> Unit,
    onSearchClick: () -> Unit
) {
    TopAppBar(
        title = {},
        navigationIcon = {
            IconButton(onClick = onBackClick) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = t("common.back"),
                    tint = Color.White
                )
            }
        },
        actions = {
            IconButton(onClick = onSearchClick) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = t("common.search"),
                    tint = Color.White
                )
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
        windowInsets = WindowInsets.statusBars
    )
}

@Composable
fun ActionIconButton(
    icon: ImageVector,
    label: String,
    iconColor: Color = Color.White,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconColor,
            modifier = Modifier.size(28.dp)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun ExpandableDescription(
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
                text = if (isExpanded) t("details.expand.less") else t("details.expand.more"),
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                color = Color.Gray,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

fun decodeHtml(text: String): String {
    return text.replace("&quot;", "\"")
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&nbsp;", " ")
        .replace("&#039;", "'")
}
