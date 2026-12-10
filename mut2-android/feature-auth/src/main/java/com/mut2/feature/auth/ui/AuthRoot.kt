package com.mut2.feature.auth.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.hilt.navigation.compose.hiltViewModel
import com.mut2.feature.auth.viewmodel.AuthViewModel
import com.mut2.feature.auth.viewmodel.Gate

/**
 * Wrap the app with this. It shows sign-in, then profile setup, and only then [content].
 */
@Composable
fun AuthRoot(
    modifier: Modifier = Modifier,
    viewModel: AuthViewModel = hiltViewModel(),
    content: @Composable () -> Unit,
) {
    val gate by viewModel.gate.collectAsState()
    when (gate) {
        Gate.Checking -> Box(
            modifier = modifier
                .fillMaxSize()
                .background(Color.Black),
        )
        Gate.SignedOut -> AuthScreen(viewModel = viewModel, modifier = modifier)
        Gate.NeedsProfile -> ProfileSetupScreen(viewModel = viewModel, modifier = modifier)
        Gate.Ready -> content()
    }
}
