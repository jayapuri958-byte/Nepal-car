package com.example.ui.screens

import android.opengl.GLSurfaceView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Warning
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import com.example.data.CameraViewMode
import com.example.data.CarSpec
import com.example.data.ControlMode
import com.example.data.GameCatalog
import com.example.data.GameSettings
import com.example.data.NepalLocation
import com.example.data.PlayerProgressUi
import com.example.data.RaceHudSnapshot
import com.example.data.RaceStatus
import com.example.game3d.NepalRaceRenderer
import com.example.game3d.NepalTrack
import com.example.game3d.RaceControlInput
import com.example.ui.components.ArrowSteeringPad
import com.example.ui.components.ExpandedRouteMapOverlay
import com.example.ui.components.HornButton
import com.example.ui.components.PedalsControlCluster
import com.example.ui.components.RaceMiniMap
import com.example.ui.components.SteeringWheelControl
import com.example.ui.theme.AlpineGoldBright
import com.example.ui.theme.DangerFlame
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.EverestSnow
import com.example.ui.theme.GlacierBlue
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.NepalCrimson
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.SlateOutline
import com.example.ui.theme.SlateSurface
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun RaceScreen(
    location: NepalLocation,
    car: CarSpec,
    settings: GameSettings,
    progress: PlayerProgressUi,
    hud: RaceHudSnapshot,
    onHudSnapshot: (RaceHudSnapshot) -> Unit,
    onCoinCollected: () -> Unit,
    onCollisionHit: (Int, Boolean) -> Unit,
    onRaceFinished: (Boolean, Float, Int, Int) -> Unit,
    onPauseChanged: (Boolean) -> Unit,
    onRestartAudio: () -> Unit,
    onHornPressed: (Boolean) -> Unit,
    onCameraModeChanged: (CameraViewMode) -> Unit,
    onNextPlaceRace: () -> Unit,
    onGoHome: () -> Unit,
) {
    val controlInput = remember { RaceControlInput() }
    var leftArrowHeld by remember { mutableStateOf(false) }
    var rightArrowHeld by remember { mutableStateOf(false) }
    var glViewRef by remember { mutableStateOf<GLSurfaceView?>(null) }
    var mapExpanded by remember { mutableStateOf(false) }
    var pausedBeforeMap by remember { mutableStateOf(false) }
    val mapTrack = remember(location.id) { NepalTrack(location) }

    var flashTarget by remember { mutableFloatStateOf(0f) }
    val flashAlpha by animateFloatAsState(
        targetValue = flashTarget,
        animationSpec = tween(durationMillis = if (flashTarget > 0f) 70 else 360),
        label = "collision_flash",
    )

    LaunchedEffect(hud.lastCollisionEventId) {
        if (hud.lastCollisionEventId > 0L) {
            flashTarget = 0.56f
            delay(140)
            flashTarget = 0f
        }
    }

    val renderer = remember {
        NepalRaceRenderer(
            initialLocation = location,
            initialCar = car,
            controlInput = controlInput,
            showroomMode = false,
            onHudUpdate = { snapshot -> onHudSnapshot(snapshot) },
            onCoinCollected = { onCoinCollected() },
            onCollisionHit = { count, fatal -> onCollisionHit(count, fatal) },
            onRaceFinished = { completed, dist, coins, cols -> onRaceFinished(completed, dist, coins, cols) },
        )
    }

    LaunchedEffect(location.id, car.id, settings.timeMode, settings.highQuality, settings.defaultCameraMode) {
        renderer.setLocation(location)
        renderer.setCar(car)
        renderer.setTimeMode(settings.timeMode)
        renderer.setHighQuality(settings.highQuality)
        renderer.setCameraMode(settings.defaultCameraMode)
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, glViewRef) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> glViewRef?.onPause()
                Lifecycle.Event.ON_RESUME -> glViewRef?.onResume()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            onHornPressed(false)
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    fun clearInputs() {
        controlInput.steer = 0f
        controlInput.throttle = false
        controlInput.brake = false
        controlInput.reverse = false
        leftArrowHeld = false
        rightArrowHeld = false
        onHornPressed(false)
    }

    fun performFullRestart() {
        clearInputs()
        renderer.restartRace()
        onRestartAudio()
    }

    BackHandler {
        if (hud.status == RaceStatus.RACING) {
            clearInputs()
            renderer.setPaused(true)
            onPauseChanged(true)
        } else {
            clearInputs()
            onGoHome()
        }
    }

    fun updateArrowSteering(left: Boolean, right: Boolean) {
        leftArrowHeld = left
        rightArrowHeld = right
        controlInput.steer = when {
            left && !right -> -1f
            right && !left -> 1f
            else -> 0f
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(ObsidianNight)) {
        // Fullscreen 16:9 Live 3D World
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

        // Red impact flash vignette when colliding
        if (flashAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color.Transparent, DangerFlame.copy(alpha = flashAlpha)),
                        )
                    ),
            )
        }

        // Fullscreen 16:9 HUD & Controls Overlay
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.displayCutout)
                .padding(horizontal = 18.dp, vertical = 10.dp),
        ) {
            // TOP HUD BAR
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    // Distance + Day/Night Phase
                    Surface(
                        color = ObsidianNight.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, SlateOutline.copy(alpha = 0.8f)),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = if (hud.isNightPhase) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                                    contentDescription = if (hud.isNightPhase) "Night" else "Day",
                                    tint = if (hud.isNightPhase) Color(0xFFA5B4FC) else AlpineGoldBright,
                                    modifier = Modifier.size(15.dp),
                                )
                                Text(
                                    text = String.format(Locale.US, "%.2f / 3.00 km", hud.distanceMeters / 1000f),
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                                    color = EverestSnow,
                                    modifier = Modifier.testTag("hud_distance"),
                                )
                                Text(
                                    text = if (hud.isNightPhase) "NIGHT" else "DAY",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                                    color = if (hud.isNightPhase) Color(0xFFA5B4FC) else AlpineGoldBright,
                                )
                            }
                            Box(modifier = Modifier.width(154.dp).height(5.dp)) {
                                LinearProgressIndicator(
                                    progress = { (hud.distanceMeters / hud.totalDistanceMeters).coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(3.dp)),
                                    color = if (hud.isNightPhase) Color(0xFF818CF8) else AlpineGoldBright,
                                    trackColor = SlateSurface,
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .width(2.dp)
                                        .height(7.dp)
                                        .background(EverestSnow),
                                )
                            }
                        }
                    }

                    // COLLISION COUNTER (0/4 .. 3/4, 4th = Fail!)
                    Surface(
                        color = if (hud.collisions >= 3) DangerFlame.copy(alpha = 0.88f) else ObsidianNight.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.3.dp,
                            if (hud.collisions >= 2) DangerFlame else SlateOutline.copy(alpha = 0.85f),
                        ),
                        modifier = Modifier.testTag("hud_collisions"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "HITS ${hud.collisions}/4",
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                                color = EverestSnow,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                repeat(4) { idx ->
                                    val hit = idx < hud.collisions
                                    Icon(
                                        imageVector = if (hit) Icons.Rounded.Warning else Icons.Rounded.Shield,
                                        contentDescription = null,
                                        tint = if (hit) DangerFlame else EmeraldSafe,
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                            }
                        }
                    }

                    // Right Top Cluster: Coins + Camera + Pause, with Rotating Mini-Map cleanly below!
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Surface(
                                color = ObsidianNight.copy(alpha = 0.78f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, AlpineGoldBright.copy(alpha = 0.6f)),
                                modifier = Modifier.testTag("hud_coins"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(Icons.Rounded.MonetizationOn, contentDescription = null, tint = AlpineGoldBright, modifier = Modifier.size(17.dp))
                                    Text(
                                        text = "${hud.coinsThisRace}",
                                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                                        color = EverestSnow,
                                    )
                                }
                            }

                            // Camera View Switch Button (CHASE -> FRONT -> REAR, persisted to Settings!)
                            Surface(
                                onClick = {
                                    if (hud.status == RaceStatus.RACING) {
                                        val next = renderer.cycleCameraMode()
                                        onCameraModeChanged(next)
                                    }
                                },
                                color = ObsidianNight.copy(alpha = 0.80f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, GlacierBlue.copy(alpha = 0.72f)),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("camera_switch_button"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Videocam,
                                        contentDescription = stringResource(R.string.cd_camera_switch),
                                        tint = GlacierBlue,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = hud.cameraMode.label,
                                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                                        color = EverestSnow,
                                    )
                                }
                            }

                            Surface(
                                color = ObsidianNight.copy(alpha = 0.80f),
                                shape = CircleShape,
                                border = BorderStroke(1.dp, SlateOutline),
                            ) {
                                IconButton(
                                    onClick = {
                                        if (hud.status == RaceStatus.RACING) {
                                            clearInputs()
                                            renderer.setPaused(true)
                                            onPauseChanged(true)
                                        }
                                    },
                                    modifier = Modifier.testTag("pause_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Pause,
                                        contentDescription = stringResource(R.string.cd_pause),
                                        tint = EverestSnow,
                                    )
                                }
                            }
                        }

                        // Offline Heading-Up Rotating Navigation Mini-Map (top-right corner)
                        if (hud.status == RaceStatus.RACING && !mapExpanded) {
                            RaceMiniMap(
                                track = mapTrack,
                                hud = hud,
                                onExpand = {
                                    pausedBeforeMap = hud.status == RaceStatus.PAUSED
                                    clearInputs()
                                    renderer.setPaused(true)
                                    onPauseChanged(true)
                                    mapExpanded = true
                                },
                            )
                        }
                    }
                }

                // Dynamic Alert Toast (Collision Warning or 1.5km Nightfall!)
                AnimatedVisibility(
                    visible = hud.phaseNotice != null && hud.status == RaceStatus.RACING,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    val isCollisionWarn = hud.phaseNotice?.startsWith("COLLISION") == true
                    Surface(
                        color = if (isCollisionWarn) DangerFlame.copy(alpha = 0.92f) else ObsidianNight.copy(alpha = 0.88f),
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.5.dp, if (isCollisionWarn) EverestSnow else GlacierBlue),
                    ) {
                        Text(
                            text = hud.phaseNotice ?: "",
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp, letterSpacing = 1.2.sp),
                            color = EverestSnow,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
                        )
                    }
                }
            }

            // BOTTOM 16:9 COCKPIT: Steering (Left) | Speedometer & RPM (Center) | Pedals (Right)
            if (hud.status == RaceStatus.RACING) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    if (settings.controlMode == ControlMode.WHEEL) {
                        SteeringWheelControl(
                            wheelSize = 180.dp,
                            onSteerChanged = { s -> controlInput.steer = s },
                            modifier = Modifier.padding(start = 2.dp, bottom = 0.dp),
                        )
                    } else {
                        ArrowSteeringPad(
                            onLeftChanged = { updateArrowSteering(it, rightArrowHeld) },
                            onRightChanged = { updateArrowSteering(leftArrowHeld, it) },
                            modifier = Modifier.padding(bottom = 14.dp),
                        )
                    }

                    // Slim Center Digital Dashboard Cluster + On-Screen Horn Button
                    val secs = hud.elapsedSeconds.roundToInt()
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(bottom = 6.dp),
                    ) {
                        Surface(
                            color = ObsidianNight.copy(alpha = 0.74f),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, SlateOutline.copy(alpha = 0.78f)),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.Bottom,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = if (hud.isReversing) "R" else "D",
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        color = if (hud.isReversing) AlpineGoldBright else EmeraldSafe,
                                        modifier = Modifier.padding(bottom = 1.dp),
                                    )
                                    Text(
                                        text = "${hud.speedKmh}",
                                        style = MaterialTheme.typography.displayMedium.copy(fontSize = 26.sp, lineHeight = 26.sp),
                                        color = EverestSnow,
                                        modifier = Modifier.testTag("hud_speed"),
                                    )
                                    Column(modifier = Modifier.padding(bottom = 2.dp)) {
                                        Text("KM/H", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = MutedSteel)
                                        Text(
                                            text = if (hud.onBridge) "BRIDGE" else String.format(Locale.US, "%d:%02d", secs / 60, secs % 60),
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                                            color = if (hud.onBridge) GlacierBlue else MutedSteel,
                                        )
                                    }
                                }
                                LinearProgressIndicator(
                                    progress = { hud.rpmNormalized.coerceIn(0f, 1f) },
                                    modifier = Modifier.width(114.dp).height(4.dp).clip(RoundedCornerShape(3.dp)),
                                    color = if (hud.rpmNormalized > 0.85f) DangerFlame else if (hud.isReversing) AlpineGoldBright else EmeraldSafe,
                                    trackColor = SlateSurface,
                                )
                            }
                        }

                        HornButton(
                            onPressedChange = onHornPressed,
                        )
                    }

                    PedalsControlCluster(
                        isReversing = hud.isReversing,
                        isBraking = hud.isBraking,
                        carSpeedMps = hud.carSpeedMps,
                        onThrottleChange = { controlInput.throttle = it },
                        onBrakeReverseChange = { controlInput.brake = it },
                    )
                }
            }
        }

        // EXPANDED FULL 3 KM ROUTE MAP OVERLAY
        if (mapExpanded) {
            ExpandedRouteMapOverlay(
                track = mapTrack,
                hud = hud,
                onClose = {
                    mapExpanded = false
                    if (!pausedBeforeMap && hud.status == RaceStatus.PAUSED) {
                        renderer.setPaused(false)
                        onPauseChanged(false)
                    }
                },
            )
        }

        // PAUSED MODAL
        if (hud.status == RaceStatus.PAUSED && !mapExpanded) {
            RaceModalOverlay(
                title = stringResource(R.string.race_paused_title),
                subtitle = "${location.name}  •  ${car.name}",
                accentColor = GlacierBlue,
            ) {
                ResultStatGrid(hud)
                Spacer(modifier = Modifier.height(14.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            renderer.setPaused(false)
                            onPauseChanged(false)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NepalCrimson),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1.2f).height(48.dp).testTag("resume_button"),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.action_resume), style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp))
                    }
                    OutlinedButton(
                        onClick = { performFullRestart() },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("pause_restart_button"),
                    ) {
                        Text(stringResource(R.string.action_retry), color = EverestSnow, style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp))
                    }
                    OutlinedButton(
                        onClick = onGoHome,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(0.9f).height(48.dp).testTag("pause_home_button"),
                    ) {
                        Text(stringResource(R.string.action_home), color = EverestSnow, style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp))
                    }
                }
            }
        }

        // RACE FAILED MODAL (4th Collision — Immediate Failure)
        if (hud.status == RaceStatus.FAILED) {
            RaceModalOverlay(
                title = stringResource(R.string.race_failed_title),
                subtitle = stringResource(R.string.race_failed_subtitle),
                accentColor = DangerFlame,
                icon = {
                    Icon(Icons.Rounded.Warning, contentDescription = null, tint = DangerFlame, modifier = Modifier.size(40.dp))
                },
            ) {
                ResultStatGrid(hud)
                Spacer(modifier = Modifier.height(14.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { performFullRestart() },
                        colors = ButtonDefaults.buttonColors(containerColor = NepalCrimson),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1.2f).height(50.dp).testTag("failed_retry_button"),
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.action_retry), style = MaterialTheme.typography.labelLarge)
                    }
                    OutlinedButton(
                        onClick = onGoHome,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(50.dp).testTag("failed_home_button"),
                    ) {
                        Icon(Icons.Rounded.Home, contentDescription = null, tint = EverestSnow, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.action_home), color = EverestSnow, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        // FINISH / VICTORY MODAL
        if (hud.status == RaceStatus.COMPLETED) {
            val currentIdx = GameCatalog.locations.indexOfFirst { it.id == location.id }
            val nextLoc = GameCatalog.locations.getOrNull(currentIdx + 1)
            val canAdvanceNext = nextLoc != null && progress.level >= nextLoc.requiredLevel

            RaceModalOverlay(
                title = stringResource(R.string.race_complete_title),
                subtitle = "${location.name}  •  ${stringResource(R.string.race_complete_subtitle)}",
                accentColor = AlpineGoldBright,
                icon = {
                    Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = AlpineGoldBright, modifier = Modifier.size(42.dp))
                },
            ) {
                ResultStatGrid(hud)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Total: ${progress.totalCoins} coins  •  ${progress.totalStars} stars  •  LV ${progress.level}",
                    style = MaterialTheme.typography.labelMedium,
                    color = AlpineGoldBright,
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (canAdvanceNext && nextLoc != null) {
                        Button(
                            onClick = {
                                clearInputs()
                                onNextPlaceRace()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldSafe),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1.25f).height(48.dp).testTag("next_place_button"),
                        ) {
                            Text("NEXT: ${nextLoc.name.uppercase()}", style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp), color = ObsidianNight, maxLines = 1)
                        }
                    }
                    Button(
                        onClick = { performFullRestart() },
                        colors = ButtonDefaults.buttonColors(containerColor = NepalCrimson),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("complete_retry_button"),
                    ) {
                        Text(stringResource(R.string.action_retry), style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp))
                    }
                    OutlinedButton(
                        onClick = onGoHome,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(0.9f).height(48.dp).testTag("complete_home_button"),
                    ) {
                        Text(stringResource(R.string.action_home), color = EverestSnow, style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp))
                    }
                }
            }
        }
    }
}

