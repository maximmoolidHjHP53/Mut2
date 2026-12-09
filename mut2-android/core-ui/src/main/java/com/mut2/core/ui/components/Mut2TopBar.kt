package com.mut2.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mut2.core.ui.R
import com.mut2.core.ui.theme.Mut2Badge
import com.mut2.core.ui.theme.Mut2Dimens
import com.mut2.core.ui.theme.Mut2TextPrimary
import com.mut2.core.ui.theme.Mut2TextStyles

@Composable
fun Mut2TopBar(
    hasNotifications: Boolean,
    onCreateClick: () -> Unit,
    onNotificationsClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(Mut2Dimens.TopBarHeight)
            .padding(horizontal = Mut2Dimens.TopBarHorizontalPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_mut2_plus),
            contentDescription = stringResource(R.string.tab_create),
            tint = Mut2TextPrimary,
            modifier = Modifier
                .size(Mut2Dimens.TopBarIconSize)
                .clickable(onClick = onCreateClick),
        )

        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.app_name),
                style = Mut2TextStyles.BrandTitle,
            )
            Icon(
                painter = painterResource(R.drawable.ic_mut2_chevron_down),
                contentDescription = null,
                tint = Mut2TextPrimary,
                modifier = Modifier
                    .padding(start = 4.dp)
                    .size(Mut2Dimens.TopBarChevronSize),
            )
        }

        Box(modifier = Modifier.size(Mut2Dimens.TopBarIconSize)) {
            Icon(
                painter = painterResource(R.drawable.ic_mut2_heart_outline),
                contentDescription = stringResource(R.string.cd_notifications),
                tint = Mut2TextPrimary,
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(onClick = onNotificationsClick),
            )
            if (hasNotifications) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(Mut2Dimens.BadgeSize)
                        .clip(CircleShape)
                        .background(Mut2Badge),
                )
            }
        }
    }
}
