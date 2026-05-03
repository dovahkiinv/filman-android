package com.filman.player.core.presentation.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme as MobileMaterialTheme
import androidx.compose.material3.darkColorScheme as mobileDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme as TvMaterialTheme
import androidx.tv.material3.darkColorScheme as tvDarkColorScheme

private val MobileColorScheme = mobileDarkColorScheme(
    primary = FilmanPrimary,
    secondary = FilmanGrey,
    tertiary = FilmanGrey,
    background = Color.Black,
    surface = FilmanDarkGrey,
    onPrimary = FilmanWhite,
    onBackground = FilmanWhite,
    onSurface = FilmanWhite
)

@OptIn(ExperimentalTvMaterial3Api::class)
private val TvColorScheme = tvDarkColorScheme(
    primary = FilmanPrimary,
    secondary = FilmanGrey,
    tertiary = FilmanGrey,
    background = Color.Black,
    surface = FilmanDarkGrey,
    onPrimary = FilmanWhite,
    onBackground = FilmanWhite,
    onSurface = FilmanWhite
)

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun FilmanTheme(
    content: @Composable () -> Unit
) {
    MobileMaterialTheme(
        colorScheme = MobileColorScheme,
        typography = Typography
    ) {
        TvMaterialTheme(
            colorScheme = TvColorScheme
        ) {
            // Apply pure black background globally
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            ) {
                content()
            }
        }
    }
}
