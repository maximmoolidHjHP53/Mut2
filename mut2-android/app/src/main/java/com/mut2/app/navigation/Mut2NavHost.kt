package com.mut2.app.navigation

import androidx.compose.runtime.SideEffect
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.graphics.graphicsLayer
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import com.mut2.app.messages.ui.ConversationScreen
import com.mut2.app.messages.ui.MessagesScreen

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import coil3.compose.AsyncImage
import java.io.File
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import com.mut2.app.diagnosis.Mut2DiagnosisScreen
import com.mut2.app.feature.home.HomeScreen
import com.mut2.core.ui.cache.Mut2StartupCache
import com.mut2.core.ui.components.Mut2Avatar
import com.mut2.core.ui.components.Mut2ScreenScaffold
import com.mut2.core.ui.diagnosis.CrashVault
import com.mut2.core.ui.theme.Mut2Black
import com.mut2.core.ui.theme.Mut2Dimens
import com.mut2.feature.create.ui.CreatePostRoute
import com.mut2.feature.profile.ui.ProfileRoute
import com.mut2.feature.profile.ui.PublicUserProfileScreen
import com.mut2.feature.feed.viewmodel.FeedViewModel
import com.mut2.feature.profile.viewmodel.ProfileViewModel

private fun galleryPermissions(): Array<String> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO)
    } else {
        arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

private fun hasGalleryPermissions(context: Context): Boolean =
    galleryPermissions().all { context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }

@Composable
fun Mut2App(
    authViewModel: com.mut2.feature.auth.viewmodel.AuthViewModel = hiltViewModel(),
) {
    val activeUid by com.mut2.feature.auth.data.AuthSessionTracker.uid.collectAsState()
    SideEffect {
        com.mut2.feature.auth.data.AuthSessionTracker.onSessionChanged(
            com.mut2.feature.auth.data.AuthSessionTracker.currentUid()
        )
    }
    val profileViewModel: ProfileViewModel = hiltViewModel(key = "profile_$activeUid")
    val feedViewModel: FeedViewModel = hiltViewModel(key = "feed_$activeUid")
    val context = LocalContext.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val profileState by profileViewModel.state.collectAsState()

    var diagnosisOpen by remember { mutableStateOf(CrashVault.getLastCrash(context) != null) }
    var inspectingUserId by remember { mutableStateOf<String?>(null) }
    val followGraph by feedViewModel.followGraph.collectAsState()

    val mediaPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { _ -> }

    // Record cold-start timing, refresh live profile, and auto-prompt for Photos & Videos permission if not granted
    LaunchedEffect(Unit) {
        Mut2StartupCache.markFirstFrameReady()
        profileViewModel.refresh()
        if (!hasGalleryPermissions(context)) {
            mediaPermissionLauncher.launch(galleryPermissions())
        }
    }

    // Persist live profile avatar & username into local startup cache for instant 0ms load next launch
    LaunchedEffect(profileState.username, profileState.avatarUrl) {
        if (profileState.username.isNotBlank() || profileState.avatarUrl != null) {
            Mut2StartupCache.saveProfileSnapshot(context, profileState.username, profileState.avatarUrl, profileState.backgroundUrl, profileState.backgroundType, activeUid)
        }
    }

    val effectiveAvatarUrl = profileState.avatarUrl ?: remember(activeUid) { Mut2StartupCache.getCachedAvatarUrl(context, activeUid) }
    val effectiveUsername = profileState.username.ifBlank { remember(activeUid) { Mut2StartupCache.getCachedUsername(context, activeUid) } }

    if (diagnosisOpen) {
        Mut2DiagnosisScreen(onClose = { diagnosisOpen = false })
        return
    }

    inspectingUserId?.let { targetUid ->
        PublicUserProfileScreen(
            targetUserId = targetUid,
            viewModel = profileViewModel,
            isFollowing = targetUid in followGraph.followingIds,
            isFollowerOfMe = targetUid in followGraph.followerIds,
            onToggleFollow = { shouldFollow ->
                feedViewModel.toggleFollowUser(targetUid, shouldFollow) {
                    profileViewModel.refresh()
                }
            },
            onBack = { inspectingUserId = null },
        )
        return
    }

    fun navigateTo(destination: Mut2Destination) {
        if (destination == Mut2Destination.Profile) {
            profileViewModel.refresh()
        }
        navController.navigate(destination.route) {
            popUpTo(navController.graph.startDestinationId) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    var backgroundedAtMs by remember { mutableLongStateOf(0L) }
    var resumeRefreshing by remember { mutableStateOf(false) }
    val resumeAlpha by animateFloatAsState(
        targetValue = if (resumeRefreshing) 0.92f else 1f,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "resumeAlpha",
    )
    val resumeScale by animateFloatAsState(
        targetValue = if (resumeRefreshing) 0.988f else 1f,
        animationSpec = tween(durationMillis = 340, easing = FastOutSlowInEasing),
        label = "resumeScale",
    )

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    backgroundedAtMs = System.currentTimeMillis()
                    profileViewModel.setOnlineStatus(false)
                }
                Lifecycle.Event.ON_START -> {
                    profileViewModel.setOnlineStatus(true)
                    val awayMs = if (backgroundedAtMs > 0L) System.currentTimeMillis() - backgroundedAtMs else 0L
                    if (awayMs >= 15_000L) {
                        resumeRefreshing = true
                        profileViewModel.refresh()
                        feedViewModel.triggerFeedRefresh()
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(resumeRefreshing) {
        if (resumeRefreshing) {
            delay(550L)
            resumeRefreshing = false
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (currentRoute?.startsWith("chat/") != true) Mut2BottomBar(
                currentRoute = currentRoute,
                avatarUrl = effectiveAvatarUrl,
                username = effectiveUsername,
                isOnline = profileState.isOnline,
                onSelect = { navigateTo(it) },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .padding(innerPadding)
                .graphicsLayer {
                    alpha = resumeAlpha
                    scaleX = resumeScale
                    scaleY = resumeScale
                },
        ) {
        NavHost(
            navController = navController,
            startDestination = Mut2Destination.Home.route,
            modifier = Modifier.fillMaxSize(),
        ) {
            composable(Mut2Destination.Home.route) {
                HomeScreen(
                    onCreateClick = { navigateTo(Mut2Destination.Create) },
                    onNotificationsClick = { diagnosisOpen = true },
                    onOpenUserProfile = { clickedUid ->
                        if (clickedUid == profileState.userId) {
                            navigateTo(Mut2Destination.Profile)
                        } else {
                            inspectingUserId = clickedUid
                        }
                    },
                    onFollowChanged = { profileViewModel.refresh() },
                    selfUsername = effectiveUsername,
                    selfAvatarUrl = effectiveAvatarUrl,
                )
            }
            composable(Mut2Destination.Profile.route) {
                ProfileRoute(
                    onCreateClick = { navigateTo(Mut2Destination.Create) },
                    viewModel = profileViewModel,
                )
            }
            composable(Mut2Destination.Create.route) {
                CreatePostRoute(
                    onClose = { navController.popBackStack() },
                    onPostPublished = {
                        profileViewModel.refresh()
                        feedViewModel.triggerFeedRefresh()
                        navigateTo(Mut2Destination.Home)
                    },
                )
            }
            composable(
                Mut2Destination.Messages.route,
                enterTransition = { slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(280)) + fadeIn(tween(280)) },
                exitTransition = { slideOutHorizontally(targetOffsetX = { -it / 3 }, animationSpec = tween(280)) + fadeOut(tween(280)) },
                popEnterTransition = { slideInHorizontally(initialOffsetX = { -it / 3 }, animationSpec = tween(280)) + fadeIn(tween(280)) },
                popExitTransition = { slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(280)) + fadeOut(tween(280)) },
            ) {
                MessagesScreen(
                    selfUsername = effectiveUsername,
                    selfAvatarUrl = effectiveAvatarUrl,
                    onBack = { navController.popBackStack() },
                    onOpen = { peerId -> navController.navigate("chat/$peerId") },
                )
            }
            composable(
                "chat/{peerId}",
                enterTransition = { slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(280)) + fadeIn(tween(280)) },
                exitTransition = { slideOutHorizontally(targetOffsetX = { -it / 3 }, animationSpec = tween(280)) + fadeOut(tween(280)) },
                popEnterTransition = { slideInHorizontally(initialOffsetX = { -it / 3 }, animationSpec = tween(280)) + fadeIn(tween(280)) },
                popExitTransition = { slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(280)) + fadeOut(tween(280)) },
            ) {
                ConversationScreen(onBack = { navController.popBackStack() }, onOpenProfile = { uid -> inspectingUserId = uid })
            }
            Mut2Destination.tabs
                .filter { it != Mut2Destination.Home && it != Mut2Destination.Profile && it != Mut2Destination.Messages }
                .forEach { destination ->
                    composable(destination.route) {
                        TabShell(destination)
                    }
                }
        }
        androidx.compose.animation.AnimatedVisibility(
            visible = resumeRefreshing,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(300)),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            androidx.compose.material3.LinearProgressIndicator(
                color = Color(0xFF0095F6),
                trackColor = Color.Transparent,
                modifier = Modifier.fillMaxWidth().height(2.dp),
            )
        }
        }
    }
}

