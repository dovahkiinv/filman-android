package com.filman.player.core.presentation.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.size.Precision
import coil3.size.Size
import coil3.toBitmap
import com.filman.player.core.presentation.theme.FilmanDarkGrey
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

private const val SAMPLE_SIZE_PX = 64
private const val HUE_BUCKET_SIZE = 18f

@Composable
fun rememberBannerGradientStartColor(
    bannerUrl: String?,
    fallback: Color = FilmanDarkGrey
): Color {
    val context = LocalContext.current
    val imageLoader = remember(context) { SingletonImageLoader.get(context) }
    val initialColor = remember(bannerUrl, fallback) {
        BannerGradientColorExtractor.cachedColor(bannerUrl) ?: fallback
    }
    val extractedColor by produceState(initialColor, bannerUrl, imageLoader, context, fallback) {
        value = BannerGradientColorExtractor.extract(
            imageUrl = bannerUrl,
            context = context,
            imageLoader = imageLoader,
            fallback = initialColor
        )
    }

    return extractedColor
}

object BannerGradientColorExtractor {
    private val colorCache = ConcurrentHashMap<String, Color>()

    fun cachedColor(imageUrl: String?): Color? {
        if (imageUrl.isNullOrBlank()) return null
        return colorCache[imageUrl]
    }

    suspend fun extract(
        imageUrl: String?,
        context: Context,
        imageLoader: ImageLoader,
        fallback: Color = FilmanDarkGrey
    ): Color {
        if (imageUrl.isNullOrBlank()) return fallback
        colorCache[imageUrl]?.let { return it }

        val request = ImageRequest.Builder(context)
            .data(imageUrl)
            .size(Size(SAMPLE_SIZE_PX, SAMPLE_SIZE_PX))
            .precision(Precision.INEXACT)
            .allowHardware(false)
            .build()

        val result = imageLoader.execute(request) as? SuccessResult ?: return fallback
        return extract(
            bitmap = result.image.toBitmap(),
            cacheKey = imageUrl,
            fallback = fallback
        )
    }

    fun extract(
        bitmap: Bitmap,
        cacheKey: String? = null,
        fallback: Color = FilmanDarkGrey
    ): Color {
        val color = computeStartColor(bitmap, fallback)
        if (!cacheKey.isNullOrBlank()) {
            colorCache[cacheKey] = color
        }
        return color
    }

