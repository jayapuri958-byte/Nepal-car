package com.example.ui.screens

import androidx.compose.animation.Crossfade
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.CarSpec
import com.example.data.NepalLocation
import com.example.data.PlayerProgressUi
import com.example.data.TimeOfDayMode
import com.example.ui.theme.AlpineGold
import com.example.ui.theme.AlpineGoldBright
import com.example.ui.theme.EverestSnow
import com.example.ui.theme.GlacierBlue
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.NepalCrimson
import com.example.ui.theme.NepalCrimsonDark
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.SlateOutline
import com.example.ui.theme.SlateSurface
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    progress: PlayerProgressUi,
    selectedPlace: NepalLocation,
    selectedCar: CarSpec,
    timeMode: TimeOfDayMode,
    onStartGame: () -> Unit,
    onSelectPlaceClick: () -> Unit,
    onChangeCarClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onTimeToggle: () -> Unit,
) {
    val heroRes = when (timeMode) {
        TimeOfDayMode.NIGHT -> R.drawable.img_hero_nepal_night_1798535847903
        TimeOfDayMode.DAY, TimeOfDayMode.AUTO -> R.drawable.img_hero_nepal_day_1798535845808
    }

    var currentClockText by remember { mutableStateOf(formatCurrentTime()) }
    LaunchedEffect(Unit) {
        while (true) {
            currentClockText = formatCurrentTime()
            delay(15_000L)
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(ObsidianNight)) {
        // Full-bleed 16:9 crossfading Day/Night Nepal racing artwork
        Crossfade(
            targetState = heroRes,
            animationSpec = tween(520),
            label = "hero_time_crossfade",
        ) { resId ->
            val previewPainter = if (LocalInspectionMode.current) painterResource(resId) else null
            AsyncImage(
                model = resId,
                contentDescription = stringResource(R.string.cd_hero_bg),
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Cinematic side + bottom atmospheric scrim ideal for 16:9 widescreen
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0.0f to ObsidianNight.copy(alpha = 0.86f),
                            0.45f to ObsidianNight.copy(alpha = 0.28f),
                            0.72f to ObsidianNight.copy(alpha = 0.62f),
                            1.0f to ObsidianNight.copy(alpha = 0.90f),
                        )
                    )
                ),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to ObsidianNight.copy(alpha = 0.62f),
                            0.25f to Color.Transparent,
                            0.78f to Color.Transparent,
                            1.0f to ObsidianNight.copy(alpha = 0.78f),
                        )
                    )
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.displayCutout)
                .padding(horizontal = 24.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // TOP BAR: Coins, Star & Level Display | Live Time Display & Time Mode Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Coin Display
                    StatPill(
                        icon = Icons.Rounded.MonetizationOn,
                        iconTint = AlpineGoldBright,
                        text = "${progress.totalCoins}",
                        label = "COINS",
                        contentDescription = stringResource(R.string.cd_coins),
                        testTag = "home_coins_display",
                    )

                    // Level & Star Display
                    Surface(
                        color = ObsidianNight.copy(alpha = 0.80f),
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.dp, SlateOutline.copy(alpha = 0.85f)),
                        modifier = Modifier
                            .testTag("home_level_star_display")
                            .semantics {
                                contentDescription = "Level ${progress.level}, ${progress.totalStars} stars"
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "LV ${progress.level}",
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp),
                                color = GlacierBlue,
                            )
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(14.dp)
                                    .background(SlateOutline),
                            )
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = stringResource(R.string.cd_stars),
                                tint = AlpineGoldBright,
                                modifier = Modifier.size(17.dp),
                            )
                            Text(
                                text = "${progress.totalStars}  (${progress.starsInCurrentLevel}/5)",
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                                color = EverestSnow,
                            )
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Live Clock Time Display
                    Surface(
                        color = ObsidianNight.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.dp, SlateOutline.copy(alpha = 0.8f)),
                        modifier = Modifier.testTag("home_clock_display"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = "Current time",
                                tint = GlacierBlue,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = currentClockText,
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                                color = EverestSnow,
                            )
                        }
                    }

                    // Time Mode Cycle Button (AUTO 1.5km Day/Night | DAY | NIGHT)
                    val (timeIcon, timeTint) = when (timeMode) {
                        TimeOfDayMode.AUTO -> Icons.Rounded.AutoMode to GlacierBlue
                        TimeOfDayMode.DAY -> Icons.Rounded.LightMode to AlpineGoldBright
                        TimeOfDayMode.NIGHT -> Icons.Rounded.DarkMode to Color(0xFFA5B4FC)
                    }
                    Surface(
                        color = ObsidianNight.copy(alpha = 0.84f),
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.2.dp, timeTint.copy(alpha = 0.72f)),
                        modifier = Modifier
                            .testTag("time_toggle_button")
                            .clip(RoundedCornerShape(24.dp))
                            .clickable(onClick = onTimeToggle),
                    ) {
                        Row(
                            modifier = Modifier
                                .height(48.dp)
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = timeIcon,
                                contentDescription = "Time mode ${timeMode.label}",
                                tint = timeTint,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = timeMode.label.uppercase(),
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                                color = EverestSnow,
                            )
                        }
                    }
                }
            }

            // MAIN 16:9 SPLIT CONTENT: Left Title + Progression | Right Racing Control Deck
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                // LEFT HERO BRANDING
                Column(
                    modifier = Modifier
                        .weight(1.25f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .background(NepalCrimson.copy(alpha = 0.90f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Terrain,
                            contentDescription = null,
                            tint = EverestSnow,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "SINGLE-PLAYER 3D RACING  •  16:9",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.4.sp,
                            ),
                            color = EverestSnow,
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "CAR RACING",
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontSize = 42.sp,
                            letterSpacing = 2.sp,
                            lineHeight = 42.sp,
                        ),
                        color = EverestSnow,
                    )
                    Text(
                        text = "NEPAL",
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontSize = 50.sp,
                            letterSpacing = 4.sp,
                            lineHeight = 50.sp,
                        ),
                        color = AlpineGoldBright,
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Compact Active Route / Car / Progress Strip
                    Column(
                        modifier = Modifier
                            .fillMaxWidth(0.9f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(ObsidianNight.copy(alpha = 0.78f))
                            .border(1.dp, SlateOutline.copy(alpha = 0.75f), RoundedCornerShape(14.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = selectedPlace.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = EverestSnow,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${selectedCar.name}  •  ${selectedPlace.altitudeMeters}m  •  ${if (timeMode == TimeOfDayMode.AUTO) "1.5 km Day / 1.5 km Night" else "${timeMode.label} Mode"}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                                    color = MutedSteel,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(selectedCar.primaryColor)
                                    .border(1.5.dp, EverestSnow, CircleShape),
                            )
                        }
                        LinearProgressIndicator(
                            progress = { progress.coinsTowardNextStar / 10f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = AlpineGoldBright,
                            trackColor = SlateSurface,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "${progress.coinsTowardNextStar}/10 coins to next star",
                                style = MaterialTheme.typography.labelSmall,
                                color = AlpineGoldBright,
                            )
                            Text(
                                text = "${5 - progress.starsInCurrentLevel} stars to LV ${progress.level + 1}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedSteel,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(24.dp))

                // RIGHT CONSOLE ACTION DECK (Start Game + Select Place + Change Car + Settings)
                Column(
                    modifier = Modifier
                        .width(290.dp)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.Center,
                ) {
                    // Big Glowing START GAME CTA
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(64.dp)
                            .shadow(16.dp, RoundedCornerShape(18.dp), spotColor = NepalCrimson)
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                Brush.horizontalGradient(listOf(NepalCrimson, NepalCrimsonDark, Color(0xFFB91C1C)))
                            )
                            .border(1.5.dp, AlpineGold.copy(alpha = 0.80f), RoundedCornerShape(18.dp))
                            .testTag("start_game_button")
                            .clickable(onClick = onStartGame),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = EverestSnow,
                                modifier = Modifier.size(32.dp),
                            )
                            Text(
                                text = stringResource(R.string.home_start_game),
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontSize = 21.sp,
                                    letterSpacing = 2.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = EverestSnow,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    MenuWideButton(
                        label = stringResource(R.string.home_select_place),
                        subtitle = "${selectedPlace.name}  •  6 Routes",
                        icon = Icons.Rounded.Landscape,
                        accent = GlacierBlue,
                        testTag = "select_place_button",
                        onClick = onSelectPlaceClick,
                    )
                    Spacer(modifier = Modifier.height(9.dp))
                    MenuWideButton(
                        label = stringResource(R.string.home_change_car),
                        subtitle = "${selectedCar.name}  •  ${selectedCar.maxSpeedKmh} km/h",
                        icon = Icons.Rounded.DirectionsCar,
                        accent = AlpineGoldBright,
                        testTag = "change_car_button",
                        onClick = onChangeCarClick,
                    )
                    Spacer(modifier = Modifier.height(9.dp))
                    MenuWideButton(
                        label = stringResource(R.string.home_settings),
                        subtitle = "Audio, Controls & Quality",
                        icon = Icons.Rounded.Settings,
                        accent = MutedSteel,
                        testTag = "settings_button",
                        onClick = onSettingsClick,
                    )
                }
            }
        }
    }
}

private fun formatCurrentTime(): String {
    val fmt = SimpleDateFormat("hh:mm a", Locale.getDefault())
    return fmt.format(Date())
}

@Composable
private fun StatPill(
    icon: ImageVector,
    iconTint: Color,
    text: String,
    label: String,
    contentDescription: String,
    testTag: String,
) {
    Surface(
        color = ObsidianNight.copy(alpha = 0.80f),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, iconTint.copy(alpha = 0.50f)),
        modifier = Modifier
            .testTag(testTag)
            .semantics { this.contentDescription = "$contentDescription: $text" },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(18.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp),
                color = EverestSnow,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MutedSteel,
            )
        }
    }
}

@Composable
private fun MenuWideButton(
    label: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    testTag: String,
    onClick: () -> Unit,
) {
    Surface(
        color = SlateSurface.copy(alpha = 0.86f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, SlateOutline.copy(alpha = 0.9f)),
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .testTag(testTag)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(accent.copy(alpha = 0.16f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp),
                    color = EverestSnow,
                    maxLines = 1,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MutedSteel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
