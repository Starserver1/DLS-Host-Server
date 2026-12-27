package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.AppLanguage
import com.example.data.AppThemeMode

val LocalAppPalette = compositionLocalOf { paletteFor(AppThemeMode.DARK) }
val LocalAppLanguage = compositionLocalOf { AppLanguage.FA }
val LocalAppThemeMode = compositionLocalOf { AppThemeMode.DARK }

private fun buildColorScheme(palette: AppPalette): ColorScheme = if (palette.isLight) {
    lightColorScheme(
        primary = palette.mintPrimary,
        onPrimary = palette.onMintPrimary,
        primaryContainer = palette.mintContainer,
        onPrimaryContainer = palette.mintPrimary,
        secondary = if (palette.mode == AppThemeMode.LIGHT_BLUE_PINK) palette.pinkAccent else palette.blueMetric,
        onSecondary = palette.onMintPrimary,
        secondaryContainer = if (palette.mode == AppThemeMode.LIGHT_BLUE_PINK) palette.mintSubtle else palette.blueContainer,
        onSecondaryContainer = if (palette.mode == AppThemeMode.LIGHT_BLUE_PINK) palette.pinkAccent else palette.blueMetric,
        tertiary = palette.amberStatus,
        onTertiary = palette.onMintPrimary,
        tertiaryContainer = palette.amberContainer,
        onTertiaryContainer = palette.amberStatus,
        error = palette.redDanger,
        onError = palette.onMintPrimary,
        errorContainer = palette.redContainer,
        onErrorContainer = palette.redDanger,
        background = palette.obsidianBg,
        onBackground = palette.textPrimary,
        surface = palette.surfaceCard,
        onSurface = palette.textPrimary,
        surfaceVariant = palette.surfaceElevated,
        onSurfaceVariant = palette.textSecondary,
        outline = palette.surfaceBorder,
        outlineVariant = palette.surfaceDivider,
        surfaceContainer = palette.surfaceSolid,
        surfaceContainerHigh = palette.surfaceSolid,
        surfaceContainerHighest = palette.surfaceSolid
    )
} else {
    darkColorScheme(
        primary = palette.mintPrimary,
        onPrimary = palette.onMintPrimary,
        primaryContainer = palette.mintContainer,
        onPrimaryContainer = palette.mintPrimary,
        secondary = palette.blueMetric,
        onSecondary = palette.obsidianBg,
        secondaryContainer = palette.blueContainer,
        onSecondaryContainer = palette.blueMetric,
        tertiary = palette.amberStatus,
        onTertiary = palette.obsidianBg,
        tertiaryContainer = palette.amberContainer,
        onTertiaryContainer = palette.amberStatus,
        error = palette.redDanger,
        onError = palette.obsidianBg,
        errorContainer = palette.redContainer,
        onErrorContainer = palette.redDanger,
        background = palette.obsidianBg,
        onBackground = palette.textPrimary,
        surface = palette.surfaceCard,
        onSurface = palette.textPrimary,
        surfaceVariant = palette.surfaceElevated,
        onSurfaceVariant = palette.textSecondary,
        outline = palette.surfaceBorder,
        outlineVariant = palette.surfaceDivider,
        surfaceContainer = palette.surfaceSolid,
        surfaceContainerHigh = palette.surfaceSolid,
        surfaceContainerHighest = palette.surfaceSolid
    )
}

/** پس‌زمینه با هاله‌های رنگی تا شفافیت کارت‌های شیشه‌ای دیده شود. */
fun Modifier.appBackdrop(palette: AppPalette): Modifier = drawBehind { drawAppBackdrop(palette) }

/** نقاشی خود پس‌زمینه؛ هم برای نمایش و هم برای ضبط شیشه‌ها استفاده می‌شود. */
fun DrawScope.drawAppBackdrop(palette: AppPalette) {
    if (palette.bgGradientColors.size >= 2) {
        drawRect(Brush.verticalGradient(palette.bgGradientColors))
    } else {
        drawRect(palette.obsidianBg)
    }
    val strength = if (palette.isLight) 0.30f else 0.46f
    fun glow(color: Color, x: Float, y: Float, radius: Float) {
        val center = Offset(size.width * x, size.height * y)
        val r = size.width * radius
        drawCircle(
            brush = Brush.radialGradient(
                0f to color.copy(alpha = strength),
                0.55f to color.copy(alpha = strength * 0.45f),
                1f to Color.Transparent,
                center = center,
                radius = r
            ),
            radius = r,
            center = center
        )
    }
    glow(palette.mintPrimary, 0.95f, 0.06f, 0.85f)
    glow(palette.purpleTag, 0.0f, 0.42f, 0.90f)
    glow(palette.blueMetric, 0.85f, 0.70f, 0.80f)
    glow(palette.pinkAccent, 0.12f, 0.98f, 0.75f)
    // افکت‌های تزئینی داخل runCatching هستند: خطای گرافیکی آن‌ها نباید کل اپ را ببندد
    if (palette.galaxy && size.minDimension > 0f) runCatching { drawGalaxyField(palette) }
    palette.planetColor?.let { color ->
        if (size.minDimension > 0f) runCatching { drawPlanet(color, palette.planetRing) }
    }
}

/** لبه براق شیشه: بالا روشن‌تر، وسط محو. */
fun glassBorderBrush(palette: AppPalette): Brush = Brush.linearGradient(
    if (palette.isLight) listOf(Color.White, Color.White.copy(alpha = 0.35f), palette.mintPrimary.copy(alpha = 0.22f))
    else listOf(Color.White.copy(alpha = 0.38f), Color.White.copy(alpha = 0.05f), Color.White.copy(alpha = 0.18f))
)

