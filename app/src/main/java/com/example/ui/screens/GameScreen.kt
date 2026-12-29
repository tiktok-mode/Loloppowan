package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.CenterFocusWeak
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.GameHudState
import com.example.data.GameMode
import com.example.data.GameSettings
import com.example.data.RoundResult
import com.example.data.TargetBox
import com.example.ui.camera.CameraArPreview
import com.example.ui.camera.hasFlashSupport
import com.example.ui.components.ArOverlayCanvas
import com.example.ui.theme.CoralPulse
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DeepSlate
import com.example.ui.theme.GlassObsidian
import com.example.ui.theme.HudNumberStyle
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidNavy

@Composable
fun GameScreen(
    hudState: GameHudState,
    settings: GameSettings,
    onViewportChanged: (Float, Float) -> Unit,
    onTargetsDetected: (List<TargetBox>) -> Unit,
    onFire: (Float?, Float?) -> Unit,
    onReload: () -> Unit,
    onToggleSound: () -> Unit,
    onPlayAgain: () -> Unit,
    onBackToMenu: () -> Unit,
) {
    BackHandler { onBackToMenu() }

    val context = LocalContext.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionRequestedOnce by remember { mutableStateOf(false) }
    var useFrontCamera by remember { mutableStateOf(false) }
    var torchEnabled by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    val flashSupported = remember(context) { hasFlashSupport(context) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
        permissionRequestedOnce = true
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val accentColor = settings.laserColor.beamColor

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidNavy)
            .onSizeChanged { size ->
                onViewportChanged(size.width.toFloat(), size.height.toFloat())
            }
    ) {
        if (!hasCameraPermission) {
            CameraPermissionView(
                showSettingsShortcut = permissionRequestedOnce,
                accentColor = accentColor,
                onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                onOpenSettings = {
                    val intent = Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null),
                    )
                    context.startActivity(intent)
                },
                onBack = onBackToMenu,
            )
            return@Box
        }

        // 1. Live Real Camera Feed (with ML Kit Pose & Face detection in AR_PEOPLE mode)
        if (cameraError == null) {
            CameraArPreview(
                modifier = Modifier.fillMaxSize(),
                enablePersonTracking = hudState.mode == GameMode.AR_PEOPLE && !hudState.isGameOver,
                useFrontCamera = useFrontCamera,
                torchEnabled = torchEnabled,
                onTargetsDetected = onTargetsDetected,
                onCameraError = { err -> cameraError = err },
            )
        } else {
            CameraErrorFallback(
                accentColor = accentColor,
                onRetry = { cameraError = null },
                onBack = onBackToMenu,
            )
        }

        // 2. Tap-anywhere fire surface over live camera
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(hudState.isPlaying, hudState.isGameOver) {
                    detectTapGestures { offset ->
                        if (hudState.isPlaying && !hudState.isGameOver) {
                            onFire(offset.x, offset.y)
                        }
                    }
                }
        )

        // 3. 60fps Holographic AR Overlay Canvas
        ArOverlayCanvas(
            hudState = hudState,
            laserColorOption = settings.laserColor,
            modifier = Modifier.fillMaxSize(),
        )

        // 4. Minimalist Top HUD Bar
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Back button
                Surface(
                    shape = CircleShape,
                    color = GlassObsidian,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                ) {
                    IconButton(
                        onClick = onBackToMenu,
                        modifier = Modifier.testTag("game_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = TextPrimary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                // Score Pill
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = GlassObsidian,
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = stringResource(R.string.hud_score),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                        )
                        Text(
                            text = hudState.score.toString(),
                            style = HudNumberStyle.copy(fontSize = 20.sp),
                            color = accentColor,
                            modifier = Modifier.testTag("hud_score_text"),
                        )
                    }
                }

                // Timer Pill
                val urgentTime = hudState.timeRemainingSec <= 10
                val timerColor = if (urgentTime) DangerRed else TextPrimary
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (urgentTime) DangerRed.copy(alpha = 0.26f) else GlassObsidian,
                    border = BorderStroke(1.dp, if (urgentTime) DangerRed else Color.White.copy(alpha = 0.22f)),
                ) {
                    Text(
                        text = formatTime(hudState.timeRemainingSec),
                        style = HudNumberStyle.copy(fontSize = 20.sp),
                        color = timerColor,
                        modifier = Modifier
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .testTag("hud_timer_text"),
                    )
                }

                // Quick actions: sound + camera switch
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        shape = CircleShape,
                        color = GlassObsidian,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                    ) {
                        IconButton(
                            onClick = onToggleSound,
                            modifier = Modifier.testTag("hud_mute_button"),
                        ) {
                            Icon(
                                imageVector = if (settings.soundEnabled) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                                contentDescription = stringResource(R.string.cd_mute),
                                tint = if (settings.soundEnabled) accentColor else TextSecondary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = GlassObsidian,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                    ) {
                        IconButton(
                            onClick = {
                                useFrontCamera = !useFrontCamera
                                if (useFrontCamera) torchEnabled = false
                            },
                            modifier = Modifier.testTag("hud_switch_camera_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Cameraswitch,
                                contentDescription = stringResource(R.string.cd_switch_camera),
                                tint = TextPrimary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }

            // Status chip + combo badge + optional torch button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val statusText = when {
                    hudState.isReloading -> stringResource(R.string.hud_reloading)
                    hudState.isTargetLocked -> stringResource(R.string.hud_locked)
                    hudState.detectedCount > 0 -> stringResource(R.string.hud_targets_count, hudState.detectedCount)
                    else -> stringResource(R.string.hud_searching)
                }
                val statusColor = when {
                    hudState.isReloading -> SolarAmber
                    hudState.isTargetLocked -> CoralPulse
                    hudState.detectedCount > 0 -> accentColor
                    else -> TextSecondary
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = GlassObsidian,
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.55f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CenterFocusWeak,
                            contentDescription = null,
                            tint = statusColor,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = statusColor,
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (hudState.combo > 1) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = SolarAmber.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, SolarAmber),
                        ) {
                            Text(
                                text = "x${hudState.combo.coerceAtMost(5)}",
                                style = HudNumberStyle.copy(fontSize = 16.sp),
                                color = SolarAmber,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            )
                        }
                    }

                    if (flashSupported && !useFrontCamera) {
                        Surface(
                            shape = CircleShape,
                            color = if (torchEnabled) SolarAmber.copy(alpha = 0.28f) else GlassObsidian,
                            border = BorderStroke(1.dp, if (torchEnabled) SolarAmber else Color.White.copy(alpha = 0.2f)),
                        ) {
                            IconButton(
                                onClick = { torchEnabled = !torchEnabled },
                                modifier = Modifier.testTag("hud_torch_button"),
                            ) {
                                Icon(
                                    imageVector = if (torchEnabled) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                                    contentDescription = stringResource(R.string.cd_torch),
                                    tint = if (torchEnabled) SolarAmber else TextSecondary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // 5. Bottom Blaster Controls (Energy bar + Fire trigger + Reload)
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, VoidNavy.copy(alpha = 0.65f))
                    )
                )
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Segmented energy / ammo bar
            if (hudState.isReloading) {
                LinearProgressIndicator(
                    progress = { hudState.reloadProgress },
                    color = SolarAmber,
                    trackColor = Color.White.copy(alpha = 0.16f),
                    modifier = Modifier
                        .fillMaxWidth(0.72f)
                        .height(8.dp)
                        .clip(RoundedCornerShape(50)),
                )
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    repeat(hudState.maxAmmo) { index ->
                        val filled = index < hudState.ammo
                        Box(
                            modifier = Modifier
                                .width(22.dp)
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(
                                    when {
                                        !filled -> Color.White.copy(alpha = 0.16f)
                                        hudState.ammo <= 2 -> DangerRed
                                        else -> accentColor
                                    }
                                )
                        )
                    }
                }
            }

            // Trigger Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Reload button
                Surface(
                    shape = CircleShape,
                    color = GlassObsidian,
                    border = BorderStroke(1.dp, if (hudState.ammo == 0) SolarAmber else Color.White.copy(alpha = 0.24f)),
                    modifier = Modifier
                        .size(58.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onReload)
                        .testTag("reload_button"),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.cd_reload),
                            tint = if (hudState.ammo <= 2) SolarAmber else TextPrimary,
                            modifier = Modifier.size(22.dp),
                        )
                        Text(
                            text = stringResource(R.string.hud_reload),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                        )
                    }
                }

                // Giant glowing FIRE trigger button
                val fireColor = if (hudState.isTargetLocked) CoralPulse else accentColor
                Box(
                    modifier = Modifier
                        .size(86.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(fireColor, fireColor.copy(alpha = 0.55f))
                            )
                        )
                        .border(3.dp, Color.White.copy(alpha = 0.85f), CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            onFire(null, null)
                        }
                        .testTag("fire_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = stringResource(R.string.cd_fire),
                            tint = VoidNavy,
                            modifier = Modifier.size(30.dp),
                        )
                        Text(
                            text = stringResource(R.string.hud_fire),
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                            color = VoidNavy,
                        )
                    }
                }

                // Spacer balancing reload button so Fire stays perfectly centered
                Spacer(modifier = Modifier.size(58.dp))
            }
        }

        // 6. Game Over Overlay Card
        AnimatedVisibility(
            visible = hudState.isGameOver && hudState.roundResult != null,
            enter = fadeIn() + scaleIn(initialScale = 0.9f),
            exit = fadeOut(),
        ) {
            hudState.roundResult?.let { result ->
                GameOverOverlay(
                    result = result,
                    accentColor = accentColor,
                    onPlayAgain = onPlayAgain,
                    onBackToMenu = onBackToMenu,
                )
            }
        }
    }
}

