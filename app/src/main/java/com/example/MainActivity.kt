package com.example

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AppScreen
import com.example.ui.GameViewModel
import com.example.ui.screens.GameScreen
import com.example.ui.screens.MenuScreen
import com.example.ui.theme.LightWarTheme

class MainActivity : ComponentActivity() {

    private val viewModel: GameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LightWarTheme {
                // Force clean RTL direction for crisp Arabic layout consistency
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    val currentScreen by viewModel.currentScreen.collectAsStateWithLifecycle()
                    val settings by viewModel.settings.collectAsStateWithLifecycle()
                    val hudState by viewModel.hudState.collectAsStateWithLifecycle()

                    // Keep screen awake during active AR camera gameplay
                    DisposableEffect(currentScreen) {
                        if (currentScreen == AppScreen.GAME) {
                            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        } else {
                            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        }
                        onDispose {
                            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        }
                    }

                    when (currentScreen) {
                        AppScreen.MENU -> MenuScreen(
                            settings = settings,
                            onSelectMode = viewModel::selectMode,
                            onStartGame = viewModel::startGame,
                            onSoundChanged = viewModel::setSoundEnabled,
                            onVibrationChanged = viewModel::setVibrationEnabled,
                            onDurationChanged = viewModel::setRoundDuration,
                            onLaserColorChanged = viewModel::setLaserColor,
                        )
                        AppScreen.GAME -> GameScreen(
                            hudState = hudState,
                            settings = settings,
                            onViewportChanged = viewModel::updateViewportSize,
                            onTargetsDetected = viewModel::onRealTargetsUpdated,
                            onFire = viewModel::fireAt,
                            onReload = viewModel::startReload,
                            onToggleSound = viewModel::toggleSound,
                            onPlayAgain = { viewModel.startGame(hudState.mode) },
                            onBackToMenu = viewModel::returnToMenu,
                        )
                    }
                }
            }
        }
    }
}