    private fun computeStartColor(
        bitmap: Bitmap,
        fallback: Color
    ): Color {
        if (bitmap.width <= 0 || bitmap.height <= 0) return fallback

        val startX = (bitmap.width * 0.08f).toInt().coerceIn(0, bitmap.width - 1)
        val endXExclusive = max(startX + 1, (bitmap.width * 0.92f).toInt().coerceAtMost(bitmap.width))
        val startY = (bitmap.height * 0.08f).toInt().coerceIn(0, bitmap.height - 1)
        val endYExclusive = max(startY + 1, (bitmap.height * 0.92f).toInt().coerceAtMost(bitmap.height))
        val hsv = FloatArray(3)
        val buckets = HashMap<Int, WeightedBucket>()

        var fallbackHueXSum = 0f
        var fallbackHueYSum = 0f
        var fallbackSaturationSum = 0f
        var fallbackValueSum = 0f
        var fallbackWeightSum = 0f

        for (y in startY until endYExclusive) {
            for (x in startX until endXExclusive) {
                val pixel = bitmap.getPixel(x, y)
                if (AndroidColor.alpha(pixel) < 220) continue

                AndroidColor.colorToHSV(pixel, hsv)
                val hue = hsv[0]
                val saturation = hsv[1]
                val value = hsv[2]

                if (value in 0.12f..0.94f) {
                    val fallbackWeight = broadWeight(
                        x = x,
                        y = y,
                        width = bitmap.width,
                        height = bitmap.height,
                        saturation = saturation,
                        value = value
                    )
                    fallbackHueXSum += hueVectorX(hue) * fallbackWeight
                    fallbackHueYSum += hueVectorY(hue) * fallbackWeight
                    fallbackSaturationSum += saturation * fallbackWeight
                    fallbackValueSum += value * fallbackWeight
                    fallbackWeightSum += fallbackWeight
                }

                if (value < 0.12f || value > 0.92f || saturation < 0.18f) continue

                val weight = focusedWeight(
                    x = x,
                    y = y,
                    width = bitmap.width,
                    height = bitmap.height,
                    saturation = saturation,
                    value = value
                )
                val hueBucket = (((hue + HUE_BUCKET_SIZE / 2f) % 360f) / HUE_BUCKET_SIZE).toInt()
                val saturationBucket = (saturation * 3f).toInt().coerceIn(0, 2)
                val valueBucket = ((value - 0.18f) / 0.18f).toInt().coerceIn(0, 3)
                val bucketKey = hueBucket * 12 + saturationBucket * 4 + valueBucket
                val bucket = buckets.getOrPut(bucketKey) { WeightedBucket() }
                bucket.add(hue, saturation, value, weight)
            }
        }

        val rankedBuckets = buckets.values
            .filter { bucket -> bucket.totalWeight > 0f }
            .sortedByDescending { bucket -> bucket.selectionScore() }
        val selectedBucket = chooseBestBucket(rankedBuckets)

        if (selectedBucket != null) {
            return normalizeColor(
                hue = selectedBucket.averageHue,
                saturation = selectedBucket.averageSaturation,
                value = selectedBucket.averageValue,
                saturationFloor = 0.34f
            )
        }

        if (fallbackWeightSum > 0f) {
            return normalizeColor(
                hue = vectorToHue(fallbackHueXSum, fallbackHueYSum),
                saturation = fallbackSaturationSum / fallbackWeightSum,
                value = fallbackValueSum / fallbackWeightSum,
                saturationFloor = 0.28f
            )
        }

        return fallback
    }

    private fun focusedWeight(
        x: Int,
        y: Int,
        width: Int,
        height: Int,
        saturation: Float,
        value: Float
    ): Float {
        val normalizedX = if (width <= 1) 0.5f else x.toFloat() / (width - 1).toFloat()
        val normalizedY = if (height <= 1) 0.5f else y.toFloat() / (height - 1).toFloat()
        val centerBias = (1f - abs(normalizedX - 0.5f) * 1.45f).coerceIn(0.3f, 1f)
        val lowerMiddleBias = (1f - abs(normalizedY - 0.62f) * 1.55f).coerceIn(0.28f, 1f)
        val saturationBias = saturation.coerceIn(0.2f, 1f)
        val brightnessBias = (1f - abs(value - 0.42f) * 1.25f).coerceIn(0.3f, 1f)

        return 0.2f +
            lowerMiddleBias * 0.3f +
            centerBias * 0.22f +
            saturationBias * 0.14f +
            brightnessBias * 0.14f
    }

    private fun broadWeight(
        x: Int,
        y: Int,
        width: Int,
        height: Int,
        saturation: Float,
        value: Float
    ): Float {
        val normalizedX = if (width <= 1) 0.5f else x.toFloat() / (width - 1).toFloat()
        val normalizedY = if (height <= 1) 0.5f else y.toFloat() / (height - 1).toFloat()
        val centerBias = (1f - abs(normalizedX - 0.5f) * 1.15f).coerceIn(0.4f, 1f)
        val lowerBias = (1f - abs(normalizedY - 0.6f) * 1.3f).coerceIn(0.35f, 1f)
        val brightnessBias = (1f - abs(value - 0.44f) * 1.15f).coerceIn(0.3f, 1f)

        return 0.25f +
            lowerBias * 0.28f +
            centerBias * 0.15f +
            saturation.coerceIn(0f, 0.8f) * 0.2f +
            brightnessBias * 0.1f
    }