@Composable
private fun CameraPermissionView(
    showSettingsShortcut: Boolean,
    accentColor: Color,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    onBack: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidNavy)
            .padding(28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = DeepSlate,
            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Videocam,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(36.dp),
                    )
                }
                Text(
                    text = stringResource(R.string.permission_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = stringResource(R.string.permission_desc),
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = if (showSettingsShortcut) onOpenSettings else onRequestPermission,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentColor,
                        contentColor = VoidNavy,
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("grant_camera_button"),
                ) {
                    Text(
                        text = stringResource(
                            if (showSettingsShortcut) R.string.permission_settings else R.string.permission_grant
                        ),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                if (showSettingsShortcut) {
                    OutlinedButton(
                        onClick = onRequestPermission,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.retry),
                            color = TextPrimary,
                        )
                    }
                }
                OutlinedButton(
                    onClick = onBack,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                ) {
                    Text(
                        text = stringResource(R.string.permission_back),
                        color = TextSecondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun CameraErrorFallback(
    accentColor: Color,
    onRetry: () -> Unit,
    onBack: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidNavy)
            .padding(28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = DeepSlate,
            border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = stringResource(R.string.camera_error_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = stringResource(R.string.camera_error_desc),
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                )
                Button(
                    onClick = onRetry,
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = VoidNavy),
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                ) {
                    Text(stringResource(R.string.retry), style = MaterialTheme.typography.labelLarge)
                }
                OutlinedButton(
                    onClick = onBack,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Text(stringResource(R.string.back_to_menu), color = TextSecondary)
                }
            }
        }
    }
}

