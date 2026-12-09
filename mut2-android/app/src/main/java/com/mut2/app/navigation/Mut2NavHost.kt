package com.mut2.app.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.mut2.app.feature.home.HomeScreen
import com.mut2.core.ui.components.Mut2Avatar
import com.mut2.core.ui.components.Mut2SystemBarsWrapper
import com.mut2.core.ui.theme.Mut2Dimens

@Composable
fun Mut2App() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    fun navigateTo(destination: Mut2Destination) {
        navController.navigate(destination.route) {
            popUpTo(navController.graph.startDestinationId) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        // Scaffold must not add its own system-bar padding: the wrapper and the bottom bar handle insets.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            Mut2BottomBar(
                currentRoute = currentRoute,
                onSelect = { navigateTo(it) },
            )
        },
    ) { innerPadding ->
        // Top, left and right (status bar, cutout, horizontal bars) are padded here.
        // The bottom is padded by the bottom bar via innerPadding.
        Mut2SystemBarsWrapper(applyBottom = false) {
            NavHost(
                navController = navController,
                startDestination = Mut2Destination.Home.route,
                modifier = Modifier.padding(innerPadding),
            ) {
                composable(Mut2Destination.Home.route) {
                    HomeScreen(
                        stories = emptyList(),
                        posts = emptyList(),
                        hasNotifications = false,
                        onCreateClick = { navigateTo(Mut2Destination.Create) },
                        onNotificationsClick = {},
                    )
                }
                composable(Mut2Destination.Create.route) {
                    TabShell(Mut2Destination.Create)
                }
                Mut2Destination.tabs
                    .filter { it != Mut2Destination.Home }
                    .forEach { destination ->
                        composable(destination.route) {
                            TabShell(destination)
                        }
                    }
            }
        }
    }
}

@Composable
private fun Mut2BottomBar(
    currentRoute: String?,
    onSelect: (Mut2Destination) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(Mut2Dimens.BottomBarHeight),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Mut2Destination.tabs.forEach { destination ->
                val selected = currentRoute == destination.route
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable { onSelect(destination) },
                    contentAlignment = Alignment.Center,
                ) {
                    if (destination == Mut2Destination.Profile) {
                        Mut2Avatar(size = Mut2Dimens.BottomIconSize)
                    } else {
                        val selectedRes = destination.selectedIconRes
                        val iconRes = if (selected && selectedRes != null) selectedRes else destination.iconRes
                        Icon(
                            painter = painterResource(iconRes),
                            contentDescription = stringResource(destination.labelRes),
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(Mut2Dimens.BottomIconSize),
                        )
                    }
                }
            }
        }
        // Reserve space for the gesture pill / 3-button bar so the tabs sit above it.
        Box(
            modifier = Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars),
        )
    }
}

@Composable
private fun TabShell(destination: Mut2Destination) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(destination.labelRes),
            style = MaterialTheme.typography.headlineMedium,
        )
    }
}