/** بازتاب مورب روی شیشه: گوشه بالا روشن و گوشه پایین کمی نور برگشتی. */
fun glassSheenBrush(palette: AppPalette): Brush {
    val top = if (palette.isLight) 0.42f else 0.13f
    return Brush.linearGradient(
        0f to Color.White.copy(alpha = top),
        0.38f to Color.White.copy(alpha = top * 0.15f),
        0.70f to Color.Transparent,
        1f to Color.White.copy(alpha = top * 0.35f)
    )
}

val AppShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun LocalServerTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK,
    language: AppLanguage = AppLanguage.FA,
    content: @Composable () -> Unit
) {
    val palette = paletteFor(themeMode)
    if (activeAppPalette != palette) {
        activeAppPalette = palette
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = palette.isLight
            insetsController.isAppearanceLightNavigationBars = palette.isLight
        }
    }

    val layoutDirection = if (language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(
        LocalAppPalette provides palette,
        LocalAppThemeMode provides themeMode,
        LocalAppLanguage provides language,
        LocalLayoutDirection provides layoutDirection
    ) {
        MaterialTheme(
            colorScheme = buildColorScheme(palette),
            typography = buildAppTypography(palette),
            shapes = AppShapes,
            content = content
        )
    }
}

/** ستاره‌های ثابت و دانه‌دار؛ با seed ثابت تا هر فریم یکسان باشد. */
private val galaxyStarField: List<FloatArray> by lazy {
    val rnd = java.util.Random(2026L)
    List(190) { floatArrayOf(rnd.nextFloat(), rnd.nextFloat(), rnd.nextFloat(), rnd.nextFloat()) }
}

/** کهکشان: باند مورب، ابرهای رنگی نرم و ستاره‌هایی با درخشش متفاوت. */
private fun DrawScope.drawGalaxyField(palette: AppPalette) {
    if (size.minDimension <= 0f) return
    val w = size.width
    val h = size.height

    drawRect(
        brush = Brush.linearGradient(
            0f to Color.Transparent,
            0.45f to palette.purpleTag.copy(alpha = 0.10f),
            0.55f to palette.blueMetric.copy(alpha = 0.12f),
            1f to Color.Transparent,
            start = Offset(0f, h),
            end = Offset(w, 0f)
        )
    )

    val clouds = listOf(
        Offset(w * 0.18f, h * 0.22f) to palette.pinkAccent,
        Offset(w * 0.82f, h * 0.55f) to palette.blueMetric,
        Offset(w * 0.45f, h * 0.92f) to palette.mintPrimary
    )
    clouds.forEach { (center, tint) ->
        val r = w * 0.55f
        drawCircle(
            brush = Brush.radialGradient(
                0f to tint.copy(alpha = 0.14f),
                1f to Color.Transparent,
                center = center,
                radius = r
            ),
            radius = r,
            center = center
        )
    }

    // پارالاکس: ستاره‌های نزدیک‌تر (روشن‌تر) بیشتر جابه‌جا می‌شوند
    val tiltX = com.example.ui.TiltSensor.offsetX * 18.dp.toPx()
    val tiltY = com.example.ui.TiltSensor.offsetY * 18.dp.toPx()
    galaxyStarField.forEachIndexed { i, s ->
        val b = s[2]
        val depth = 0.4f + b * 1.2f
        val radius = (0.4f + 1.3f * b * b).dp.toPx()
        val color = when {
            i % 9 == 0 -> palette.blueMetric
            i % 13 == 0 -> palette.pinkAccent
            else -> Color.White
        }
        drawCircle(
            color = color.copy(alpha = 0.2f + 0.8f * b * b * b),
            radius = radius,
            center = Offset(
                ((s[0] * w + tiltX * depth) % w + w) % w,
                ((s[1] * h + tiltY * depth) % h + h) % h
            )
        )
    }
}

/** سیاره‌ی بزرگ در گوشه‌ی پایین پس‌زمینه؛ با حلقه‌ی مایل برای زحل. */
private fun DrawScope.drawPlanet(color: Color, ring: Boolean) {
    if (size.minDimension <= 0f) return
    val r = (size.width * 0.34f).coerceAtLeast(1f)
    val c = Offset(size.width * 0.80f, size.height * 0.80f)
    drawCircle(
        brush = Brush.radialGradient(
            0f to color.copy(alpha = 0.35f),
            1f to Color.Transparent,
            center = c,
            radius = r * 1.6f
        ),
        radius = r * 1.6f,
        center = c
    )
    drawCircle(
        brush = Brush.radialGradient(
            0f to color.copy(alpha = 0.95f),
            0.75f to color.copy(alpha = 0.55f),
            1f to color.copy(alpha = 0.10f),
            center = Offset(c.x - r * 0.3f, c.y - r * 0.3f),
            radius = r * 1.4f
        ),
        radius = r,
        center = c
    )
    if (ring) {
        rotate(degrees = -22f, pivot = c) {
            drawOval(
                color = color.copy(alpha = 0.55f),
                topLeft = Offset(c.x - r * 1.7f, c.y - r * 0.28f),
                size = Size(r * 3.4f, r * 0.56f),
                style = Stroke(width = r * 0.09f)
            )
        }
    }
}
