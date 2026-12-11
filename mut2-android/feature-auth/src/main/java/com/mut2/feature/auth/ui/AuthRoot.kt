package com.mut2.feature.auth.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.hilt.navigation.compose.hiltViewModel
import com.mut2.feature.auth.viewmodel.AuthViewModel
import com.mut2.feature.auth.viewmodel.Gate

@Composable
fun AuthRoot(
    modifier: Modifier = Modifier,
    viewModel: AuthViewModel = hiltViewModel(),
    content: @Composable () -> Unit,
) {
    val gate by viewModel.gate.collectAsState()
    AnimatedContent(
        targetState = gate,
        transitionSpec = {
            fadeIn(animationSpec = tween(320)) togetherWith fadeOut(animationSpec = tween(260))
        },
        label = "authGateTransition",
        modifier = modifier.fillMaxSize().background(Color.Black),
    ) { currentGate ->
        when (currentGate) {
            Gate.Checking -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black),
            )
            Gate.SignedOut -> AuthScreen(viewModel = viewModel)
            Gate.NeedsProfile -> ProfileSetupScreen(viewModel = viewModel)
            Gate.Ready -> content()
        }
    }
}
