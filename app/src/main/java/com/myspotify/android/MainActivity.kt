package com.myspotify.android

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.myspotify.android.ui.MainViewModel
import com.myspotify.android.ui.screens.LibraryScreen
import com.myspotify.android.ui.screens.NowPlayingScreen
import com.myspotify.android.ui.screens.SearchScreen
import com.myspotify.android.ui.screens.WebPlayerScreen
import com.myspotify.android.ui.theme.MySpotifyTheme

class MainActivity : ComponentActivity() {

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        setContent {
            MySpotifyTheme {
                MySpotifyApp()
            }
        }
    }
}

private enum class NavTab(val label: String) {
    HOME("Início"),
    SEARCH("Buscar"),
    LIBRARY("Biblioteca"),
    NOW_PLAYING("Letras")
}

@Composable
private fun MySpotifyApp(viewModel: MainViewModel = viewModel()) {
    var selectedTab by remember { mutableStateOf(NavTab.HOME) }

    Scaffold(
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == NavTab.HOME,
                    onClick = { selectedTab = NavTab.HOME },
                    icon = { Icon(Icons.Default.Home, contentDescription = null) },
                    label = { Text(NavTab.HOME.label) }
                )
                NavigationBarItem(
                    selected = selectedTab == NavTab.SEARCH,
                    onClick = { selectedTab = NavTab.SEARCH },
                    icon = { Icon(Icons.Default.Search, contentDescription = null) },
                    label = { Text(NavTab.SEARCH.label) }
                )
                NavigationBarItem(
                    selected = selectedTab == NavTab.LIBRARY,
                    onClick = { selectedTab = NavTab.LIBRARY },
                    icon = { Icon(Icons.Default.LibraryMusic, contentDescription = null) },
                    label = { Text(NavTab.LIBRARY.label) }
                )
                NavigationBarItem(
                    selected = selectedTab == NavTab.NOW_PLAYING,
                    onClick = { selectedTab = NavTab.NOW_PLAYING },
                    icon = { Icon(Icons.Default.MusicNote, contentDescription = null) },
                    label = { Text(NavTab.NOW_PLAYING.label) }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                NavTab.HOME -> WebPlayerScreen(engine = viewModel.engine)
                NavTab.SEARCH -> SearchScreen(
                    viewModel = viewModel,
                    onOpenTrack = { track ->
                        viewModel.engine.openTrack(track.id)
                        selectedTab = NavTab.HOME
                    }
                )
                NavTab.LIBRARY -> LibraryScreen(
                    viewModel = viewModel,
                    onOpenPlaylist = { pl ->
                        viewModel.engine.openPlaylist(pl.id)
                        selectedTab = NavTab.HOME
                    },
                    onOpenTrack = { track ->
                        viewModel.engine.openTrack(track.id)
                        selectedTab = NavTab.HOME
                    },
                    onRequestLogin = {
                        viewModel.engine.openLogin()
                        selectedTab = NavTab.HOME
                    }
                )
                NavTab.NOW_PLAYING -> NowPlayingScreen(viewModel = viewModel)
            }
        }
    }
}
