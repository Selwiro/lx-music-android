package com.selwiro.lxmusic.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.PermanentDrawerSheet
import androidx.compose.material3.PermanentNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.selwiro.lxmusic.R
import com.selwiro.lxmusic.data.playback.PlaybackState
import com.selwiro.lxmusic.feature.player.PlayerViewModel
import com.selwiro.lxmusic.ui.components.MiniPlayerBar
import com.selwiro.lxmusic.ui.components.ScreenHeader
import com.selwiro.lxmusic.ui.navigation.TopLevelDestination
import com.selwiro.lxmusic.ui.screens.library.FavoritesScreen
import com.selwiro.lxmusic.ui.screens.library.RecentScreen
import com.selwiro.lxmusic.ui.screens.library.UserPlaylistsScreen
import com.selwiro.lxmusic.ui.screens.leaderboard.LeaderboardScreen
import com.selwiro.lxmusic.ui.screens.lyrics.LyricsScreen
import com.selwiro.lxmusic.ui.screens.mine.MineScreen
import com.selwiro.lxmusic.ui.screens.player.PlayerScreen
import com.selwiro.lxmusic.ui.screens.player.QueueScreen
import com.selwiro.lxmusic.ui.screens.search.SearchScreen
import com.selwiro.lxmusic.ui.screens.settings.SettingsScreen
import com.selwiro.lxmusic.ui.screens.songlist.SonglistScreen
import com.selwiro.lxmusic.ui.screens.source.CustomSourcesScreen
import com.selwiro.lxmusic.ui.theme.AppBackground

private const val CUSTOM_SOURCES_ROUTE = "custom_sources"
private const val SETTINGS_ROUTE = "settings"
private const val PLAYER_ROUTE = "player"
private const val LYRICS_ROUTE = "player/lyrics"
private const val QUEUE_ROUTE = "queue"
private const val FAVORITES_ROUTE = "library/favorites"
private const val RECENT_ROUTE = "library/recent"
private const val PLAYLISTS_ROUTE = "library/playlists"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LxMusicApp(windowSizeClass: WindowSizeClass) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val currentDestination = TopLevelDestination.entries.firstOrNull { it.route == currentRoute }
        ?: if (currentRoute == null) TopLevelDestination.Search else null
    val isTopLevel = currentDestination != null
    val widthSizeClass = windowSizeClass.widthSizeClass
    val playerViewModel: PlayerViewModel = hiltViewModel()
    val playbackState by playerViewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var notificationPermissionRequested by rememberSaveable { mutableStateOf(false) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { }
    LaunchedEffect(playbackState.isPlaying) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            playbackState.isPlaying &&
            !notificationPermissionRequested &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionRequested = true
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    val showTopBar = currentDestination == null &&
        currentRoute != PLAYER_ROUTE &&
        currentRoute != LYRICS_ROUTE
    val titleRes = when (currentRoute) {
        CUSTOM_SOURCES_ROUTE -> R.string.custom_sources_title
        SETTINGS_ROUTE -> R.string.settings_title
        QUEUE_ROUTE -> R.string.queue_title
        PLAYER_ROUTE -> R.string.player_title
        LYRICS_ROUTE -> R.string.lyrics_title
        FAVORITES_ROUTE -> R.string.mine_feature_favorites
        RECENT_ROUTE -> R.string.mine_feature_recent
        PLAYLISTS_ROUTE -> R.string.mine_feature_playlists
        else -> R.string.app_name
    }

    AppBackground {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                if (showTopBar) {
                    TopAppBar(
                        title = {
                            Text(
                                text = stringResource(titleRes),
                                fontWeight = FontWeight.SemiBold,
                            )
                        },
                        navigationIcon = {
                            IconButton(onClick = { navController.navigateUp() }) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.navigate_back),
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = Color.Transparent,
                            scrolledContainerColor = Color.Transparent,
                        ),
                    )
                }
            },
            bottomBar = {
                if (isTopLevel && widthSizeClass == WindowWidthSizeClass.Compact) {
                    Column {
                        if (playbackState.currentTrack != null) {
                            MiniPlayerBar(
                                state = playbackState,
                                onTogglePlayPause = playerViewModel::togglePlayPause,
                                onOpenPlayer = {
                                    navController.navigate(PLAYER_ROUTE) {
                                        launchSingleTop = true
                                    }
                                },
                            )
                        }
                        AppBottomNavigation(
                            selectedDestination = currentDestination,
                            onSelectDestination = navController::navigateToTopLevel,
                        )
                    }
                }
            },
        ) { innerPadding ->
            val contentModifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
            if (isTopLevel && widthSizeClass != WindowWidthSizeClass.Compact) {
                AdaptiveTopLevelContent(
                    navController = navController,
                    selectedDestination = currentDestination,
                    playbackState = playbackState,
                    playerViewModel = playerViewModel,
                    widthSizeClass = widthSizeClass,
                    modifier = contentModifier.navigationBarsPadding(),
                )
            } else {
                AppNavHost(
                    navController = navController,
                    playbackState = playbackState,
                    playerViewModel = playerViewModel,
                    widePlayer = widthSizeClass == WindowWidthSizeClass.Expanded,
                    modifier = contentModifier,
                )
            }
        }
    }
}

