package `in`.devh.mymusic

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.BottomSheetScaffold
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.rememberBottomSheetScaffoldState
import androidx.compose.material3.rememberStandardBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import dagger.hilt.android.AndroidEntryPoint
import `in`.devh.mymusic.player.MusicController
import `in`.devh.mymusic.ui.home.HomeScreen
import `in`.devh.mymusic.ui.player.FullPlayer
import `in`.devh.mymusic.ui.player.MiniPlayer
import `in`.devh.mymusic.ui.theme.MyMusicTheme
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var musicController: MusicController

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyMusicTheme {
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
                    Box(modifier = Modifier.padding(innerPadding)) {
                        HomeScreen(
                            onSongClick = { song ->
                                musicController.playSong(song)
                                scope.launch { scaffoldState.bottomSheetState.expand() }
                            },
                            onAddToQueue = { song ->
                                musicController.addSongToQueue(song)
                            }
                        )
                        
                        if (scaffoldState.bottomSheetState.targetValue == androidx.compose.material3.SheetValue.PartiallyExpanded 
                            && musicState.currentSong != null) {
                             Box(modifier = Modifier.align(Alignment.BottomCenter)) {
                                 MiniPlayer(
                                     musicController = musicController,
                                     onClick = { scope.launch { scaffoldState.bottomSheetState.expand() } }
                                 )
                             }
                        }
                    }
                }
            }
        }
    }
}
