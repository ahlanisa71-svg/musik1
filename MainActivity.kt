package com.glassplayer.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import com.glassplayer.app.ui.AppTheme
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
                // Aplikasi dibuat langsung di bawah splash, jadi lagu dan foto latar sudah siap
                // saat splash memudar. Splash tidak membungkus aplikasi, hanya menutupinya.
                var splashDone by remember { mutableStateOf(false) }
                val splashAlpha = remember { Animatable(1f) }
                LaunchedEffect(Unit) {
                    delay(1600)
                    withTimeoutOrNull(2500) {
                        snapshotFlow {
                            viewModel.allSongs.isNotEmpty() &&
                                (AppTheme.backgroundImageUri.isNullOrBlank() || AppTheme.pureBlackActive || AppTheme.backgroundLoaded)
                        }.first { it }
                    }
                    splashDone = true
                    AppTheme.splashGone = true
                    splashAlpha.animateTo(0f, tween(450))
                }
                Box(Modifier.fillMaxSize()) {
                    AppRoot(
                        vm = viewModel,
                        revealed = splashDone,
                        openUpdateChecker = openUpdateChecker.value,
                        onUpdateCheckerOpened = {
                            openUpdateChecker.value = false
                            intent.removeExtra(EXTRA_OPEN_UPDATER)
                        },
                    )
                    if (splashAlpha.value > 0f) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .graphicsLayer { alpha = splashAlpha.value }
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = {},
                                ),
                        ) { SplashScreen() }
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
