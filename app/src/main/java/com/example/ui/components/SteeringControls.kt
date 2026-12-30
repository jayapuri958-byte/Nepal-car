package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.AlpineGold
import com.example.ui.theme.DangerFlame
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.EverestSnow
import com.example.ui.theme.GlacierBlue
import com.example.ui.theme.NepalCrimson
import com.example.ui.theme.ObsidianNight
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.pow
import kotlin.math.sign

/**
 * Interactive 3D-styled racing steering wheel that supports smooth drag rotation
 * and springs automatically back to center when released.
 */
@Composable
fun SteeringWheelControl(
    wheelSize: Dp,
    onSteerChanged: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    var targetAngleDeg by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }

    val displayAngle by animateFloatAsState(
        targetValue = targetAngleDeg,
        animationSpec = if (isDragging) spring(stiffness = 1400f) else spring(dampingRatio = 0.72f, stiffness = 340f),
        label = "wheel_rotation",
    )

    val cd = stringResource(R.string.cd_steering_wheel)

    Box(
        modifier = modifier
            .size(wheelSize)
            .semantics { contentDescription = cd }
            .testTag("steering_wheel")
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    isDragging = true
                    val center = Offset(size.width / 2f, size.height / 2f)

                    fun updateFromPos(pos: Offset) {
                        val dx = pos.x - center.x
                        val dy = pos.y - center.y
                        val radialDeg = (atan2(dx, -dy) * (180.0 / PI)).toFloat()
                        val clamped = radialDeg.coerceIn(-105f, 105f)
                        targetAngleDeg = clamped
                        val raw = (clamped / 86f).coerceIn(-1f, 1f)
                        // Gentle progressive curve gives silky straight-line control and crisp hairpin turns
                        val curved = sign(raw) * abs(raw).pow(1.22f)
                        onSteerChanged(curved)
                    }

                    updateFromPos(down.position)
                    val pointerId = down.id
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                        if (!change.pressed) break
                        change.consume()
                        updateFromPos(change.position)
                    }
                    isDragging = false
                    targetAngleDeg = 0f
                    onSteerChanged(0f)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val minDim = size.minDimension
            val radius = minDim * 0.42f
            val center = Offset(size.width / 2f, size.height / 2f)
            val rimWidth = (radius * 0.24f).coerceIn(13.dp.toPx(), 20.dp.toPx())
            val steerIntensity = (abs(displayAngle) / 90f).coerceIn(0f, 1f)

            // Outer translucent cockpit housing ring with subtle steer-intensity glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ObsidianNight.copy(alpha = 0.62f),
                        ObsidianNight.copy(alpha = 0.36f),
                    ),
                    center = center,
                    radius = radius + rimWidth * 0.9f,
                ),
                radius = radius + rimWidth * 0.85f,
                center = center,
            )
            drawCircle(
                color = if (isDragging) {
                    AlpineGold.copy(alpha = 0.35f + steerIntensity * 0.45f)
                } else {
                    EverestSnow.copy(alpha = 0.16f)
                },
                radius = radius + rimWidth * 0.85f,
                center = center,
                style = Stroke(width = if (isDragging) 2.5.dp.toPx() else 1.6.dp.toPx()),
            )

            // Fixed top center reference notch on housing
            drawLine(
                color = EverestSnow.copy(alpha = 0.45f),
                start = Offset(center.x, center.y - radius - rimWidth * 1.05f),
                end = Offset(center.x, center.y - radius - rimWidth * 0.58f),
                strokeWidth = 2.5.dp.toPx(),
                cap = StrokeCap.Round,
            )

            rotate(degrees = displayAngle, pivot = center) {
                // Soft inner shadow behind the rim for tactile 3D depth
                drawCircle(
                    color = Color.Black.copy(alpha = 0.45f),
                    radius = radius + 2.dp.toPx(),
                    center = Offset(center.x, center.y + 3.dp.toPx()),
                    style = Stroke(width = rimWidth),
                )

                // Thick sculpted leather & carbon racing rim
                drawCircle(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            Color(0xFF1E293B),
                            Color(0xFF3F4C5E),
                            Color(0xFF0F172A),
                            Color(0xFF334155),
                            Color(0xFF111827),
                            Color(0xFF3F4C5E),
                            Color(0xFF1E293B),
                        ),
                        center = center,
                    ),
                    radius = radius,
                    center = center,
                    style = Stroke(width = rimWidth),
                )

                // Specular highlight arc along upper leather rim
                drawArc(
                    color = EverestSnow.copy(alpha = 0.16f),
                    startAngle = -145f,
                    sweepAngle = 110f,
                    useCenter = false,
                    topLeft = Offset(center.x - radius + rimWidth * 0.18f, center.y - radius + rimWidth * 0.18f),
                    size = androidx.compose.ui.geometry.Size(
                        (radius - rimWidth * 0.18f) * 2f,
                        (radius - rimWidth * 0.18f) * 2f,
                    ),
                    style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round),
                )

                // Thumb grip bolsters (left and right ergonomic contours)
                drawArc(
                    color = Color(0xFF475569).copy(alpha = 0.85f),
                    startAngle = 158f,
                    sweepAngle = 44f,
                    useCenter = false,
                    topLeft = Offset(center.x - radius, center.y - radius),
                    size = androidx.compose.ui.geometry.Size(radius * 2f, radius * 2f),
                    style = Stroke(width = rimWidth + 2.dp.toPx(), cap = StrokeCap.Round),
                )
                drawArc(
                    color = Color(0xFF475569).copy(alpha = 0.85f),
                    startAngle = -22f,
                    sweepAngle = 44f,
                    useCenter = false,
                    topLeft = Offset(center.x - radius, center.y - radius),
                    size = androidx.compose.ui.geometry.Size(radius * 2f, radius * 2f),
                    style = Stroke(width = rimWidth + 2.dp.toPx(), cap = StrokeCap.Round),
                )

                // Top crimson racing 12-o'clock center band
                drawLine(
                    color = if (isDragging) AlpineGold else NepalCrimson,
                    start = Offset(center.x, center.y - radius - rimWidth * 0.56f),
                    end = Offset(center.x, center.y - radius + rimWidth * 0.56f),
                    strokeWidth = (rimWidth * 0.58f).coerceAtLeast(8.dp.toPx()),
                    cap = StrokeCap.Round,
                )

                // Brushed aluminum 3-spoke core
                val spokeColor = Color(0xFF64748B)
                val spokeHighlight = Color(0xFF94A3B8)
                val spokeW = (radius * 0.19f).coerceAtLeast(10.dp.toPx())
                drawLine(
                    color = spokeColor,
                    start = Offset(center.x - radius + rimWidth * 0.35f, center.y + radius * 0.04f),
                    end = Offset(center.x + radius - rimWidth * 0.35f, center.y + radius * 0.04f),
                    strokeWidth = spokeW,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = spokeHighlight.copy(alpha = 0.45f),
                    start = Offset(center.x - radius + rimWidth * 0.5f, center.y + radius * 0.01f),
                    end = Offset(center.x + radius - rimWidth * 0.5f, center.y + radius * 0.01f),
                    strokeWidth = spokeW * 0.25f,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = spokeColor,
                    start = Offset(center.x, center.y),
                    end = Offset(center.x, center.y + radius - rimWidth * 0.35f),
                    strokeWidth = spokeW * 1.12f,
                    cap = StrokeCap.Round,
                )

                // Crimson stitching accent on left & right grips
                drawArc(
                    color = NepalCrimson.copy(alpha = 0.85f),
                    startAngle = 148f,
                    sweepAngle = 64f,
                    useCenter = false,
                    topLeft = Offset(center.x - radius, center.y - radius),
                    size = androidx.compose.ui.geometry.Size(radius * 2f, radius * 2f),
                    style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round),
                )
                drawArc(
                    color = NepalCrimson.copy(alpha = 0.85f),
                    startAngle = -32f,
                    sweepAngle = 64f,
                    useCenter = false,
                    topLeft = Offset(center.x - radius, center.y - radius),
                    size = androidx.compose.ui.geometry.Size(radius * 2f, radius * 2f),
                    style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round),
                )

                // Sculpted center hub with mountain crest
                val hubR = radius * 0.36f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF475569), Color(0xFF0F172A)),
                        center = Offset(center.x - hubR * 0.25f, center.y - hubR * 0.25f),
                        radius = hubR * 1.35f,
                    ),
                    radius = hubR,
                    center = center,
                )
                drawCircle(
                    color = if (isDragging) AlpineGold else NepalCrimson,
                    radius = hubR,
                    center = center,
                    style = Stroke(width = 2.6.dp.toPx()),
                )
                // Twin-peak Himalayan emblem inside hub
                val crestW = hubR * 0.56f
                val crestH = hubR * 0.44f
                drawLine(
                    color = EverestSnow.copy(alpha = 0.94f),
                    start = Offset(center.x - crestW, center.y + crestH * 0.55f),
                    end = Offset(center.x - crestW * 0.12f, center.y - crestH * 0.82f),
                    strokeWidth = 2.8.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = EverestSnow.copy(alpha = 0.94f),
                    start = Offset(center.x - crestW * 0.12f, center.y - crestH * 0.82f),
                    end = Offset(center.x + crestW * 0.38f, center.y + crestH * 0.25f),
                    strokeWidth = 2.6.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = EverestSnow.copy(alpha = 0.94f),
                    start = Offset(center.x + crestW * 0.08f, center.y + crestH * 0.15f),
                    end = Offset(center.x + crestW * 0.46f, center.y - crestH * 0.45f),
                    strokeWidth = 2.6.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = EverestSnow.copy(alpha = 0.94f),
                    start = Offset(center.x + crestW * 0.46f, center.y - crestH * 0.45f),
                    end = Offset(center.x + crestW, center.y + crestH * 0.55f),
                    strokeWidth = 2.8.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}