    private fun chooseBestBucket(rankedBuckets: List<WeightedBucket>): WeightedBucket? {
        val bestBucket = rankedBuckets.firstOrNull() ?: return null
        val runnerUp = rankedBuckets.getOrNull(1) ?: return bestBucket

        if (
            bestBucket.isLikelyHarshGreen() &&
            runnerUp.selectionScore() >= bestBucket.selectionScore() * 0.9f &&
            runnerUp.totalWeight >= bestBucket.totalWeight * 0.72f &&
            runnerUp.averageValue <= bestBucket.averageValue + 0.14f
        ) {
            return runnerUp
        }

        return bestBucket
    }

    private fun normalizeColor(
        hue: Float,
        saturation: Float,
        value: Float,
        saturationFloor: Float
    ): Color {
        val normalizedSaturation = max(
            saturationFloor,
            saturation.coerceIn(0.22f, 0.78f) * 0.95f
        ).coerceIn(saturationFloor, 0.72f)
        val normalizedValue = (value.coerceIn(0.22f, 0.75f) * 0.8f)
            .coerceIn(0.24f, 0.58f)
        val color = AndroidColor.HSVToColor(
            floatArrayOf(
                ((hue % 360f) + 360f) % 360f,
                normalizedSaturation,
                normalizedValue
            )
        )
        return Color(color)
    }

    private fun hueVectorX(hue: Float): Float = cos(Math.toRadians(hue.toDouble())).toFloat()

    private fun hueVectorY(hue: Float): Float = sin(Math.toRadians(hue.toDouble())).toFloat()

    private fun vectorToHue(x: Float, y: Float): Float {
        val angle = Math.toDegrees(atan2(y.toDouble(), x.toDouble()))
        return ((angle + 360.0) % 360.0).toFloat()
    }
}

private class WeightedBucket {
    var totalWeight: Float = 0f
        private set

    private var hueXSum: Float = 0f
    private var hueYSum: Float = 0f
    private var saturationSum: Float = 0f
    private var valueSum: Float = 0f

    val averageHue: Float
        get() = vectorToHue(hueXSum, hueYSum)

    val averageSaturation: Float
        get() = saturationSum / totalWeight

    val averageValue: Float
        get() = valueSum / totalWeight

    fun add(
        hue: Float,
        saturation: Float,
        value: Float,
        weight: Float
    ) {
        totalWeight += weight
        hueXSum += hueVectorX(hue) * weight
        hueYSum += hueVectorY(hue) * weight
        saturationSum += saturation * weight
        valueSum += value * weight
    }

    fun selectionScore(): Float {
        val hue = averageHue
        val saturation = averageSaturation
        val value = averageValue
        val cinematicValueBias = (1f - abs(value - 0.42f) * 1.45f).coerceIn(0.3f, 1f)
        val colorfulnessBias = (0.75f + saturation.coerceIn(0.18f, 0.78f) * 0.45f)
        val hueBias = when {
            hueDistance(hue, 220f) <= 42f -> 1.12f
            hueDistance(hue, 250f) <= 36f -> 1.08f
            hue in 75f..165f -> 0.82f
            hue in 40f..74f -> 0.88f
            else -> 1f
        }
        val darknessBias = (1f - (value - 0.56f).coerceAtLeast(0f) * 0.45f).coerceIn(0.72f, 1f)
        return totalWeight * cinematicValueBias * colorfulnessBias * hueBias * darknessBias
    }

    fun isLikelyHarshGreen(): Boolean {
        val hue = averageHue
        return hue in 85f..160f && averageSaturation >= 0.3f
    }

    private fun hueVectorX(hue: Float): Float = cos(Math.toRadians(hue.toDouble())).toFloat()

    private fun hueVectorY(hue: Float): Float = sin(Math.toRadians(hue.toDouble())).toFloat()

    private fun vectorToHue(x: Float, y: Float): Float {
        val angle = Math.toDegrees(atan2(y.toDouble(), x.toDouble()))
        return ((angle + 360.0) % 360.0).toFloat()
    }

    private fun hueDistance(first: Float, second: Float): Float {
        val rawDistance = abs(first - second) % 360f
        return minOf(rawDistance, 360f - rawDistance)
    }
}