@Composable
private fun Mut2BottomBar(
    currentRoute: String?,
    avatarUrl: String?,
    username: String,
    isOnline: Boolean = true,
    onSelect: (Mut2Destination) -> Unit,
) {
    val context = LocalContext.current
    val avatarRequest = remember(avatarUrl) {
        avatarUrl?.takeIf { it.isNotBlank() }?.let { url ->
            val model: Any = if (url.startsWith("/")) File(url) else url
            ImageRequest.Builder(context)
                .data(model)
                .size(96, 96)
                .allowHardware(true)
                .crossfade(false)
                .build()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Mut2Black),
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
                        val ringModifier = if (selected) {
                            Modifier.border(1.5.dp, Color.White, CircleShape)
                        } else {
                            Modifier
                        }
                      Box(modifier = Modifier.size(Mut2Dimens.BottomIconSize + 4.dp), contentAlignment = Alignment.Center) {
                        Mut2Avatar(
                            size = Mut2Dimens.BottomIconSize,
                            modifier = ringModifier,
                        ) {
                            if (avatarRequest != null) {
                                AsyncImage(
                                    model = avatarRequest,
                                    contentDescription = stringResource(destination.labelRes),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize().clip(CircleShape),
                                )
                            } else {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = username.firstOrNull()?.uppercaseChar()?.toString() ?: "M",
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(Mut2Black)
                                .padding(1.5.dp)
                                .clip(CircleShape)
                                .background(if (isOnline) Color(0xFF30D158) else Color(0xFF8E8E93)),
                        )
                      }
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
        Box(
            modifier = Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars),
        )
    }
}

@Composable
private fun TabShell(destination: Mut2Destination) {
    Mut2ScreenScaffold(applyInnerPadding = false) {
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
}