/**
 * Multi-touch holdable brassy dual-tone car horn button for the cockpit HUD.
 */
@Composable
fun HornButton(
    onPressedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    HoldControlButton(
        label = "HORN",
        contentDescription = stringResource(R.string.cd_horn),
        accent = AlpineGold,
        width = 58.dp,
        height = 58.dp,
        testTag = "horn_button",
        onPressedChange = onPressedChange,
        shape = CircleShape,
        modifier = modifier,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Rounded.Campaign,
                contentDescription = null,
                tint = AlpineGold,
                modifier = Modifier.size(24.dp),
            )
            Text(
                text = "HORN",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                ),
                color = EverestSnow,
            )
        }
    }
}

/**
 * Alternative Arrow steering buttons mode (selectable inside Settings).
 */
@Composable
fun ArrowSteeringPad(
    onLeftChanged: (Boolean) -> Unit,
    onRightChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HoldControlButton(
            label = "L",
            contentDescription = stringResource(R.string.cd_steer_left),
            accent = GlacierBlue,
            width = 72.dp,
            height = 72.dp,
            testTag = "steer_left_btn",
            onPressedChange = onLeftChanged,
            shape = CircleShape,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                contentDescription = null,
                tint = EverestSnow,
                modifier = Modifier.size(38.dp),
            )
        }
        HoldControlButton(
            label = "R",
            contentDescription = stringResource(R.string.cd_steer_right),
            accent = GlacierBlue,
            width = 72.dp,
            height = 72.dp,
            testTag = "steer_right_btn",
            onPressedChange = onRightChanged,
            shape = CircleShape,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = EverestSnow,
                modifier = Modifier.size(38.dp),
            )
        }
    }
}

