package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.R
import com.example.data.GameMode
import com.example.data.GameSettings
import com.example.data.LaserColorOption
import com.example.ui.theme.CoralPulse
import com.example.ui.theme.DeepSlate
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GlassObsidian
import com.example.ui.theme.HudNumberStyle
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidNavy

@Composable
fun MenuScreen(
    settings: GameSettings,
    onSelectMode: (GameMode) -> Unit,
    onStartGame: (GameMode) -> Unit,
    onSoundChanged: (Boolean) -> Unit,
    onVibrationChanged: (Boolean) -> Unit,
    onDurationChanged: (Int) -> Unit,
    onLaserColorChanged: (LaserColorOption) -> Unit,
) {
    var showSettings by remember { mutableStateOf(false) }
    var showHowToPlay by remember { mutableStateOf(false) }

    val selectedMode = settings.lastMode
    val highScore = settings.highScoreFor(selectedMode)
    val accentColor = settings.laserColor.beamColor

    val infiniteTransition = rememberInfiniteTransition(label = "menu_pulse")
    val emblemPulse by infiniteTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "emblem_pulse",
    )

    val previewBackdrop = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_menu_backdrop_1798571352112)
    } else null

    Box(modifier = Modifier.fillMaxSize().background(VoidNavy)) {
        // Full-bleed atmospheric laser arena backdrop
        AsyncImage(
            model = R.drawable.img_menu_backdrop_1798571352112,
            contentDescription = stringResource(R.string.cd_menu_backdrop),
            placeholder = previewBackdrop,
            error = previewBackdrop,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )

        // Contrast scrim so text & controls pop crisply
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            VoidNavy.copy(alpha = 0.72f),
                            VoidNavy.copy(alpha = 0.42f),
                            VoidNavy.copy(alpha = 0.88f),
                            VoidNavy,
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 12.dp)
                .widthIn(max = 520.dp)
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top bar with Settings & Info icon buttons (48dp touch targets)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = GlassObsidian,
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
                ) {
                    IconButton(
                        onClick = { showSettings = true },
                        modifier = Modifier.testTag("settings_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = stringResource(R.string.cd_settings),
                            tint = accentColor,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }

                if (highScore > 0) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = GlassObsidian,
                        border = BorderStroke(1.dp, SolarAmber.copy(alpha = 0.55f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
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
                                text = stringResource(R.string.best_score_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary,
                            )
                            Text(
                                text = highScore.toString(),
                                style = HudNumberStyle.copy(fontSize = 16.sp),
                                color = SolarAmber,
                            )
                        }
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = GlassObsidian,
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
                ) {
                    IconButton(
                        onClick = { showHowToPlay = true },
                        modifier = Modifier.testTag("how_to_play_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.HelpOutline,
                            contentDescription = stringResource(R.string.cd_info),
                            tint = TextPrimary,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            // Glowing emblem
            val previewIcon = if (LocalInspectionMode.current) {
                painterResource(R.drawable.ic_light_war_fg_1798571352600)
            } else null

            Box(
                modifier = Modifier
                    .size(118.dp)
                    .scale(emblemPulse)
                    .clip(CircleShape)
                    .border(2.dp, accentColor.copy(alpha = 0.7f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    model = R.drawable.ic_light_war_fg_1798571352600,
                    contentDescription = stringResource(R.string.app_name),
                    placeholder = previewIcon,
                    error = previewIcon,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.displayLarge,
                color = TextPrimary,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.app_subtitle),
                style = MaterialTheme.typography.titleMedium,
                color = accentColor,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(34.dp))

            // Simple mode selector
            Text(
                text = stringResource(R.string.menu_mode_label),
                style = MaterialTheme.typography.labelLarge,
                color = TextSecondary,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ModeSelectCard(
                    title = stringResource(R.string.mode_ar_title),
                    subtitle = stringResource(R.string.mode_ar_desc),
                    icon = Icons.Rounded.CenterFocusStrong,
                    selected = selectedMode == GameMode.AR_PEOPLE,
                    accentColor = accentColor,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("mode_ar_card"),
                    onClick = { onSelectMode(GameMode.AR_PEOPLE) },
                )
                ModeSelectCard(
                    title = stringResource(R.string.mode_training_title),
                    subtitle = stringResource(R.string.mode_training_desc),
                    icon = Icons.Rounded.TrackChanges,
                    selected = selectedMode == GameMode.TRAINING,
                    accentColor = CoralPulse,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("mode_training_card"),
                    onClick = { onSelectMode(GameMode.TRAINING) },
                )
            }

            Spacer(modifier = Modifier.height(28.dp))

            // Primary Start Button
            Button(
                onClick = { onStartGame(selectedMode) },
                shape = RoundedCornerShape(22.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentColor,
                    contentColor = VoidNavy,
                ),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .testTag("start_game_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(30.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.menu_start_game),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                )
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }

    if (showSettings) {
        SettingsDialog(
            settings = settings,
            onSoundChanged = onSoundChanged,
            onVibrationChanged = onVibrationChanged,
            onDurationChanged = onDurationChanged,
            onLaserColorChanged = onLaserColorChanged,
            onDismiss = { showSettings = false },
        )
    }

    if (showHowToPlay) {
        HowToPlayDialog(
            accentColor = accentColor,
            onDismiss = { showHowToPlay = false },
        )
    }
}

@Composable
private fun ModeSelectCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val bgColor = if (selected) accentColor.copy(alpha = 0.16f) else GlassObsidian
    val borderColor = if (selected) accentColor else Color.White.copy(alpha = 0.14f)

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = bgColor,
        border = BorderStroke(if (selected) 2.dp else 1.dp, borderColor),
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (selected) accentColor.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) accentColor else TextSecondary,
                    modifier = Modifier.size(22.dp),
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = if (selected) TextPrimary else TextSecondary,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                maxLines = 2,
            )
        }
    }
}

@Composable
private fun SettingsDialog(
    settings: GameSettings,
    onSoundChanged: (Boolean) -> Unit,
    onVibrationChanged: (Boolean) -> Unit,
    onDurationChanged: (Int) -> Unit,
    onLaserColorChanged: (LaserColorOption) -> Unit,
    onDismiss: () -> Unit,
) {
    val durations = listOf(30, 60, 90)
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = DeepSlate,
            border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                )

                // Sound toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Rounded.VolumeUp, contentDescription = null, tint = ElectricCyan)
                        Text(
                            text = stringResource(R.string.setting_sound),
                            style = MaterialTheme.typography.bodyLarge,
                            color = TextPrimary,
                        )
                    }
                    Switch(
                        checked = settings.soundEnabled,
                        onCheckedChange = onSoundChanged,
                        colors = SwitchDefaults.colors(checkedTrackColor = ElectricCyan),
                        modifier = Modifier.testTag("sound_switch"),
                    )
                }

                // Vibration toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Rounded.Vibration, contentDescription = null, tint = ElectricCyan)
                        Text(
                            text = stringResource(R.string.setting_vibration),
                            style = MaterialTheme.typography.bodyLarge,
                            color = TextPrimary,
                        )
                    }
                    Switch(
                        checked = settings.vibrationEnabled,
                        onCheckedChange = onVibrationChanged,
                        colors = SwitchDefaults.colors(checkedTrackColor = ElectricCyan),
                        modifier = Modifier.testTag("vibration_switch"),
                    )
                }

                // Duration selector
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.setting_duration),
                        style = MaterialTheme.typography.labelLarge,
                        color = TextSecondary,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        for (sec in durations) {
                            val active = settings.roundDurationSec == sec
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (active) settings.laserColor.beamColor else GlassObsidian,
                                border = BorderStroke(
                                    1.dp,
                                    if (active) settings.laserColor.beamColor else Color.White.copy(alpha = 0.14f),
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onDurationChanged(sec) }
                                    .testTag("duration_${sec}_button"),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = stringResource(R.string.duration_seconds, sec),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (active) VoidNavy else TextPrimary,
                                    )
                                }
                            }
                        }
                    }
                }

                // Laser beam color selector
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.setting_laser_color),
                        style = MaterialTheme.typography.labelLarge,
                        color = TextSecondary,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        LaserColorOption.entries.forEach { option ->
                            val selected = settings.laserColor == option
                            val labelRes = when (option) {
                                LaserColorOption.CYAN -> R.string.laser_cyan
                                LaserColorOption.GREEN -> R.string.laser_green
                                LaserColorOption.CORAL -> R.string.laser_coral
                                LaserColorOption.AMBER -> R.string.laser_amber
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onLaserColorChanged(option) }
                                    .padding(6.dp)
                                    .testTag("laser_color_${option.name.lowercase()}"),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(option.beamColor)
                                        .border(
                                            width = if (selected) 3.dp else 1.dp,
                                            color = if (selected) Color.White else Color.Transparent,
                                            shape = CircleShape,
                                        )
                                )
                                Text(
                                    text = stringResource(labelRes),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) TextPrimary else TextSecondary,
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("settings_close_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.close),
                            style = MaterialTheme.typography.labelLarge,
                            color = settings.laserColor.beamColor,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HowToPlayDialog(
    accentColor: Color,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = DeepSlate,
            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.how_to_play_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = accentColor,
                )
                Text(
                    text = stringResource(R.string.how_to_play_step_1),
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextPrimary,
                )
                Text(
                    text = stringResource(R.string.how_to_play_step_2),
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextPrimary,
                )
                Text(
                    text = stringResource(R.string.how_to_play_step_3),
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextPrimary,
                )
                Text(
                    text = stringResource(R.string.how_to_play_step_4),
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextPrimary,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentColor,
                        contentColor = VoidNavy,
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("how_to_play_close_button"),
                ) {
                    Text(
                        text = stringResource(R.string.got_it),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}
