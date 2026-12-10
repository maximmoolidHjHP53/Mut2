package com.mut2.feature.auth.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mut2.feature.auth.R
import com.mut2.feature.auth.viewmodel.AuthError
import com.mut2.feature.auth.viewmodel.AuthMode
import com.mut2.feature.auth.viewmodel.AuthViewModel
import kotlinx.coroutines.launch

private val ErrorRed = Color(0xFFFF453A)
private val MutedGray = Color(0xFF8E8E93)
private val BorderGray = Color(0xFF3A3A3C)

@Composable
internal fun authFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    focusedBorderColor = Color.White,
    unfocusedBorderColor = BorderGray,
    cursorColor = Color.White,
    focusedLabelColor = Color.White,
    unfocusedLabelColor = MutedGray,
)

@Composable
fun AuthScreen(
    viewModel: AuthViewModel,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.auth.collectAsState()
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val isForgot = state.mode == AuthMode.ForgotPassword
    val titleRes = when (state.mode) {
        AuthMode.SignIn -> R.string.auth_title_signin
        AuthMode.SignUp -> R.string.auth_title_signup
        AuthMode.ForgotPassword -> R.string.auth_title_forgot
    }
    val submitRes = when (state.mode) {
        AuthMode.SignIn -> R.string.auth_action_signin
        AuthMode.SignUp -> R.string.auth_action_signup
        AuthMode.ForgotPassword -> R.string.auth_action_reset
    }
    val switchRes = when (state.mode) {
        AuthMode.SignIn -> R.string.auth_switch_to_signup
        AuthMode.SignUp -> R.string.auth_switch_to_signin
        AuthMode.ForgotPassword -> R.string.auth_back
    }
    val switchTarget = when (state.mode) {
        AuthMode.SignIn -> AuthMode.SignUp
        AuthMode.SignUp -> AuthMode.SignIn
        AuthMode.ForgotPassword -> AuthMode.SignIn
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(horizontal = 16.dp)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(titleRes),
            color = Color.White,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(24.dp))

        if (state.resetSent || state.confirmEmail) {
            Text(
                text = stringResource(
                    if (state.resetSent) R.string.auth_reset_sent else R.string.auth_confirm_email,
                ),
                color = Color.White,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))
            TextButton(onClick = { viewModel.setMode(AuthMode.SignIn) }) {
                Text(stringResource(R.string.auth_back), color = Color.White)
            }
            return@Column
        }

        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text(stringResource(R.string.auth_email)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            colors = authFieldColors(),
            modifier = Modifier.fillMaxWidth(),
        )

        if (!isForgot) {
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text(stringResource(R.string.auth_password)) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                colors = authFieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Spacer(Modifier.height(16.dp))

        state.error?.let { error ->
            val msg = state.errorMessage?.takeIf { it.isNotBlank() } ?: stringResource(
                if (error == AuthError.Invalid) R.string.auth_error_invalid
                else R.string.auth_error_generic,
            )
            Text(
                text = msg,
                color = ErrorRed,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(12.dp))
        }

        Button(
            onClick = { viewModel.submit(email, password) },
            enabled = !state.loading,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color.White,
                contentColor = Color.Black,
            ),
        ) {
            if (state.loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = Color.Black,
                )
            } else {
                Text(stringResource(submitRes), fontWeight = FontWeight.SemiBold)
            }
        }

        if (state.mode == AuthMode.SignIn) {
            TextButton(onClick = { viewModel.setMode(AuthMode.ForgotPassword) }) {
                Text(stringResource(R.string.auth_forgot), color = MutedGray)
            }
        }

        if (!isForgot) {
            Spacer(Modifier.height(16.dp))
            Text(stringResource(R.string.auth_or), color = MutedGray)
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = {
                    scope.launch {
                        when (val res = requestGoogleIdToken(context)) {
                            is GoogleSignInResult.Success -> viewModel.signInWithGoogle(res.idToken)
                            is GoogleSignInResult.Failure -> viewModel.showAuthError(res.reason)
                            GoogleSignInResult.Cancelled -> Unit
                        }
                    }
                },
                enabled = !state.loading,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF1C1C1E),
                    contentColor = Color.White,
                ),
            ) {
                Text(stringResource(R.string.auth_continue_google))
            }
        }

        Spacer(Modifier.height(8.dp))
        TextButton(onClick = { viewModel.setMode(switchTarget) }) {
            Text(stringResource(switchRes), color = Color.White)
        }
    }
}
