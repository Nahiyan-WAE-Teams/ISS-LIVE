package com.example.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.AppContainer
import com.example.R
import com.example.core.designsystem.IssTokens
import com.example.core.designsystem.LocalIssColors
import com.example.core.designsystem.OrbitalBackdrop
import com.example.feature.live.ui.FullscreenPlayerScreen
import com.example.feature.live.ui.LiveScreen
import com.example.feature.live.viewmodel.LiveViewModel
import com.example.feature.settings.ui.SettingsScreen
import com.example.feature.settings.viewmodel.SettingsViewModel
import com.example.feature.sources.ui.SourcesScreen
import com.example.feature.sources.viewmodel.SourcesViewModel

private data class TopLevelDestination(
    val route: Any,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val topLevelDestinations = listOf(
    TopLevelDestination(
        route = LiveRoute,
        labelRes = R.string.nav_live,
        selectedIcon = Icons.Rounded.LiveTv,
        unselectedIcon = Icons.Outlined.LiveTv,
        testTag = "nav_live"
    ),
    TopLevelDestination(
        route = SourcesRoute,
        labelRes = R.string.nav_sources,
        selectedIcon = Icons.Rounded.Sensors,
        unselectedIcon = Icons.Outlined.Sensors,
        testTag = "nav_sources"
    ),
    TopLevelDestination(
        route = SettingsRoute,
        labelRes = R.string.nav_settings,
        selectedIcon = Icons.Rounded.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_settings"
    )
)

@Composable
fun IssNavHost(
    container: AppContainer,
    modifier: Modifier = Modifier
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    val isFullscreen = currentDestination?.hasRoute<FullscreenRoute>() == true

    val liveViewModel: LiveViewModel = viewModel(
        factory = LiveViewModel.Factory(
            streamRepository = container.streamRepository,
            playbackManager = container.playbackManager,
            networkMonitor = container.networkMonitor
        )
    )
    val sourcesViewModel: SourcesViewModel = viewModel(
        factory = SourcesViewModel.Factory(
            streamRepository = container.streamRepository,
            playbackManager = container.playbackManager,
            networkMonitor = container.networkMonitor
        )
    )
    val settingsViewModel: SettingsViewModel = viewModel(
        factory = SettingsViewModel.Factory(
            preferencesRepository = container.userPreferencesRepository,
            playbackManager = container.playbackManager
        )
    )

    val navigateTopLevel: (Any) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    OrbitalBackdrop(modifier = modifier) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = !isFullscreen && maxWidth >= 600.dp

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (isFullscreen) Modifier else Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
                    )
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (useRail) {
                        val issColors = LocalIssColors.current
                        Surface(
                            modifier = Modifier
                                .padding(start = 12.dp, top = 12.dp, bottom = 12.dp)
                                .fillMaxHeight(),
                            shape = RoundedCornerShape(IssTokens.DockRadius),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, issColors.highlightRim.copy(alpha = 0.45f))
                        ) {
                            NavigationRail(
                                containerColor = Color.Transparent,
                                modifier = Modifier.padding(vertical = 8.dp)
                            ) {
                                topLevelDestinations.forEach { dest ->
                                    val selected = currentDestination?.hasRoute(dest.route::class) == true
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { navigateTopLevel(dest.route) },
                                        modifier = Modifier.testTag(dest.testTag),
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = stringResource(dest.labelRes)
                                            )
                                        },
                                        label = { Text(stringResource(dest.labelRes)) },
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    )
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = LiveRoute,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            composable<LiveRoute> {
                                val uiState by liveViewModel.uiState.collectAsStateWithLifecycle()
                                val surfaceHost by liveViewModel.surfaceHost.collectAsStateWithLifecycle()
                                LiveScreen(
                                    uiState = uiState,
                                    surfaceHost = surfaceHost,
                                    onTogglePlayPause = liveViewModel::togglePlayPause,
                                    onToggleMute = liveViewModel::toggleMute,
                                    onRetry = liveViewModel::retry,
                                    onOpenFullscreen = { navController.navigate(FullscreenRoute) },
                                    onSelectSource = liveViewModel::selectAndPlaySource,
                                    onOpenAllSources = { navigateTopLevel(SourcesRoute) },
                                    onOpenSettings = { navigateTopLevel(SettingsRoute) }
                                )
                            }

                            composable<SourcesRoute> {
                                val uiState by sourcesViewModel.uiState.collectAsStateWithLifecycle()
                                SourcesScreen(
                                    uiState = uiState,
                                    onSelectSource = { sourceId ->
                                        sourcesViewModel.selectSource(sourceId)
                                        navigateTopLevel(LiveRoute)
                                    },
                                    onRefresh = sourcesViewModel::refreshSources
                                )
                            }

                            composable<SettingsRoute> {
                                val uiState by settingsViewModel.uiState.collectAsStateWithLifecycle()
                                SettingsScreen(
                                    uiState = uiState,
                                    onSelectBackend = settingsViewModel::setPlaybackBackend,
                                    onSelectQuality = settingsViewModel::setPreferredQuality,
                                    onSetAutoplay = settingsViewModel::setAutoplayOnLaunch,
                                    onSetAutoReconnect = settingsViewModel::setAutoReconnectEnabled,
                                    onSelectTheme = settingsViewModel::setThemePreference
                                )
                            }

                            composable<FullscreenRoute> {
                                val uiState by liveViewModel.uiState.collectAsStateWithLifecycle()
                                val surfaceHost by liveViewModel.surfaceHost.collectAsStateWithLifecycle()
                                FullscreenPlayerScreen(
                                    uiState = uiState,
                                    surfaceHost = surfaceHost,
                                    onTogglePlayPause = liveViewModel::togglePlayPause,
                                    onToggleMute = liveViewModel::toggleMute,
                                    onRetry = liveViewModel::retry,
                                    onExitFullscreen = { navController.popBackStack() }
                                )
                            }
                        }
                    }
                }

                if (!isFullscreen && !useRail) {
                    FloatingBubbleBottomDock(
                        currentDestination = currentDestination,
                        onNavigate = navigateTopLevel,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(horizontal = 18.dp, vertical = 12.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FloatingBubbleBottomDock(
    currentDestination: NavDestination?,
    onNavigate: (Any) -> Unit,
    modifier: Modifier = Modifier
) {
    val issColors = LocalIssColors.current
    val dockShape = RoundedCornerShape(IssTokens.DockRadius)
    val rimBrush = Brush.linearGradient(
        colors = listOf(
            issColors.highlightRim.copy(alpha = 0.7f),
            issColors.subtleBorder.copy(alpha = 0.9f)
        )
    )

    Surface(
        modifier = modifier
            .widthIn(max = 460.dp)
            .fillMaxWidth()
            .shadow(
                elevation = 16.dp,
                shape = dockShape,
                ambientColor = Color.Black.copy(alpha = 0.5f),
                spotColor = Color.Black.copy(alpha = 0.45f)
            ),
        shape = dockShape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, rimBrush)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            topLevelDestinations.forEach { dest ->
                val selected = currentDestination?.hasRoute(dest.route::class) == true
                val pillShape = RoundedCornerShape(24.dp)
                val bg by animateColorAsState(
                    targetValue = if (selected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        Color.Transparent
                    },
                    animationSpec = tween(200),
                    label = "dockItemBg"
                )
                val fg by animateColorAsState(
                    targetValue = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    animationSpec = tween(200),
                    label = "dockItemFg"
                )
                val interactionSource = remember { MutableInteractionSource() }

                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag(dest.testTag)
                        .clip(pillShape)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = ripple(),
                            role = Role.Tab,
                            onClick = { onNavigate(dest.route) }
                        ),
                    shape = pillShape,
                    color = bg,
                    border = if (selected) {
                        BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))
                    } else {
                        null
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                            contentDescription = stringResource(dest.labelRes),
                            tint = fg,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(dest.labelRes),
                            style = MaterialTheme.typography.labelLarge,
                            color = fg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