/**
 * Spacious two-pedal mobile racing cluster at bottom-right:
 * - Brake / Reverse: Applies brakes while moving forward; after stopping, continuing to hold moves backward.
 * - Accelerator (GAS): Large forward throttle pedal; releasing coasts naturally.
 */
@Composable
fun PedalsControlCluster(
    isReversing: Boolean,
    isBraking: Boolean,
    carSpeedMps: Float,
    onThrottleChange: (Boolean) -> Unit,
    onBrakeReverseChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val showReverseAccent = isReversing || carSpeedMps < -0.15f
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        // Large Unified Brake / Reverse Pedal
        HoldControlButton(
            label = if (showReverseAccent) "REV" else "BRAKE",
            contentDescription = stringResource(R.string.cd_brake_reverse),
            accent = if (showReverseAccent) AlpineGold else DangerFlame,
            width = 84.dp,
            height = 108.dp,
            testTag = "brake_reverse_button",
            activeOverride = isReversing || isBraking,
            onPressedChange = onBrakeReverseChange,
            shape = RoundedCornerShape(18.dp),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .width(34.dp)
                        .height(4.dp)
                        .background(
                            if (showReverseAccent) AlpineGold else DangerFlame.copy(alpha = 0.9f),
                            RoundedCornerShape(2.dp),
                        ),
                )
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = if (showReverseAccent) AlpineGold else EverestSnow,
                    modifier = Modifier.size(30.dp),
                )
                Text(
                    text = if (showReverseAccent) "REV" else "BRK",
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                    color = if (showReverseAccent) AlpineGold else EverestSnow,
                )
                Text(
                    text = if (showReverseAccent) "REVERSE" else "HOLD REV",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold),
                    color = EverestSnow.copy(alpha = 0.65f),
                )
            }
        }

        // Extra-Large Tall Accelerator Pedal
        HoldControlButton(
            label = "GAS",
            contentDescription = stringResource(R.string.cd_accelerator),
            accent = EmeraldSafe,
            width = 92.dp,
            height = 132.dp,
            testTag = "accelerator_button",
            onPressedChange = onThrottleChange,
            shape = RoundedCornerShape(18.dp),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowUp,
                    contentDescription = null,
                    tint = EverestSnow,
                    modifier = Modifier.size(34.dp),
                )
                Icon(
                    imageVector = Icons.Rounded.Speed,
                    contentDescription = null,
                    tint = EmeraldSafe,
                    modifier = Modifier.size(24.dp),
                )
                Text(
                    text = "GAS",
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                    color = EverestSnow,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Text(
                    text = "HOLD",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold),
                    color = EmeraldSafe.copy(alpha = 0.9f),
                )
            }
        }
    }
}

