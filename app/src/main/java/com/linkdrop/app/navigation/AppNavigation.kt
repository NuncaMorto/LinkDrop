package com.linkdrop.app.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.linkdrop.app.domain.model.SocialPlatform
import com.linkdrop.app.feature.gallery.GalleryScreen
import com.linkdrop.app.feature.gallery.GalleryViewModel
import com.linkdrop.app.feature.gallery.MediaViewerScreen
import com.linkdrop.app.feature.home.HomeScreen
import com.linkdrop.app.feature.home.HomeViewModel
import com.linkdrop.app.feature.sessions.SessionWebViewScreen
import com.linkdrop.app.feature.settings.SettingsScreen
import com.linkdrop.app.feature.settings.SettingsViewModel
import kotlinx.serialization.Serializable

@Serializable
data object HomeRoute

@Serializable
data object GalleryRoute

@Serializable
data object SettingsRoute

@Serializable
data class ViewerRoute(val recordId: Long)

@Serializable
data class LoginRoute(val platformName: String, val retryHomeOnSuccess: Boolean = false)

private enum class TopTab(
    val index: Int,
    val route: Any,
    val label: String,
    val icon: ImageVector
) {
    HOME(0, HomeRoute, "Baixar", Icons.Rounded.DownloadForOffline),
    GALLERY(1, GalleryRoute, "Galeria", Icons.Rounded.PhotoLibrary),
    SETTINGS(2, SettingsRoute, "Ajustes", Icons.Rounded.Settings)
}

private fun NavDestination?.topTabIndex(): Int? = when {
    this == null -> null
    hasRoute<HomeRoute>() -> TopTab.HOME.index
    hasRoute<GalleryRoute>() -> TopTab.GALLERY.index
    hasRoute<SettingsRoute>() -> TopTab.SETTINGS.index
    else -> null
}

private fun AnimatedContentTransitionScope<NavBackStackEntry>.tabEnterTransition(): EnterTransition {
    val from = initialState.destination.topTabIndex()
    val to = targetState.destination.topTabIndex()
    if (from != null && to != null && from != to) {
        val forward = to > from
        return slideInHorizontally(
            animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
            initialOffsetX = { width ->
                val offset = (width * 0.14f).toInt()
                if (forward) offset else -offset
            }
        ) + fadeIn(
            animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
        ) + scaleIn(
            initialScale = 0.97f,
            animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing)
        )
    }
    return fadeIn(animationSpec = tween(220, easing = FastOutSlowInEasing))
}