@Composable
private fun RaceModalOverlay(
    title: String,
    subtitle: String,
    accentColor: Color,
    icon: @Composable (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianNight.copy(alpha = 0.72f))
            .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = SlateSurface,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.8.dp, accentColor.copy(alpha = 0.85f)),
            modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                icon?.invoke()
                Spacer(modifier = Modifier.height(4.dp))
                Text(text = title, style = MaterialTheme.typography.displayMedium.copy(fontSize = 26.sp), color = accentColor)
                Text(text = subtitle, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp), color = MutedSteel)
                Spacer(modifier = Modifier.height(14.dp))
                content()
            }
        }
    }
}

@Composable
private fun ResultStatGrid(hud: RaceHudSnapshot) {
    val secs = hud.elapsedSeconds.roundToInt()
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        StatBox("DISTANCE", String.format(Locale.US, "%.2f km", hud.distanceMeters / 1000f), GlacierBlue, Modifier.weight(1f))
        StatBox("COINS", "+${hud.coinsThisRace}", AlpineGoldBright, Modifier.weight(1f))
        StatBox("HITS", "${hud.collisions}/4", if (hud.collisions >= 4) DangerFlame else EverestSnow, Modifier.weight(1f))
        StatBox("TIME", String.format(Locale.US, "%d:%02d", secs / 60, secs % 60), EmeraldSafe, Modifier.weight(1f))
    }
}

@Composable
private fun StatBox(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .background(ObsidianNight.copy(alpha = 0.78f), RoundedCornerShape(10.dp))
            .border(1.dp, SlateOutline, RoundedCornerShape(10.dp))
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, fontSize = 14.sp), color = color)
        Text(text = label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = MutedSteel)
    }
}