@Composable
private fun HoldControlButton(
    label: String,
    contentDescription: String,
    accent: Color,
    width: Dp,
    height: Dp,
    testTag: String,
    onPressedChange: (Boolean) -> Unit,
    activeOverride: Boolean = false,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(16.dp),
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    var pressed by remember { mutableStateOf(false) }
    val active = pressed || activeOverride

    Box(
        modifier = modifier
            .width(width)
            .height(height)
            .shadow(if (active) 2.dp else 8.dp, shape)
            .clip(shape)
            .background(
                if (active) {
                    Brush.verticalGradient(listOf(accent.copy(alpha = 0.62f), ObsidianNight.copy(alpha = 0.88f)))
                } else {
                    Brush.verticalGradient(listOf(ObsidianNight.copy(alpha = 0.68f), ObsidianNight.copy(alpha = 0.84f)))
                }
            )
            .border(
                width = if (active) 2.2.dp else 1.4.dp,
                color = if (active) accent else EverestSnow.copy(alpha = 0.25f),
                shape = shape,
            )
            .semantics { this.contentDescription = contentDescription }
            .testTag(testTag)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    onPressedChange(true)
                    val id = down.id
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == id } ?: break
                        if (!change.pressed) break
                        change.consume()
                    }
                    pressed = false
                    onPressedChange(false)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}
