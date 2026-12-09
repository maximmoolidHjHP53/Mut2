package com.mut2.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.mut2.core.ui.theme.Mut2Background

/**
 * Standard root for every Mut2 screen.
 *
 * Pads the content for the status bar, camera cutout and side insets through
 * [Mut2SystemBarsWrapper].
 *
 * @param applyInnerPadding true also pads the bottom (navigation bar). Pass false
 *        when the screen sits inside a Scaffold whose bottom bar already reserves
 *        that space, which is the case for every tab in Mut2App.
 */
@Composable
fun Mut2ScreenScaffold(
    modifier: Modifier = Modifier,
    background: Color = Mut2Background,
    applyInnerPadding: Boolean = true,
    content: @Composable () -> Unit,
) {
    Box(modifier = modifier.fillMaxSize().background(background)) {
        Mut2SystemBarsWrapper(
            applyBottom = applyInnerPadding,
            content = content,
        )
    }
}
