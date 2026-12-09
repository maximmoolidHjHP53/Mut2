package com.mut2.core.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Keeps content clear of the status bar, camera cutout, navigation bar
 * (gesture pill or 3-button bar) and, optionally, the on-screen keyboard.
 *
 * Use it as the root of any screen. Set a flag to false when another
 * element already handles that edge (for example the bottom bar).
 */
@Composable
fun Mut2SystemBarsWrapper(
    modifier: Modifier = Modifier,
    applyTop: Boolean = true,
    applyBottom: Boolean = true,
    applyHorizontal: Boolean = true,
    applyIme: Boolean = false,
    content: @Composable () -> Unit,
) {
    val sides = listOfNotNull(
        WindowInsetsSides.Top.takeIf { applyTop },
        WindowInsetsSides.Bottom.takeIf { applyBottom },
        WindowInsetsSides.Horizontal.takeIf { applyHorizontal },
    ).reduceOrNull { acc, side -> acc + side }

    val insets = if (applyIme) {
        WindowInsets.safeDrawing
    } else {
        WindowInsets.safeDrawing.exclude(WindowInsets.ime)
    }

    val paddingModifier = if (sides != null) {
        Modifier.windowInsetsPadding(insets.only(sides))
    } else {
        Modifier
    }

    Box(modifier = modifier.fillMaxSize().then(paddingModifier)) {
        content()
    }
}
