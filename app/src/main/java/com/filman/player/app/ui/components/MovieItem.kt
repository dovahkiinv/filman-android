package com.filman.player.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage

@Composable
fun MovieItem(
    title: String,
    posterUrl: String?,
    quality: String? = null,
    version: String? = null,
    progressPercentage: Int? = null,
    fillWidth: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val sizeModifier = if (fillWidth) {
        Modifier.fillMaxWidth()
    } else {
        Modifier.width(120.dp)
    }

    Column(
        modifier = modifier
            .then(sizeModifier)
            .clickable { onClick() }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f), // Proporcje plakatu 2:3
        ) {
            Card(
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(3.dp)
            ) {
                AsyncImage(
                    model = posterUrl,
                    contentDescription = title,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }

            PosterInfoBadge(
                quality = quality,
                version = version,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .padding(top = 8.dp, end = 8.dp)
            )

            PlaybackProgressBar(
                progressPercentage = progressPercentage,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp)
                    .height(4.dp)
            )
        }
        
        // Stała wysokość dla tekstu (ok. 2 linie tekstu labelMedium + padding)
        // Pozwala uniknąć "skakania" interfejsu przy różnych długościach tytułów
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 40.dp) // Rezerwujemy miejsce na ok. 2 linie
                .padding(top = 4.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White, // Jawnie ustawiony biały kolor tekstu
                maxLines = 2,
                minLines = 2, // Wymuszamy wysokość 2 linii
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
