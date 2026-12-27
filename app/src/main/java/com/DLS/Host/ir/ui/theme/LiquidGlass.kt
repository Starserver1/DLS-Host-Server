package com.DLS.Host.ir.ui.theme

import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape

/** بلور واقعی فقط از اندروید ۱۲ به بالا پشتیبانی می‌شود. */
val supportsRealBlur: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/** فضایی که لیست‌ها باید پایین خود خالی بگذارند تا زیر نوار شناور گیر نکنند. */
val LocalBottomBarPadding = compositionLocalOf { 0.dp }

/** محتوای این بخش را ضبط می‌کند تا شیشه‌های روی آن بتوانند تارش کنند. */
fun Modifier.recordBackdrop(layer: GraphicsLayer): Modifier = drawWithContent {
    layer.record { this@drawWithContent.drawContent() }
    drawLayer(layer)
}

/**
 * شیشه مات واقعی: تصویر پشت همین ناحیه را تار می‌کند.
 * روی اندرویدهای قدیمی‌تر یک سطح تقریباً مات کشیده می‌شود تا متن خوانا بماند.
 * نباید داخل همان محتوایی باشد که ضبط می‌شود.
 */
fun Modifier.frostedGlass(backdrop: GraphicsLayer, palette: AppPalette, radius: Dp = 28.dp): Modifier = composed {
    val blurred = rememberGraphicsLayer()
    var origin by remember { mutableStateOf(Offset.Zero) }
    onGloballyPositioned { origin = it.positionInRoot() }
        .drawBehind {
            if (supportsRealBlur) {
                blurred.renderEffect = BlurEffect(radius.toPx(), radius.toPx(), TileMode.Clamp)
                blurred.record {
                    translate(-origin.x, -origin.y) { drawLayer(backdrop) }
                }
                drawLayer(blurred)
            } else {
                drawRect(palette.surfaceSolid.copy(alpha = 0.94f))
            }
        }
}

/** فرورفتن فنری هنگام لمس، مثل iOS. لمس را مصرف نمی‌کند. */
fun Modifier.pressBounce(): Modifier = composed {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = 500f),
        label = "press_bounce"
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }.pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            pressed = true
            waitForUpOrCancellation()
            pressed = false
        }
    }
}

/** لایه‌ای که فقط پس‌زمینه‌ی اپ را نگه می‌دارد؛ شیشه‌ها از آن نمونه می‌گیرند. */
val LocalGlassBackdrop = compositionLocalOf<GraphicsLayer?> { null }

/** پس‌زمینه را هم نقاشی و هم در لایه ضبط می‌کند (بدون محتوا، تا حلقه‌ی بازتاب ایجاد نشود). */
fun Modifier.recordAppBackdrop(layer: GraphicsLayer, palette: AppPalette): Modifier = drawBehind {
    layer.record { drawAppBackdrop(palette) }
    drawLayer(layer)
}

/**
 * شیشه‌ی iOS: تار کردن واقعی پس‌زمینه‌ی پشت، لایه‌ی رنگی نیمه‌شفاف،
 * بازتاب مورب و لبه‌ی براق. روی اندروید قدیمی‌تر از ۱۲ سطح مات جایگزین می‌شود.
 */
fun Modifier.iosGlass(shape: Shape, radius: Dp = 28.dp): Modifier = composed {
    val palette = LocalAppPalette.current
    val backdrop = LocalGlassBackdrop.current
    this
        .clip(shape)
        .then(if (backdrop != null) Modifier.frostedGlass(backdrop, palette, radius) else Modifier)
        .background(palette.navBarSurface)
        .background(glassSheenBrush(palette))
        .border(1.2.dp, glassBorderBrush(palette), shape)
}
