package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.CameraViewMode
import com.example.data.ControlMode
import com.example.data.GameSettings
import com.example.data.TimeOfDayMode
import com.example.ui.theme.AlpineGoldBright
import com.example.ui.theme.DangerFlame
import com.example.ui.theme.EverestSnow
import com.example.ui.theme.GlacierBlue
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.NepalCrimson
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.SlateOutline
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceVariant

@Composable
fun SettingsScreen(
    settings: GameSettings,
    onUpdateSettings: ((GameSettings) -> GameSettings, Boolean) -> Unit,
    onResetProgress: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    var showResetDialog by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(ObsidianNight, SlateSurface.copy(alpha = 0.65f), ObsidianNight))
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.displayCutout)
                .padding(horizontal = 20.dp, vertical = 10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("settings_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = EverestSnow,
                    )
                }
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = EverestSnow,
                )
            }

            // 2-Column 16:9 Widescreen Dashboard
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(top = 8.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // LEFT COLUMN: Audio & Sound
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SettingsCard(title = "AUDIO & SOUND") {
                        ToggleRow(
                            icon = Icons.Rounded.DirectionsCar,
                            title = "Engine Sound",
                            subtitle = "Dynamic RPM & reverse audio",
                            checked = settings.engineSoundEnabled,
                            testTag = "toggle_engine_sound",
                            onToggle = { onUpdateSettings({ s -> s.copy(engineSoundEnabled = it) }, true) },
                        )
                        ToggleRow(
                            icon = Icons.Rounded.MusicNote,
                            title = "Background Music",
                            subtitle = "Himalayan acoustic loop",
                            checked = settings.musicEnabled,
                            testTag = "toggle_music",
                            onToggle = { onUpdateSettings({ s -> s.copy(musicEnabled = it) }, true) },
                        )
                        ToggleRow(
                            icon = Icons.Rounded.VolumeUp,
                            title = "SFX & Button Clicks",
                            subtitle = "Collisions, coins & taps",
                            checked = settings.sfxEnabled,
                            testTag = "toggle_sfx",
                            onToggle = { onUpdateSettings({ s -> s.copy(sfxEnabled = it) }, true) },
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Master Volume", style = MaterialTheme.typography.bodyMedium, color = EverestSnow)
                            Text("${(settings.masterVolume * 100).toInt()}%", style = MaterialTheme.typography.labelLarge, color = AlpineGoldBright)
                        }
                        Slider(
                            value = settings.masterVolume,
                            onValueChange = { vol -> onUpdateSettings({ s -> s.copy(masterVolume = vol) }, false) },
                            colors = SliderDefaults.colors(
                                thumbColor = AlpineGoldBright,
                                activeTrackColor = NepalCrimson,
                                inactiveTrackColor = ObsidianNight,
                            ),
                            modifier = Modifier.testTag("volume_slider"),
                        )
                    }
                }

                // RIGHT COLUMN: Controls, Time & Graphics, Reset
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SettingsCard(title = "CONTROLS & GRAPHICS") {
                        Text("Steering Mode", style = MaterialTheme.typography.labelSmall, color = MutedSteel)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ControlMode.entries.forEach { mode ->
                                val active = settings.controlMode == mode
                                Surface(
                                    color = if (active) NepalCrimson else SlateSurfaceVariant,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, if (active) AlpineGoldBright else SlateOutline),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("control_mode_${mode.name.lowercase()}")
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onUpdateSettings({ s -> s.copy(controlMode = mode) }, true) },
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(mode.label, style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp), color = EverestSnow)
                                    }
                                }
                            }
                        }
                        Text("Default Camera View", style = MaterialTheme.typography.labelSmall, color = MutedSteel)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CameraViewMode.entries.forEach { cam ->
                                val active = settings.defaultCameraMode == cam
                                Surface(
                                    color = if (active) GlacierBlue.copy(alpha = 0.25f) else SlateSurfaceVariant,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, if (active) GlacierBlue else SlateOutline),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("camera_mode_${cam.name.lowercase()}")
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onUpdateSettings({ s -> s.copy(defaultCameraMode = cam) }, true) },
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = cam.label,
                                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                                            color = if (active) GlacierBlue else EverestSnow,
                                        )
                                    }
                                }
                            }
                        }
                        Text("Time Cycle (Auto = 1.5 km Day / 1.5 km Night)", style = MaterialTheme.typography.labelSmall, color = MutedSteel)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            TimeOfDayMode.entries.forEach { mode ->
                                val active = settings.timeMode == mode
                                Surface(
                                    color = if (active) GlacierBlue.copy(alpha = 0.25f) else SlateSurfaceVariant,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, if (active) GlacierBlue else SlateOutline),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("time_mode_${mode.name.lowercase()}")
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onUpdateSettings({ s -> s.copy(timeMode = mode) }, true) },
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(mode.label, style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp), color = if (active) GlacierBlue else EverestSnow)
                                    }
                                }
                            }
                        }
                        ToggleRow(
                            icon = Icons.Rounded.Tune,
                            title = "High Quality 3D",
                            subtitle = "Extended mountain view distance",
                            checked = settings.highQuality,
                            testTag = "toggle_high_quality",
                            onToggle = { onUpdateSettings({ s -> s.copy(highQuality = it) }, true) },
                        )
                    }

                    Surface(
                        color = SlateSurface,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, DangerFlame.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reset_progress_button")
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { showResetDialog = true },
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Rounded.DeleteForever, contentDescription = null, tint = DangerFlame, modifier = Modifier.size(22.dp))
                            Column {
                                Text("Reset Saved Progress", style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp), color = DangerFlame)
                                Text("Clears coins, stars, levels & best times", style = MaterialTheme.typography.labelSmall, color = MutedSteel)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            containerColor = SlateSurface,
            title = { Text("Reset All Progress?", color = EverestSnow, style = MaterialTheme.typography.titleLarge) },
            text = { Text("This will permanently reset all saved coins, stars, levels, and best times.", color = MutedSteel) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetDialog = false
                        onResetProgress()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = DangerFlame),
                    modifier = Modifier.testTag("confirm_reset_button"),
                ) { Text("RESET", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(
                    onClick = { showResetDialog = false },
                    colors = ButtonDefaults.textButtonColors(contentColor = EverestSnow),
                ) { Text("CANCEL") }
            },
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Surface(
        color = SlateSurface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, SlateOutline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = AlpineGoldBright,
            )
            content()
        }
    }
}

@Composable
private fun ToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onToggle: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = GlacierBlue, modifier = Modifier.size(20.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp), color = EverestSnow)
                Text(subtitle, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = MutedSteel)
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onToggle,
            colors = SwitchDefaults.colors(
                checkedThumbColor = EverestSnow,
                checkedTrackColor = NepalCrimson,
                uncheckedTrackColor = ObsidianNight,
            ),
            modifier = Modifier.testTag(testTag),
        )
    }
}
