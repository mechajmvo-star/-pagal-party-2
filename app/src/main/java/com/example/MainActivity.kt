package com.example

import android.opengl.GLSurfaceView
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.game.model.ScreenRoute
import com.example.game.viewmodel.GameViewModel
import com.example.ui.screens.*
import com.example.ui.theme.PagalPartyTheme
import com.example.ui.theme.PartyNavy
import com.example.ui.theme.PartyYellow

class MainActivity : ComponentActivity() {

    private val viewModel: GameViewModel by viewModels()
    private var glView: GLSurfaceView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemBars()

        setContent {
            PagalPartyTheme {
                val screen by viewModel.screen.collectAsStateWithLifecycle()
                val profile by viewModel.profile.collectAsStateWithLifecycle()
                val selectedMode by viewModel.selectedMode.collectAsStateWithLifecycle()
                val selectedLevel by viewModel.selectedLevel.collectAsStateWithLifecycle()
                val selectedDifficulty by viewModel.selectedDifficulty.collectAsStateWithLifecycle()
                val hud by viewModel.hud.collectAsStateWithLifecycle()
                val matchResult by viewModel.matchResult.collectAsStateWithLifecycle()
                val toast by viewModel.toastMessage.collectAsStateWithLifecycle()

                BackHandler(enabled = screen != ScreenRoute.LOBBY) {
                    viewModel.goBack()
                }

                var showGlSurface by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) {
                    withFrameNanos { }
                    showGlSurface = true
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF159CF7))
                ) {
                    // Persistent hardware-accelerated OpenGL ES 2.0 3D World!
                    if (showGlSurface) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { ctx ->
                                GLSurfaceView(ctx).apply {
                                    setEGLContextClientVersion(2)
                                    setEGLConfigChooser(8, 8, 8, 0, 16, 0)
                                    preserveEGLContextOnPause = true
                                    setRenderer(viewModel.renderer)
                                    renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                                    glView = this
                                }
                            },
                            onRelease = { view ->
                                view.onPause()
                                if (glView === view) glView = null
                            }
                        )
                    }

                    // Active screen UI overlay
                    when (screen) {
                        ScreenRoute.LOBBY -> LobbyOverlay(viewModel, profile, selectedMode, selectedLevel, selectedDifficulty)
                        ScreenRoute.PLAYING -> GameHudOverlay(viewModel, hud, profile.settings, matchResult)
                        ScreenRoute.GAME_MODES -> GameModesScreen(viewModel, selectedMode, selectedDifficulty)
                        ScreenRoute.LEVEL_SELECT -> LevelSelectScreen(viewModel, profile)
                        ScreenRoute.CUSTOMIZE -> CustomizeScreen(viewModel, profile)
                        ScreenRoute.SHOP -> ShopScreen(viewModel, profile)
                        ScreenRoute.DAILY_REWARDS -> DailyRewardsScreen(viewModel, profile)
                        ScreenRoute.PROFILE -> ProfileScreen(viewModel, profile)
                        ScreenRoute.LEADERBOARD -> LeaderboardScreen(viewModel, profile)
                        ScreenRoute.SETTINGS -> SettingsScreen(viewModel, profile)
                        ScreenRoute.MULTIPLAYER -> MultiplayerLanScreen(viewModel, profile)
                    }

                    // Toast Notification Banner
                    AnimatedVisibility(
                        visible = toast != null,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .windowInsetsPadding(WindowInsets.navigationBars)
                            .padding(bottom = 22.dp)
                    ) {
                        Text(
                            toast ?: "",
                            style = MaterialTheme.typography.titleMedium,
                            color = PartyYellow,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(PartyNavy.copy(alpha = 0.92f))
                                .border(2.dp, PartyYellow, RoundedCornerShape(50))
                                .padding(horizontal = 18.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }

    private fun hideSystemBars() {
        window.decorView.post {
            val ctrl = WindowCompat.getInsetsController(window, window.decorView)
            ctrl.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            ctrl.hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    override fun onResume() {
        super.onResume()
        glView?.onResume()
        viewModel.audio.startMusic()
    }

    override fun onPause() {
        super.onPause()
        glView?.onPause()
        viewModel.audio.stopMusic()
    }
}
