package `in`.devh.mymusic

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import dagger.hilt.android.AndroidEntryPoint
import `in`.devh.mymusic.data.local.SettingsDataStore
import `in`.devh.mymusic.player.MusicController
import `in`.devh.mymusic.ui.album.AlbumDetailScreen
import `in`.devh.mymusic.ui.home.HomeScreen
import `in`.devh.mymusic.ui.navigation.Screen
import `in`.devh.mymusic.ui.playlists.PlaylistsScreen
import `in`.devh.mymusic.ui.player.FullPlayer
import `in`.devh.mymusic.ui.player.MiniPlayer
import `in`.devh.mymusic.ui.playlists.PlaylistDetailScreen
import `in`.devh.mymusic.ui.search.SearchScreen
import `in`.devh.mymusic.ui.settings.SettingsScreen
import `in`.devh.mymusic.ui.theme.MyMusicTheme
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var musicController: MusicController

    @Inject
    lateinit var settingsDataStore: SettingsDataStore

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        // Handle permission result if needed
        if (!isGranted) {
            // User denied permission, app will still work but no notifications
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Request notification permission for Android 13+ (API 33+)
        requestNotificationPermission()

        setContent {
            val settings by settingsDataStore.settingsFlow.collectAsState(
                initial = `in`.devh.mymusic.data.local.AppSettings()
            )

            val isDarkTheme = when (settings.themeMode) {
                "light" -> false
                "dark" -> true
                else -> isSystemInDarkTheme()
            }

            MyMusicTheme(darkTheme = isDarkTheme) {
                val navController = rememberNavController()
                val scaffoldState = rememberBottomSheetScaffoldState(
                    bottomSheetState = rememberStandardBottomSheetState(
                        skipHiddenState = false
                    )
                )
                val scope = rememberCoroutineScope()
                val musicState by musicController.musicState.collectAsState()

                // Poll for progress updates
                LaunchedEffect(Unit) {
                    while (true) {
                        musicController.updateProgress()
                        kotlinx.coroutines.delay(1000)
                    }
                }

                BottomSheetScaffold(
                    scaffoldState = scaffoldState,
                    sheetContent = {
                        Box(modifier = Modifier.fillMaxSize()) {
                            FullPlayer(
                                musicController = musicController,
                                onCollapse = {
                                    scope.launch { scaffoldState.bottomSheetState.partialExpand() }
                                }
                            )
                        }
                    },
                    sheetPeekHeight = if (musicState.currentSong != null) 64.dp else 0.dp,
                    sheetDragHandle = null
                ) { innerPadding ->
                    Scaffold(
                        modifier = Modifier.padding(innerPadding),
                        bottomBar = {
                            Column {
                                // Mini Player
                                if (scaffoldState.bottomSheetState.targetValue == SheetValue.PartiallyExpanded
                                    && musicState.currentSong != null) {
                                    MiniPlayer(
                                        musicController = musicController,
                                        onClick = { scope.launch { scaffoldState.bottomSheetState.expand() } }
                                    )
                                }

                                // Bottom Navigation
                                BottomNavigation(navController = navController)
                            }
                        }
                    ) { contentPadding ->
                        NavigationGraph(
                            navController = navController,
                            musicController = musicController,
                            modifier = Modifier.padding(contentPadding),
                            onExpandPlayer = {
                                scope.launch { scaffoldState.bottomSheetState.expand() }
                            }
                        )
                    }
                }
            }
        }
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            when {
                ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED -> {
                    // Permission already granted
                }
                else -> {
                    // Request permission
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        }
    }
}

@Composable
fun BottomNavigation(navController: NavHostController) {
    val items = listOf(
        BottomNavItem("Home", Icons.Default.Home, Screen.Home.route),
        BottomNavItem("Search", Icons.Default.Search, Screen.Search.route),
        BottomNavItem("Playlists", Icons.Default.LibraryMusic, Screen.Playlists.route),
        BottomNavItem("Settings", Icons.Default.Settings, Screen.Settings.route)
    )

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    NavigationBar {
        items.forEach { item ->
            NavigationBarItem(
                icon = { Icon(item.icon, contentDescription = item.title) },
                label = { Text(item.title) },
                selected = currentRoute == item.route,
                onClick = {
                    navController.navigate(item.route) {
                        popUpTo(navController.graph.startDestinationId) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            )
        }
    }
}

@Composable
fun NavigationGraph(
    navController: NavHostController,
    musicController: MusicController,
    modifier: Modifier = Modifier,
    onExpandPlayer: () -> Unit
) {
    NavHost(
        navController = navController,
        startDestination = Screen.Home.route,
        modifier = modifier
    ) {
        composable(Screen.Home.route) {
            HomeScreen(
                onSongClick = { song ->
                    musicController.playSong(song)
                    onExpandPlayer()
                },
                onAddToQueue = { song ->
                    musicController.addSongToQueue(song)
                }
            )
        }

        composable(Screen.Search.route) {
            SearchScreen(
                onSongClick = { song ->
                    musicController.playSong(song)
                    onExpandPlayer()
                },
                onAlbumClick = { albumId ->
                    navController.navigate(Screen.AlbumDetail.createRoute(albumId))
                },
                onAddToQueue = { song ->
                    musicController.addSongToQueue(song)
                }
            )
        }

        composable(Screen.Playlists.route) {
            PlaylistsScreen(
                onPlaylistClick = { playlistId ->
                    navController.navigate(Screen.PlaylistDetail.createRoute(playlistId))
                },
                onSongClick = { song ->
                    musicController.playSong(song)
                    onExpandPlayer()
                }
            )
        }

        composable(Screen.Settings.route) {
            SettingsScreen()
        }

        composable(
            route = Screen.PlaylistDetail.route,
            arguments = listOf(
                androidx.navigation.navArgument("playlistId") {
                    type = androidx.navigation.NavType.LongType
                }
            )
        ) { backStackEntry ->
            val playlistId = backStackEntry.arguments?.getLong("playlistId") ?: 0L
            PlaylistDetailScreen(
                playlistId = playlistId,
                musicController = musicController,
                onBack = { navController.popBackStack() },
                onExpandPlayer = onExpandPlayer
            )
        }

        composable(
            route = Screen.AlbumDetail.route,
            arguments = listOf(
                androidx.navigation.navArgument("albumId") {
                    type = androidx.navigation.NavType.StringType
                }
            )
        ) { backStackEntry ->
            val albumId = backStackEntry.arguments?.getString("albumId") ?: ""
            AlbumDetailScreen(
                albumId = albumId,
                musicController = musicController,
                onBack = { navController.popBackStack() },
                onExpandPlayer = onExpandPlayer
            )
        }

        composable(Screen.Queue.route) {
            // QueueScreen implementation
        }
    }
}

data class BottomNavItem(
    val title: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val route: String
)
