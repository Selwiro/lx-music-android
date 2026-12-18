package com.selwiro.lxmusic.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.selwiro.lxmusic.R
import com.selwiro.lxmusic.feature.player.PlayerViewModel
import com.selwiro.lxmusic.ui.components.MiniPlayerBar
import com.selwiro.lxmusic.ui.navigation.TopLevelDestination
import com.selwiro.lxmusic.ui.screens.mine.MineScreen
import com.selwiro.lxmusic.ui.screens.player.PlayerScreen
import com.selwiro.lxmusic.ui.screens.player.QueueScreen
import com.selwiro.lxmusic.ui.screens.search.SearchScreen
import com.selwiro.lxmusic.ui.screens.source.CustomSourcesScreen

private const val CUSTOM_SOURCES_ROUTE = "custom_sources"
private const val PLAYER_ROUTE = "player"
private const val QUEUE_ROUTE = "queue"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LxMusicApp() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val currentDestination = TopLevelDestination.entries.firstOrNull { it.route == currentRoute }
        ?: if (currentRoute == null) TopLevelDestination.Search else null
    val isTopLevel = currentDestination != null
    val playerViewModel: PlayerViewModel = hiltViewModel()
    val playbackState by playerViewModel.state.collectAsStateWithLifecycle()
    val titleRes = currentDestination?.labelRes ?: when (currentRoute) {
        PLAYER_ROUTE -> R.string.player_title
        QUEUE_ROUTE -> R.string.queue_title
        CUSTOM_SOURCES_ROUTE -> R.string.custom_sources_title
        else -> R.string.app_name
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(text = stringResource(titleRes))
                },
                navigationIcon = {
                    if (!isTopLevel) {
                        IconButton(onClick = { navController.navigateUp() }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.navigate_back),
                            )
                        }
                    }
                },
            )
        },
        bottomBar = {
            if (isTopLevel) {
                Column {
                    MiniPlayerBar(
                        state = playbackState,
                        onTogglePlayPause = playerViewModel::togglePlayPause,
                        onPlayPrevious = playerViewModel::playPrevious,
                        onPlayNext = playerViewModel::playNext,
                        onOpenPlayer = {
                            navController.navigate(PLAYER_ROUTE) {
                                launchSingleTop = true
                            }
                        },
                    )
                    NavigationBar {
                        TopLevelDestination.entries.forEach { destination ->
                            NavigationBarItem(
                                selected = destination == currentDestination,
                                onClick = {
                                    navController.navigate(destination.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = destination.icon,
                                        contentDescription = null,
                                    )
                                },
                                label = { Text(text = stringResource(destination.labelRes)) },
                            )
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = TopLevelDestination.Search.route,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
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
                        )
                        else -> PlaceholderScreen(destination = destination)
                    }
                }
            }
            composable(route = CUSTOM_SOURCES_ROUTE) {
                CustomSourcesScreen()
            }
            composable(route = PLAYER_ROUTE) {
                PlayerScreen(
                    state = playbackState,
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
                )
            }
            composable(route = QUEUE_ROUTE) {
                QueueScreen(
                    state = playbackState,
                    onPlayIndex = playerViewModel::playAt,
                )
            }
        }
    }
}

@Composable
private fun PlaceholderScreen(destination: TopLevelDestination) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(96.dp)
                .background(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = destination.icon,
                contentDescription = null,
                modifier = Modifier.size(40.dp),
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = stringResource(R.string.m0_placeholder),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

private val TopLevelDestination.icon: ImageVector
    get() = when (this) {
        TopLevelDestination.Search -> Icons.Default.Search
        TopLevelDestination.Songlist -> Icons.AutoMirrored.Filled.List
        TopLevelDestination.Leaderboard -> Icons.Default.Star
        TopLevelDestination.Mine -> Icons.Default.Person
    }
