@file:OptIn(ExperimentalMaterial3Api::class)

package com.mut2.feature.auth.ui

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.mut2.feature.auth.R
import com.mut2.feature.auth.viewmodel.AuthViewModel
import com.mut2.feature.auth.viewmodel.MUT2_MIN_AGE
import com.mut2.feature.auth.viewmodel.ProfileForm
import com.mut2.feature.auth.viewmodel.ageOn
import com.mut2.feature.auth.viewmodel.isValidUsername
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private const val BIO_MAX_LENGTH = 150

/**
 * Two steps: details (avatar, @username, name, date of birth, bio), then the
 * policy screen, which saves the profile. Under-18 users are blocked on step one.
 */
@Composable
fun ProfileSetupScreen(
    viewModel: AuthViewModel,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.profile.collectAsState()
    val context = LocalContext.current

    var step by rememberSaveable { mutableIntStateOf(0) }
    var username by rememberSaveable { mutableStateOf("") }
    var firstName by rememberSaveable { mutableStateOf("") }
    var lastName by rememberSaveable { mutableStateOf("") }
    var bio by rememberSaveable { mutableStateOf("") }
    var birthIso by rememberSaveable { mutableStateOf<String?>(null) }
    var avatarUri by rememberSaveable { mutableStateOf<String?>(null) }
    var appliedSuggestion by rememberSaveable { mutableIntStateOf(-1) }
    var prefilled by rememberSaveable { mutableStateOf(false) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var showMediaSheet by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) { viewModel.loadProfileDraft() }

    LaunchedEffect(state.suggestion) {
        val suggestion = state.suggestion ?: return@LaunchedEffect
        if (suggestion.serial != appliedSuggestion) {
            username = suggestion.value
            appliedSuggestion = suggestion.serial
        }
    }

    LaunchedEffect(state.draftLoaded) {
        if (state.draftLoaded && !prefilled) {
            firstName = state.firstName
            lastName = state.lastName
            birthIso = state.birthDate
            prefilled = true
        }
    }

    val birthDate: LocalDate? = birthIso?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    val underage = birthDate != null && ageOn(birthDate) < MUT2_MIN_AGE
    val detailsValid = isValidUsername(username) &&
        firstName.isNotBlank() &&
        birthDate != null &&
        !underage

    val avatarRequest = remember(avatarUri, state.avatarUrl) {
        val source: Any? = avatarUri?.let { Uri.parse(it) } ?: state.avatarUrl
        source?.let { ImageRequest.Builder(context).data(it).size(240).build() }
    }

    fun buildForm() = ProfileForm(
        username = username,
        firstName = firstName,
        lastName = lastName,
        bio = bio,
        birthDate = birthDate,
        avatarUri = avatarUri?.let { Uri.parse(it) },
    )

    if (step == 1) {
        PolicyConsentScreen(
            saving = state.loading,
            errorText = state.error?.let { stringResource(it.messageRes()) },
            onBack = { step = 0 },
            onAccept = { viewModel.saveProfile(buildForm()) },
            modifier = modifier,
        )
    } else {
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(OnboardingBlack)
                .padding(horizontal = 20.dp)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.profile_step_of, 1),
                color = OnboardingMuted,
                fontSize = 13.sp,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.profile_title),
                color = Color.White,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(24.dp))

            AvatarPicker(request = avatarRequest, onClick = { showMediaSheet = true })
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.profile_avatar_hint),
                color = OnboardingMuted,
                fontSize = 13.sp,
            )
            Spacer(Modifier.height(20.dp))

            PillTextField(
                value = username,
                onValueChange = { username = it },
                placeholder = stringResource(R.string.profile_username),
                trailing = {
                    IconButton(onClick = { viewModel.regenerateUsername() }) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = stringResource(R.string.profile_username_refresh),
                            tint = Color.White,
                        )
                    }
                },
            )
            if (username.isNotBlank() && !isValidUsername(username)) {
                Text(
                    text = stringResource(R.string.profile_error_username),
                    color = OnboardingError,
                    fontSize = 12.sp,
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                )
            }
            Spacer(Modifier.height(12.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                PillTextField(
                    value = firstName,
                    onValueChange = { firstName = it },
                    placeholder = stringResource(R.string.profile_first_name),
                    modifier = Modifier.weight(1f),
                )
                PillTextField(
                    value = lastName,
                    onValueChange = { lastName = it },
                    placeholder = stringResource(R.string.profile_last_name),
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(12.dp))

            Text(
                text = stringResource(R.string.profile_dob_label),
                color = OnboardingMuted,
                fontSize = 13.sp,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(OnboardingRadius)
                    .background(OnboardingPill)
                    .clickable { showDatePicker = true }
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    text = birthDate?.let {
                        DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).format(it)
                    } ?: stringResource(R.string.profile_dob_select),
                    color = if (birthDate == null) OnboardingMuted else Color.White,
                    fontSize = 16.sp,
                )
            }

            if (underage) {
                Spacer(Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.profile_age_restricted),
                    color = OnboardingError,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { viewModel.signOut() },
                    shape = OnboardingRadius,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = OnboardingPill,
                        contentColor = Color.White,
                    ),
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) {
                    Text(text = stringResource(R.string.profile_sign_out), fontWeight = FontWeight.SemiBold)
                }
            }

            Spacer(Modifier.height(12.dp))
            PillTextField(
                value = bio,
                onValueChange = { if (it.length <= BIO_MAX_LENGTH) bio = it },
                placeholder = stringResource(R.string.profile_bio),
                singleLine = false,
                minLines = 3,
            )
            Text(
                text = stringResource(R.string.profile_bio_counter, bio.length, BIO_MAX_LENGTH),
                color = OnboardingMuted,
                fontSize = 12.sp,
                textAlign = TextAlign.End,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            )

            if (!underage) {
                state.error?.let { error ->
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = stringResource(error.messageRes()),
                        color = OnboardingError,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            Spacer(Modifier.height(20.dp))
            PrimaryPillButton(
                text = stringResource(R.string.profile_next),
                enabled = detailsValid,
                onClick = { step = 1 },
            )
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = (birthDate ?: LocalDate.of(2000, 1, 1))
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .toEpochMilli(),
            yearRange = 1920..LocalDate.now().year,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                    !utcDateOf(utcTimeMillis).isAfter(LocalDate.now())
            },
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { birthIso = utcDateOf(it).toString() }
                    showDatePicker = false
                }) {
                    Text(stringResource(R.string.profile_dob_ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.profile_dob_cancel))
                }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (showMediaSheet) {
        Mut2MediaPickerSheet(
            onDismiss = { showMediaSheet = false },
            onPicked = { uri ->
                avatarUri = uri.toString()
                showMediaSheet = false
            },
        )
    }
}

@Composable
private fun AvatarPicker(
    request: ImageRequest?,
    onClick: () -> Unit,
) {
    Box(modifier = Modifier.size(96.dp), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(96.dp)
                .clip(CircleShape)
                .background(OnboardingPill)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            if (request != null) {
                AsyncImage(
                    model = request,
                    contentDescription = stringResource(R.string.profile_avatar_cd),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.Person,
                    contentDescription = null,
                    tint = OnboardingMuted,
                    modifier = Modifier.size(44.dp),
                )
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(28.dp)
                .clip(CircleShape)
                .background(Color.White)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.CameraAlt,
                contentDescription = null,
                tint = Color.Black,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}
