package com.local.replens.ui.components

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.mandatorySystemGestures
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.tappableElement
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.platform.LocalDensity

/**
 * Bottom system/gesture-bar inset (in px) measured in the Activity window.
 *
 * Full-screen Compose `Dialog`s with `decorFitsSystemWindows = false` draw edge-to-edge,
 * but on many Android / One UI builds their separate dialog window reports 0 px for
 * `WindowInsets.navigationBars`, causing bottom buttons to sit underneath the gesture pill.
 */
val LocalActivityNavBarInsetPx = compositionLocalOf { 0 }

/** Top status-bar / display-cutout inset (in px) measured in the Activity window. */
val LocalActivityStatusBarInsetPx = compositionLocalOf { 0 }

/**
 * Safe replacement for `navigationBarsPadding()` that works in both the Activity and
 * full-screen `Dialog` windows, clearing both 3-button bars and gesture navigation pills.
 */
fun Modifier.safeNavigationBarsPadding(): Modifier = composed {
    val density = LocalDensity.current
    val own = maxOf(
        WindowInsets.navigationBars.getBottom(density),
        WindowInsets.systemBars.getBottom(density),
        WindowInsets.mandatorySystemGestures.getBottom(density),
        WindowInsets.tappableElement.getBottom(density),
    )
    val px = maxOf(own, LocalActivityNavBarInsetPx.current)
    padding(bottom = with(density) { px.toDp() })
}

/**
 * Safe replacement for `statusBarsPadding()` that works in both the Activity and
 * full-screen `Dialog` windows, clearing the status bar and camera punch-hole cutout.
 */
fun Modifier.safeStatusBarsPadding(): Modifier = composed {
    val density = LocalDensity.current
    val own = maxOf(
        WindowInsets.statusBars.getTop(density),
        WindowInsets.systemBars.getTop(density),
        WindowInsets.displayCutout.getTop(density),
    )
    val px = maxOf(own, LocalActivityStatusBarInsetPx.current)
    padding(top = with(density) { px.toDp() })
}
