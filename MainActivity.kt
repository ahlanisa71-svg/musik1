package com.glassplayer.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.glassplayer.app.ui.AppRoot
import com.glassplayer.app.ui.GlassTheme
import com.glassplayer.app.ui.SplashScreen
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {

    private val viewModel: MusicViewModel by viewModels()
    private val openUpdateChecker = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        openUpdateChecker.value = intent.getBooleanExtra(EXTRA_OPEN_UPDATER, false)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            GlassTheme {
                // Splash memudar dulu sampai hilang, baru Beranda dibuat dan memudar masuk.
                // Keduanya tidak pernah tampil bersamaan, supaya aman dan tidak patah.
                var showApp by remember { mutableStateOf(false) }
                val fade = remember { Animatable(1f) }
                LaunchedEffect(Unit) {
                    delay(1600)
                    // Tunggu daftar lagu selesai dimuat (maksimal 2 detik) supaya Beranda tidak tampil kosong dulu.
                    withTimeoutOrNull(2000) {
                        snapshotFlow { viewModel.allSongs.isNotEmpty() }.first { it }
                    }
                    fade.animateTo(0f, tween(250))
                    showApp = true
                    fade.animateTo(1f, tween(450))
                }
                Box(Modifier.fillMaxSize().graphicsLayer { alpha = fade.value }) {
                    if (!showApp) {
                        SplashScreen()
                    } else {
                        AppRoot(
                            vm = viewModel,
                            revealed = true,
                            openUpdateChecker = openUpdateChecker.value,
                            onUpdateCheckerOpened = {
                                openUpdateChecker.value = false
                                intent.removeExtra(EXTRA_OPEN_UPDATER)
                            },
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openUpdateChecker.value = intent.getBooleanExtra(EXTRA_OPEN_UPDATER, false)
    }

    companion object {
        const val EXTRA_OPEN_UPDATER = "com.glassplayer.app.OPEN_UPDATER"
    }
}
