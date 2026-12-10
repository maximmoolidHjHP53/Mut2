package com.mut2.feature.auth.ui

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mut2.feature.auth.R
import com.mut2.feature.auth.viewmodel.ProfileError
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

internal val OnboardingBlack = Color(0xFF000000)
internal val OnboardingPill = Color(0xFF1C1C1E)
internal val OnboardingMuted = Color(0xFF8E8E93)
internal val OnboardingError = Color(0xFFFF453A)
internal val OnboardingRadius = RoundedCornerShape(10.dp)

/** Flat pill fields: no outline, no floating label, placeholder text only. */
@Composable
internal fun onboardingFieldColors(): TextFieldColors = TextFieldDefaults.colors(
    focusedContainerColor = OnboardingPill,
    unfocusedContainerColor = OnboardingPill,
    disabledContainerColor = OnboardingPill,
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    cursorColor = Color.White,
    focusedIndicatorColor = Color.Transparent,
    unfocusedIndicatorColor = Color.Transparent,
    disabledIndicatorColor = Color.Transparent,
    errorIndicatorColor = Color.Transparent,
)

@Composable
internal fun PillTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    minLines: Int = 1,
    trailing: (@Composable () -> Unit)? = null,
) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(text = placeholder, color = OnboardingMuted) },
        singleLine = singleLine,
        minLines = minLines,
        trailingIcon = trailing,
        textStyle = TextStyle(color = Color.White, fontSize = 16.sp),
        shape = OnboardingRadius,
        colors = onboardingFieldColors(),
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
internal fun PrimaryPillButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    loading: Boolean = false,
) {
    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        shape = OnboardingRadius,
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.White,
            contentColor = Color.Black,
            disabledContainerColor = OnboardingPill,
            disabledContentColor = OnboardingMuted,
        ),
        modifier = modifier.fillMaxWidth().height(52.dp),
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
                color = Color.Black,
            )
        } else {
            Text(text = text, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** Maps a profile error to its message. Shared by the details step and the policy step. */
internal fun ProfileError.messageRes(): Int = when (this) {
    ProfileError.InvalidUsername -> R.string.profile_error_username
    ProfileError.UsernameTaken -> R.string.profile_error_taken
    ProfileError.FirstNameRequired -> R.string.profile_error_first_name
    ProfileError.BirthDateRequired -> R.string.profile_error_dob
    ProfileError.Underage -> R.string.profile_age_restricted
    ProfileError.Generic -> R.string.auth_error_generic
}

/** Converts a UTC epoch millisecond value from the date picker to a calendar date. */
internal fun utcDateOf(millis: Long): LocalDate =
    Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