@Composable
private fun AdaptiveTopLevelContent(
    navController: NavHostController,
    selectedDestination: TopLevelDestination?,
    playbackState: PlaybackState,
    playerViewModel: PlayerViewModel,
    widthSizeClass: WindowWidthSizeClass,
    modifier: Modifier = Modifier,
) {
    if (widthSizeClass == WindowWidthSizeClass.Expanded) {
        PermanentNavigationDrawer(
            drawerContent = {
                AppNavigationDrawer(
                    selectedDestination = selectedDestination,
                    onSelectDestination = navController::navigateToTopLevel,
                )
            },
            modifier = modifier,
        ) {
            AppMainColumn(
                navController = navController,
                playbackState = playbackState,
                playerViewModel = playerViewModel,
                widePlayer = true,
                modifier = Modifier.fillMaxSize(),
            )
        }
    } else {
        Row(modifier = modifier) {
            AppNavigationRail(
                selectedDestination = selectedDestination,
                onSelectDestination = navController::navigateToTopLevel,
            )
            AppMainColumn(
                navController = navController,
                playbackState = playbackState,
                playerViewModel = playerViewModel,
                widePlayer = false,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun AppMainColumn(
    navController: NavHostController,
    playbackState: PlaybackState,
    playerViewModel: PlayerViewModel,
    widePlayer: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        AppNavHost(
            navController = navController,
            playbackState = playbackState,
            playerViewModel = playerViewModel,
            widePlayer = widePlayer,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        )
        if (playbackState.currentTrack != null) {
            MiniPlayerBar(
                state = playbackState,
                onTogglePlayPause = playerViewModel::togglePlayPause,
                onOpenPlayer = {
                    navController.navigate(PLAYER_ROUTE) {
                        launchSingleTop = true
                    }
                },
            )
        }
    }
}

@Composable
private fun AppNavHost(
    navController: NavHostController,
    playbackState: PlaybackState,
    playerViewModel: PlayerViewModel,
    widePlayer: Boolean,
    modifier: Modifier = Modifier,
) {
    NavHost(
        navController = navController,
        startDestination = TopLevelDestination.Search.route,
        modifier = modifier,
    ) {
        TopLevelDestination.entries.forEach { destination ->
            composable(route = destination.route) {
                when (destination) {
                    TopLevelDestination.Search -> SearchScreen()
                    TopLevelDestination.Mine -> MineScreen(
                        onOpenCustomSources = {
                            navController.navigate(CUSTOM_SOURCES_ROUTE) {
                                launchSingleTop = true
                            }
                        },
                        onOpenFavorites = {
                            navController.navigate(FAVORITES_ROUTE) {
                                launchSingleTop = true
                            }
                        },
                        onOpenRecent = {
                            navController.navigate(RECENT_ROUTE) {
                                launchSingleTop = true
                            }
                        },
                        onOpenPlaylists = {
                            navController.navigate(PLAYLISTS_ROUTE) {
                                launchSingleTop = true
                            }
                        },
                        onOpenSettings = {
                            navController.navigate(SETTINGS_ROUTE) {
                                launchSingleTop = true
                            }
                        },
                    )
                    TopLevelDestination.Leaderboard -> LeaderboardScreen()
                    TopLevelDestination.Songlist -> SonglistScreen()
                    else -> PlaceholderScreen(destination = destination)
                }
            }
        }
        composable(route = CUSTOM_SOURCES_ROUTE) {
            CustomSourcesScreen()
        }
        composable(route = SETTINGS_ROUTE) {
            SettingsScreen(
                onOpenCustomSources = {
                    navController.navigate(CUSTOM_SOURCES_ROUTE) {
                        launchSingleTop = true
                    }
                },
            )
        }
        composable(route = FAVORITES_ROUTE) {
            FavoritesScreen()
        }
        composable(route = RECENT_ROUTE) {
            RecentScreen()
        }
        composable(route = PLAYLISTS_ROUTE) {
            UserPlaylistsScreen()
        }
        composable(route = PLAYER_ROUTE) {
            PlayerScreen(
                state = playbackState,
                onBack = { navController.navigateUp() },
                onTogglePlayPause = playerViewModel::togglePlayPause,
                onPlayPrevious = playerViewModel::playPrevious,
                onPlayNext = playerViewModel::playNext,
                onToggleShuffle = playerViewModel::toggleShuffle,
                onCycleRepeatMode = playerViewModel::cycleRepeatMode,
                onOpenQueue = {
                    navController.navigate(QUEUE_ROUTE) {
                        launchSingleTop = true
                    }
                },
                onOpenLyrics = {
                    navController.navigate(LYRICS_ROUTE) {
                        launchSingleTop = true
                    }
                },
                wideLayout = widePlayer,
            )
        }
        composable(route = LYRICS_ROUTE) {
            LyricsScreen(onBack = { navController.navigateUp() })
        }
        composable(route = QUEUE_ROUTE) {
            QueueScreen(
                state = playbackState,
                onPlayIndex = playerViewModel::playAt,
            )
        }
    }
}

@Composable
private fun AppBottomNavigation(
    selectedDestination: TopLevelDestination?,
    onSelectDestination: (TopLevelDestination) -> Unit,
) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 0.dp,
    ) {
        TopLevelDestination.entries.forEach { destination ->
            val selected = destination == selectedDestination
            NavigationBarItem(
                selected = selected,
                onClick = { onSelectDestination(destination) },
                icon = {
                    Icon(
                        imageVector = destination.icon,
                        contentDescription = null,
                    )
                },
                label = {
                    Text(
                        text = stringResource(destination.labelRes),
                        fontWeight = if (selected) {
                            FontWeight.SemiBold
                        } else {
                            FontWeight.Normal
                        },
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            )
        }
    }
}

@Composable
private fun AppNavigationRail(
    selectedDestination: TopLevelDestination?,
    onSelectDestination: (TopLevelDestination) -> Unit,
) {
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxHeight(),
    ) {
        Spacer(modifier = Modifier.height(8.dp))
        TopLevelDestination.entries.forEach { destination ->
            val selected = destination == selectedDestination
            NavigationRailItem(
                selected = selected,
                onClick = { onSelectDestination(destination) },
                icon = {
                    Icon(
                        imageVector = destination.icon,
                        contentDescription = null,
                    )
                },
                label = {
                    Text(
                        text = stringResource(destination.labelRes),
                        fontWeight = if (selected) {
                            FontWeight.SemiBold
                        } else {
                            FontWeight.Normal
                        },
                        maxLines = 1,
                    )
                },
                alwaysShowLabel = true,
            )
        }
    }
}

@Composable
private fun AppNavigationDrawer(
    selectedDestination: TopLevelDestination?,
    onSelectDestination: (TopLevelDestination) -> Unit,
) {
    PermanentDrawerSheet(
        drawerContainerColor = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.width(280.dp),
    ) {
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
        )
        Spacer(modifier = Modifier.height(8.dp))
        TopLevelDestination.entries.forEach { destination ->
            val selected = destination == selectedDestination
            NavigationDrawerItem(
                label = {
                    Text(
                        text = stringResource(destination.labelRes),
                        fontWeight = if (selected) {
                            FontWeight.SemiBold
                        } else {
                            FontWeight.Normal
                        },
                    )
                },
                selected = selected,
                onClick = { onSelectDestination(destination) },
                icon = {
                    Icon(
                        imageVector = destination.icon,
                        contentDescription = null,
                    )
                },
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
            )
        }
    }
}

private fun NavHostController.navigateToTopLevel(destination: TopLevelDestination) {
    navigate(destination.route) {
        popUpTo(graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
private fun PlaceholderScreen(
    destination: TopLevelDestination,
    modifier: Modifier = Modifier,
) {
    val subtitleRes = when (destination) {
        TopLevelDestination.Songlist -> R.string.songlist_subtitle
        TopLevelDestination.Leaderboard -> R.string.leaderboard_subtitle
        else -> R.string.search_screen_subtitle
    }
    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 24.dp, vertical = 12.dp),
    ) {
        ScreenHeader(
            title = stringResource(destination.labelRes),
            subtitle = stringResource(subtitleRes),
        )
        Spacer(modifier = Modifier.height(28.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(32.dp))
                .background(
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.primaryContainer,
                            MaterialTheme.colorScheme.tertiaryContainer,
                        ),
                    ),
                )
                .padding(24.dp),
        ) {
            Column {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = destination.icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(36.dp),
                    )
                }
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = stringResource(R.string.coming_soon_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.coming_soon_body),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.80f),
                )
            }
        }
    }
}

private val TopLevelDestination.icon: ImageVector
    get() = when (this) {
        TopLevelDestination.Search -> Icons.Default.Search
        TopLevelDestination.Songlist -> Icons.AutoMirrored.Filled.List
        TopLevelDestination.Leaderboard -> Icons.Default.Star
        TopLevelDestination.Mine -> Icons.Default.Person
    }
