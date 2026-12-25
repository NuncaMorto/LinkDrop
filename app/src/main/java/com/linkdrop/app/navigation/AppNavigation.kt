package com.linkdrop.app.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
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
    val route: Any,
    val label: String,
    val icon: ImageVector
) {
    HOME(HomeRoute, "Baixar", Icons.Rounded.DownloadForOffline),
    GALLERY(GalleryRoute, "Galeria", Icons.Rounded.PhotoLibrary),
    SETTINGS(SettingsRoute, "Ajustes", Icons.Rounded.Settings)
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

    val bottomPadding = PaddingValues(bottom = if (showBottomToolbar) 92.dp else 0.dp)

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
                composable<HomeRoute> {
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
                composable<GalleryRoute> {
                    GalleryScreen(
                        viewModel = galleryViewModel,
                        onOpenViewer = { id -> navController.navigate(ViewerRoute(id)) },
                        bottomContentPadding = bottomPadding
                    )
                }
                composable<SettingsRoute> {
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
                composable<ViewerRoute> { entry ->
                    val args = entry.toRoute<ViewerRoute>()
                    MediaViewerScreen(
                        recordId = args.recordId,
                        onBack = { navController.popBackStack() }
                    )
                }
                composable<LoginRoute> { entry ->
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

            // Floating M3 Expressive Navigation Toolbar
            if (showBottomToolbar) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(bottom = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    HorizontalFloatingToolbar(
                        expanded = true,
                        colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors(),
                        content = {
                            TopTab.entries.forEach { tab ->
                                val selected = when (tab) {
                                    TopTab.HOME -> isHome
                                    TopTab.GALLERY -> isGallery
                                    TopTab.SETTINGS -> isSettings
                                }
                                IconButton(
                                    onClick = {
                                        navController.navigate(tab.route) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    colors = if (selected) {
                                        IconButtonDefaults.filledIconButtonColors(
                                            containerColor = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                        )
                                    } else {
                                        IconButtonDefaults.iconButtonColors()
                                    }
                                ) {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = tab.label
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
                        ?: "Uma nova versão do LinkDrop foi publicada no seu repositório GitHub."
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
