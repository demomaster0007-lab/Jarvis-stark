package com.example.ui.theme

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer

/**
 * Returns true only on Android 12+ (API 31+) where GPU RenderEffect blur is supported.
 * On older versions, glass panels cleanly fall back to translucent fills.
 */
fun isRealBlurSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/**
 * Applies a subtle GPU backdrop/surface blur only when supported by the Android version
 * and enabled by the user. Falls back cleanly to a no-op so translucent fills carry the surface.
 */
fun Modifier.ultronGlassBlur(
    enabled: Boolean,
    radiusPx: Float = 18f
): Modifier = if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && radiusPx > 0.5f) {
    this.graphicsLayer {
        renderEffect = RenderEffect.createBlurEffect(
            radiusPx,
            radiusPx,
            Shader.TileMode.CLAMP
        ).asComposeRenderEffect()
    }
} else {
    this
}