@Composable
private fun GameOverOverlay(
    result: RoundResult,
    accentColor: Color,
    onPlayAgain: () -> Unit,
    onBackToMenu: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidNavy.copy(alpha = 0.80f))
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = DeepSlate,
            border = BorderStroke(1.5.dp, if (result.isNewRecord) SolarAmber else accentColor.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (result.isNewRecord) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = SolarAmber.copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, SolarAmber),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = null,
                                tint = SolarAmber,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = stringResource(R.string.new_record_badge),
                                style = MaterialTheme.typography.labelLarge,
                                color = SolarAmber,
                            )
                        }
                    }
                }

                Text(
                    text = stringResource(R.string.game_over_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary,
                )

                Text(
                    text = result.score.toString(),
                    style = HudNumberStyle.copy(fontSize = 48.sp, lineHeight = 52.sp),
                    color = if (result.isNewRecord) SolarAmber else accentColor,
                    modifier = Modifier.testTag("final_score_text"),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    StatColumn(stringResource(R.string.stat_hits), result.hits.toString(), accentColor)
                    StatColumn(stringResource(R.string.stat_accuracy), "${result.accuracyPercent}%", TextPrimary)
                    StatColumn(stringResource(R.string.stat_best_combo), "x${result.bestCombo.coerceAtLeast(1)}", SolarAmber)
                }

                Spacer(modifier = Modifier.height(6.dp))

                Button(
                    onClick = onPlayAgain,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentColor,
                        contentColor = VoidNavy,
                    ),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("play_again_button"),
                ) {
                    Icon(Icons.Rounded.Replay, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.play_again),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                }

                OutlinedButton(
                    onClick = onBackToMenu,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("back_to_menu_button"),
                ) {
                    Text(
                        text = stringResource(R.string.back_to_menu),
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary,
                    )
                }
            }
        }
    }
}

@Composable
private fun StatColumn(label: String, value: String, valueColor: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = HudNumberStyle.copy(fontSize = 22.sp),
            color = valueColor,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary,
        )
    }
}

private fun formatTime(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val min = safe / 60
    val sec = safe % 60
    return "%02d:%02d".format(min, sec)
}
