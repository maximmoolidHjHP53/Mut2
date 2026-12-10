package com.mut2.feature.auth.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mut2.feature.auth.R

private data class PolicyItem(val titleRes: Int, val bodyRes: Int)

private val POLICY_ITEMS = listOf(
    PolicyItem(R.string.policy_1_title, R.string.policy_1_body),
    PolicyItem(R.string.policy_2_title, R.string.policy_2_body),
    PolicyItem(R.string.policy_3_title, R.string.policy_3_body),
    PolicyItem(R.string.policy_4_title, R.string.policy_4_body),
    PolicyItem(R.string.policy_5_title, R.string.policy_5_body),
    PolicyItem(R.string.policy_6_title, R.string.policy_6_body),
    PolicyItem(R.string.policy_7_title, R.string.policy_7_body),
    PolicyItem(R.string.policy_8_title, R.string.policy_8_body),
    PolicyItem(R.string.policy_9_title, R.string.policy_9_body),
    PolicyItem(R.string.policy_10_title, R.string.policy_10_body),
)

/** Pixels of slack at the bottom of the scroll before the agreement unlocks. */
private const val END_OF_SCROLL_SLACK = 20

/**
 * Step two of profile setup. The agreement checkbox stays disabled until the user
 * has scrolled to the end of all 10 rules. Once unlocked it stays unlocked, even if
 * the user scrolls back up.
 */
@Composable
fun PolicyConsentScreen(
    saving: Boolean,
    errorText: String?,
    onBack: () -> Unit,
    onAccept: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()
    var unlocked by rememberSaveable { mutableStateOf(false) }
    var agreed by rememberSaveable { mutableStateOf(false) }

    val reachedEnd by remember {
        derivedStateOf { scrollState.value >= scrollState.maxValue - END_OF_SCROLL_SLACK }
    }
    LaunchedEffect(reachedEnd) {
        if (reachedEnd) unlocked = true
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(OnboardingBlack)
            .padding(horizontal = 20.dp)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.profile_step_of, 2),
            color = OnboardingMuted,
            fontSize = 13.sp,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.policy_title),
            color = Color.White,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.policy_intro),
            color = OnboardingMuted,
            fontSize = 14.sp,
        )
        Spacer(Modifier.height(16.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(OnboardingRadius)
                .background(OnboardingPill)
                .verticalScroll(scrollState)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            POLICY_ITEMS.forEachIndexed { index, item ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "${index + 1}. ${stringResource(item.titleRes)}",
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                    )
                    Text(
                        text = stringResource(item.bodyRes),
                        color = Color(0xFFD1D1D6),
                        fontSize = 14.sp,
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        if (!unlocked) {
            Text(
                text = stringResource(R.string.policy_scroll_hint),
                color = OnboardingMuted,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = unlocked) { agreed = !agreed },
        ) {
            Checkbox(
                checked = agreed,
                onCheckedChange = { agreed = it },
                enabled = unlocked,
                colors = CheckboxDefaults.colors(
                    checkedColor = Color.White,
                    uncheckedColor = OnboardingMuted,
                    checkmarkColor = Color.Black,
                    disabledUncheckedColor = OnboardingPill,
                    disabledCheckedColor = OnboardingPill,
                ),
            )
            Text(
                text = stringResource(R.string.policy_agree),
                color = if (unlocked) Color.White else OnboardingMuted,
                fontSize = 14.sp,
                modifier = Modifier.padding(start = 4.dp),
            )
        }

        errorText?.let {
            Spacer(Modifier.height(12.dp))
            Text(
                text = it,
                color = OnboardingError,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Spacer(Modifier.height(16.dp))
        PrimaryPillButton(
            text = stringResource(R.string.profile_save),
            enabled = unlocked && agreed,
            loading = saving,
            onClick = onAccept,
        )
        TextButton(
            onClick = onBack,
            enabled = !saving,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(text = stringResource(R.string.auth_back), color = OnboardingMuted)
        }
        Spacer(Modifier.height(16.dp))
    }
}