private fun AnimatedContentTransitionScope<NavBackStackEntry>.tabExitTransition(): ExitTransition {
    val from = initialState.destination.topTabIndex()
    val to = targetState.destination.topTabIndex()
    if (from != null && to != null && from != to) {
        val forward = to > from
        return slideOutHorizontally(
            animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
            targetOffsetX = { width ->
                val offset = (width * 0.10f).toInt()
                if (forward) -offset else offset
            }
        ) + fadeOut(
            animationSpec = tween(durationMillis = 170, easing = FastOutSlowInEasing)
        ) + scaleOut(
            targetScale = 0.98f,
            animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing)
        )
    }
    return fadeOut(animationSpec = tween(170, easing = FastOutSlowInEasing))
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LinkDropAppRoot(
    incomingSharedText: String?,
    onConsumeSharedText: () -> Unit
) {
    val navController = rememberNavController()
    val homeViewModel: HomeViewModel = hiltViewModel()
    val galleryViewModel: GalleryViewModel = hiltViewModel()
    val settingsViewModel: SettingsViewModel = hiltViewModel()

    val settingsUi by settingsViewModel.uiState.collectAsState()
    val prefs by settingsViewModel.preferences.collectAsState()
    var dismissedUpdateTag by remember { mutableStateOf<String?>(null) }

    // Silent update check on startup (throttled to every 6 hours)
    LaunchedEffect(prefs.autoCheckUpdates) {
        if (prefs.autoCheckUpdates) {
            val sixHours = 6L * 60L * 60L * 1000L
            if (System.currentTimeMillis() - prefs.lastUpdateCheckMillis >= sixHours) {
                settingsViewModel.checkForAppUpdate(silent = true)
            }
        }
    }

    // Forward Android Share Sheet links directly to HomeScreen
    LaunchedEffect(incomingSharedText) {
        if (!incomingSharedText.isNullOrBlank()) {
            navController.navigate(HomeRoute) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
            homeViewModel.handleIncomingSharedText(incomingSharedText)
            onConsumeSharedText()
        }
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val isHome = currentDestination == null || currentDestination.hasRoute<HomeRoute>()
    val isGallery = currentDestination?.hasRoute<GalleryRoute>() == true
    val isSettings = currentDestination?.hasRoute<SettingsRoute>() == true
    val showBottomToolbar = isHome || isGallery || isSettings

    val bottomPadding = PaddingValues(bottom = if (showBottomToolbar) 94.dp else 0.dp)

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            NavHost(
                navController = navController,
                startDestination = HomeRoute,
                modifier = Modifier.fillMaxSize()
            ) {
                composable<HomeRoute>(
                    enterTransition = { tabEnterTransition() },
                    exitTransition = { tabExitTransition() },
                    popEnterTransition = { tabEnterTransition() },
                    popExitTransition = { tabExitTransition() }
                ) {
                    HomeScreen(
                        viewModel = homeViewModel,
                        onOpenLogin = { platform ->
                            navController.navigate(
                                LoginRoute(platformName = platform.name, retryHomeOnSuccess = true)
                            )
                        },
                        bottomContentPadding = bottomPadding
                    )
                }
                composable<GalleryRoute>(
                    enterTransition = { tabEnterTransition() },
                    exitTransition = { tabExitTransition() },
                    popEnterTransition = { tabEnterTransition() },
                    popExitTransition = { tabExitTransition() }
                ) {
                    GalleryScreen(
                        viewModel = galleryViewModel,
                        onOpenViewer = { id -> navController.navigate(ViewerRoute(id)) },
                        bottomContentPadding = bottomPadding
                    )
                }
                composable<SettingsRoute>(
                    enterTransition = { tabEnterTransition() },
                    exitTransition = { tabExitTransition() },
                    popEnterTransition = { tabEnterTransition() },
                    popExitTransition = { tabExitTransition() }
                ) {
                    SettingsScreen(
                        viewModel = settingsViewModel,
                        onOpenLogin = { platform ->
                            navController.navigate(
                                LoginRoute(platformName = platform.name, retryHomeOnSuccess = false)
                            )
                        },
                        bottomContentPadding = bottomPadding
                    )
                }
                composable<ViewerRoute>(
                    enterTransition = {
                        fadeIn(tween(240, easing = FastOutSlowInEasing)) +
                            scaleIn(initialScale = 0.92f, animationSpec = tween(260, easing = FastOutSlowInEasing))
                    },
                    exitTransition = {
                        fadeOut(tween(180)) + scaleOut(targetScale = 0.95f, animationSpec = tween(200))
                    },
                    popEnterTransition = { fadeIn(tween(220)) },
                    popExitTransition = {
                        fadeOut(tween(190, easing = FastOutSlowInEasing)) +
                            scaleOut(targetScale = 0.93f, animationSpec = tween(210, easing = FastOutSlowInEasing))
                    }
                ) { entry ->
                    val args = entry.toRoute<ViewerRoute>()
                    MediaViewerScreen(
                        recordId = args.recordId,
                        onBack = { navController.popBackStack() }
                    )
                }
                composable<LoginRoute>(
                    enterTransition = {
                        slideInVertically(tween(280, easing = FastOutSlowInEasing)) { it / 6 } +
                            fadeIn(tween(220))
                    },
                    exitTransition = { fadeOut(tween(180)) },
                    popEnterTransition = { fadeIn(tween(200)) },
                    popExitTransition = {
                        slideOutVertically(tween(220, easing = FastOutSlowInEasing)) { it / 6 } +
                            fadeOut(tween(180))
                    }
                ) { entry ->
                    val args = entry.toRoute<LoginRoute>()
                    val platform = runCatching { SocialPlatform.valueOf(args.platformName) }
                        .getOrDefault(SocialPlatform.INSTAGRAM)
                    SessionWebViewScreen(
                        platform = platform,
                        onSessionCaptured = {
                            navController.popBackStack()
                            if (args.retryHomeOnSuccess) {
                                homeViewModel.retryAfterLogin()
                            }
                        },
                        onBack = { navController.popBackStack() }
                    )
                }
            }

            // Floating M3 Expressive Navigation Toolbar with animated active pill
            AnimatedVisibility(
                visible = showBottomToolbar,
                enter = fadeIn(tween(200)) + slideInVertically(tween(240)) { it / 2 },
                exit = fadeOut(tween(160)) + slideOutVertically(tween(200)) { it / 2 },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 14.dp)
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    HorizontalFloatingToolbar(
                        expanded = true,
                        colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors(),
                        content = {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TopTab.entries.forEach { tab ->
                                    val selected = when (tab) {
                                        TopTab.HOME -> isHome
                                        TopTab.GALLERY -> isGallery
                                        TopTab.SETTINGS -> isSettings
                                    }
                                    ExpressiveFloatingNavTab(
                                        tab = tab,
                                        selected = selected,
                                        onClick = {
                                            if (!selected) {
                                                navController.navigate(tab.route) {
                                                    popUpTo(navController.graph.findStartDestination().id) {
                                                        saveState = true
                                                    }
                                                    launchSingleTop = true
                                                    restoreState = true
                                                }
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    )
                }
            }
        }
    }

    // Global update prompt when a newer GitHub Release is detected automatically
    val pendingRelease = settingsUi.availableRelease
    if (pendingRelease != null && pendingRelease.tagName != dismissedUpdateTag && !isSettings) {
        AlertDialog(
            onDismissRequest = { dismissedUpdateTag = pendingRelease.tagName },
            title = { Text("Atualização v${pendingRelease.versionName} disponível") },
            text = {
                Text(
                    pendingRelease.changelog.takeIf { it.isNotBlank() }?.take(280)
                        ?: "Uma nova versão do LinkDrop foi publicada no GitHub."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    dismissedUpdateTag = pendingRelease.tagName
                    navController.navigate(SettingsRoute) {
                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                    settingsViewModel.downloadAvailableUpdate()
                }) {
                    Text("Baixar e instalar")
                }
            },
            dismissButton = {
                TextButton(onClick = { dismissedUpdateTag = pendingRelease.tagName }) {
                    Text("Depois")
                }
            }
        )
    }
}

@Composable
private fun ExpressiveFloatingNavTab(
    tab: TopTab,
    selected: Boolean,
    onClick: () -> Unit
) {
    val containerColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "navTabBg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onPrimaryContainer
        },
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "navTabFg"
    )
    val interactionSource = remember { MutableInteractionSource() }

    Surface(
        shape = CircleShape,
        color = containerColor,
        contentColor = contentColor,
        modifier = Modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 44.dp)
            .clip(CircleShape)
            .semantics {
                role = Role.Tab
                this.selected = selected
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (selected) 16.dp else 12.dp,
                vertical = 10.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = tab.icon,
                contentDescription = tab.label,
                modifier = Modifier.size(22.dp)
            )
            AnimatedVisibility(
                visible = selected,
                enter = fadeIn(tween(180)) + expandHorizontally(tween(220, easing = FastOutSlowInEasing)),
                exit = fadeOut(tween(120)) + shrinkHorizontally(tween(180, easing = FastOutSlowInEasing))
            ) {
                Text(
                    text = tab.label,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1
                )
            }
        }
    }
}
