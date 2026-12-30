package com.example.ui.screens

import android.opengl.GLSurfaceView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.CarSpec
import com.example.data.GameCatalog
import com.example.data.PlayerProgressUi
import com.example.data.TimeOfDayMode
import com.example.game3d.NepalRaceRenderer
import com.example.game3d.RaceControlInput
import com.example.ui.theme.AlpineGoldBright
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.EverestSnow
import com.example.ui.theme.GlacierBlue
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.NepalCrimson
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.SlateOutline
import com.example.ui.theme.SlateSurface

@Composable
fun GarageScreen(
    progress: PlayerProgressUi,
    timeMode: TimeOfDayMode,
    onSelectCar: (String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }

    var previewCarId by remember(progress.selectedCarId) { mutableStateOf(progress.selectedCarId) }
    val previewCar = remember(previewCarId) { GameCatalog.carById(previewCarId) }
    val isUnlocked = progress.totalCoins >= previewCar.unlockCoins
    val isEquipped = progress.selectedCarId == previewCar.id

    val renderer = remember {
        NepalRaceRenderer(
            initialLocation = GameCatalog.locationById(progress.selectedPlaceId),
            initialCar = previewCar,
            controlInput = RaceControlInput(),
            showroomMode = true,
        )
    }

    var glViewRef by remember { mutableStateOf<GLSurfaceView?>(null) }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(previewCar.id, timeMode) {
        renderer.setCar(previewCar)
        renderer.setTimeMode(timeMode)
        onDispose { }
    }

    DisposableEffect(lifecycleOwner, glViewRef) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> glViewRef?.onPause()
                Lifecycle.Event.ON_RESUME -> glViewRef?.onResume()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Box(modifier = Modifier.fillMaxSize().background(ObsidianNight)) {
        // Full-bleed live 3D rotating car stage
        AndroidView(
            factory = { ctx ->
                GLSurfaceView(ctx).apply {
                    setEGLContextClientVersion(2)
                    preserveEGLContextOnPause = true
                    setRenderer(renderer)
                    renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                    glViewRef = this
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0.0f to ObsidianNight.copy(alpha = 0.25f),
                            0.55f to Color.Transparent,
                            0.72f to ObsidianNight.copy(alpha = 0.65f),
                            1.0f to ObsidianNight.copy(alpha = 0.94f),
                        )
                    )
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.displayCutout)
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("garage_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = EverestSnow,
                        )
                    }
                    Column {
                        Text(stringResource(R.string.garage_title), style = MaterialTheme.typography.headlineMedium, color = EverestSnow)
                        Text("360° 3D Showroom  •  Opaque Tinted Glass (No Driver)", style = MaterialTheme.typography.labelSmall, color = MutedSteel)
                    }
                }
                Surface(
                    color = ObsidianNight.copy(alpha = 0.84f),
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, AlpineGoldBright.copy(alpha = 0.6f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(Icons.Rounded.MonetizationOn, contentDescription = null, tint = AlpineGoldBright, modifier = Modifier.size(18.dp))
                        Text("${progress.totalCoins}", style = MaterialTheme.typography.labelLarge, color = EverestSnow)
                    }
                }
            }

            // Middle: Right-docked Car Spec & Equip Panel leaving left 60%+ unobstructed for the 3D car!
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    color = SlateSurface.copy(alpha = 0.88f),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, SlateOutline),
                    modifier = Modifier.width(290.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(9.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(previewCar.name, style = MaterialTheme.typography.titleLarge, color = EverestSnow, maxLines = 1)
                                Text("${previewCar.tagline} • ${previewCar.maxSpeedKmh} km/h", style = MaterialTheme.typography.labelSmall, color = MutedSteel, maxLines = 1)
                            }
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(previewCar.primaryColor)
                                    .border(2.dp, EverestSnow, CircleShape),
                            )
                        }

                        GarageStatBar("Top Speed", previewCar.speedRating, NepalCrimson)
                        GarageStatBar("Acceleration", previewCar.accelRating, AlpineGoldBright)
                        GarageStatBar("Handling", previewCar.handlingRating, GlacierBlue)

                        Spacer(modifier = Modifier.height(2.dp))

                        Button(
                            onClick = { if (isUnlocked) onSelectCar(previewCar.id) },
                            enabled = isUnlocked && !isEquipped,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NepalCrimson,
                                disabledContainerColor = if (isEquipped) EmeraldSafe.copy(alpha = 0.25f) else SlateOutline.copy(alpha = 0.5f),
                                contentColor = EverestSnow,
                                disabledContentColor = if (isEquipped) EmeraldSafe else MutedSteel,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("equip_car_button"),
                        ) {
                            when {
                                isEquipped -> {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("SELECTED", style = MaterialTheme.typography.labelLarge)
                                }
                                isUnlocked -> Text("SELECT CAR", style = MaterialTheme.typography.labelLarge)
                                else -> {
                                    Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("${previewCar.unlockCoins} COINS", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Horizontal Car Selector Row
            LazyRow(
                contentPadding = PaddingValues(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(GameCatalog.cars, key = { it.id }) { car ->
                    GarageCarChip(
                        car = car,
                        unlocked = progress.totalCoins >= car.unlockCoins,
                        isPreviewed = previewCar.id == car.id,
                        isEquipped = progress.selectedCarId == car.id,
                        onClick = { previewCarId = car.id },
                    )
                }
            }
        }
    }
}

@Composable
private fun GarageStatBar(label: String, value: Float, color: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MutedSteel, modifier = Modifier.width(78.dp))
        LinearProgressIndicator(
            progress = { value },
            modifier = Modifier.weight(1f).height(7.dp).clip(RoundedCornerShape(4.dp)),
            color = color,
            trackColor = ObsidianNight,
        )
        Text("${(value * 100).toInt()}", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = EverestSnow, modifier = Modifier.width(24.dp))
    }
}

@Composable
private fun GarageCarChip(
    car: CarSpec,
    unlocked: Boolean,
    isPreviewed: Boolean,
    isEquipped: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        color = SlateSurface.copy(alpha = 0.92f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            width = if (isPreviewed) 2.dp else 1.dp,
            color = when {
                isPreviewed -> AlpineGoldBright
                isEquipped -> EmeraldSafe
                else -> SlateOutline
            },
        ),
        modifier = Modifier
            .width(148.dp)
            .testTag("car_chip_${car.id}")
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(car.primaryColor)
                    .border(1.5.dp, car.accentColor, CircleShape),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(car.name, style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp), color = EverestSnow, maxLines = 1)
                Text(
                    if (unlocked) "${car.maxSpeedKmh} km/h" else "${car.unlockCoins} coins",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = if (unlocked) MutedSteel else AlpineGoldBright,
                )
            }
            if (!unlocked) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = MutedSteel, modifier = Modifier.size(14.dp))
            } else if (isEquipped) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = EmeraldSafe, modifier = Modifier.size(14.dp))
            }
        }
    }
}
