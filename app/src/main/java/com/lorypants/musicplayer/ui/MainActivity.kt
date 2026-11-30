package com.lorypants.musicplayer.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lorypants.musicplayer.data.di.MusicPlayerContainer
import com.lorypants.musicplayer.data.playback.MusicPlaybackService
import com.lorypants.musicplayer.ui.screens.LibraryRootScreen
import com.lorypants.musicplayer.ui.theme.MusicPlayerTheme
import com.lorypants.musicplayer.ui.viewmodel.LibraryViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MusicPlayerTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    MusicPlayerApp()
                }
            }
        }
    }

    override fun onDestroy() {
        if (isFinishing) {
            val stopIntent = Intent(this, MusicPlaybackService::class.java).apply {
                action = MusicPlaybackService.ACTION_STOP_SERVICE
            }
            startService(stopIntent)
        }
        super.onDestroy()
    }
}

@Composable
fun MusicPlayerApp() {
    val context = LocalContext.current.applicationContext

    val viewModel: LibraryViewModel = viewModel(
        factory = remember {
            val container = MusicPlayerContainer(context)
            LibraryViewModel.Factory(
                musicCatalogPort = container.musicCatalogPort,
                libraryPreferencesPort = container.libraryPreferencesPort,
                audioPlaybackPort = container.audioPlaybackPort,
                sortPreferencesPort = container.sortPreferencesPort,
                playTrackFromListUseCase = container.playTrackFromListUseCase,
                manageQueueUseCase = container.manageQueueUseCase,
                toggleFavoriteUseCase = container.toggleFavoriteUseCase,
                managePlaylistUseCase = container.managePlaylistUseCase
            )
        }
    )

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            try {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
                context.contentResolver.takePersistableUriPermission(uri, flags)
            } catch (_: Exception) {
            }
            viewModel.selectFolder(uri.toString())
        }
    }

    val permissionsToRequest = remember {
        val permissions = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions.add(Manifest.permission.READ_MEDIA_AUDIO)
            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            permissions.add(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
        permissions.toTypedArray()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        viewModel.ensureLibraryLoaded()
    }

    LaunchedEffect(Unit) {
        val hasPermissions = permissionsToRequest.all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }
        if (hasPermissions) {
            viewModel.ensureLibraryLoaded()
        } else {
            permissionLauncher.launch(permissionsToRequest)
        }
    }

    LibraryRootScreen(
        viewModel = viewModel,
        onPickFolderClick = { folderPickerLauncher.launch(null) }
    )
}
