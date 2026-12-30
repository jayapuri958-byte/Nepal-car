package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.GameCatalog
import com.example.data.RaceHudSnapshot
import com.example.game3d.NepalTrack
import com.example.game3d.PropType
import com.example.ui.theme.AlpineGoldBright
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.EverestSnow
import com.example.ui.theme.GlacierBlue
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.NepalCrimson
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.SlateOutline
import com.example.ui.theme.SlateSurface
import java.util.Locale
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private data class MapRoadSample(val x: Float, val z: Float, val onBridge: Boolean)

/**
 * Compact, offline, heading-up rotating navigation mini-map rendered strictly from the live
 * 3D [NepalTrack] geometry (road curves, dirt side roads, bridges, rivers, villages, mountains,
 * start/finish markers, and player car icon).
 */
@Composable
fun RaceMiniMap(
    track: NepalTrack,
    hud: RaceHudSnapshot,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val roadSamples = remember(track.location.id) {
        buildList {
            var z = -20f
            while (z <= track.totalLength + 20f) {
                add(MapRoadSample(track.roadX(z), z, track.isOnBridge(z)))
                z += 12f
            }
        }
    }

    val remainingKm = ((hud.totalDistanceMeters - hud.distanceMeters).coerceAtLeast(0f)) / 1000f
    val cdExpand = stringResource(R.string.cd_expand_map)

    Surface(
        color = ObsidianNight.copy(alpha = 0.84f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.3.dp, if (hud.isNightPhase) Color(0xFF818CF8).copy(alpha = 0.72f) else GlacierBlue.copy(alpha = 0.68f)),
        modifier = modifier
            .width(126.dp)
            .semantics { contentDescription = cdExpand }
            .testTag("mini_map_card")
            .clip(RoundedCornerShape(14.dp))
            .clickable { onExpand() },
    ) {
        Column(modifier = Modifier.padding(4.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(94.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (hud.isNightPhase) Color(0xFF0A1224) else Color(0xFF102124)),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    // Keep the player car slightly below center so upcoming turns & road fill most of the map!
                    val carScreen = Offset(w * 0.5f, h * 0.72f)
                    val metersPerPx = 2.65f // ~260m sightline ahead
                    val scale = 1f / metersPerPx
                    val yawRad = Math.toRadians(hud.carYawDeg.toDouble())
                    val cosY = cos(yawRad).toFloat()
                    val sinY = sin(yawRad).toFloat()

                    val cx = hud.carWorldX
                    val cz = hud.carZ

                    // Screen-right in our 3D world is -X when heading +Z. Rotate by car heading (heading-up radar).
                    fun project(wx: Float, wz: Float): Offset {
                        val dx = wx - cx
                        val dz = wz - cz
                        val forward = dx * sinY + dz * cosY
                        val right = -dx * cosY + dz * sinY
                        return Offset(
                            x = carScreen.x + right * scale,
                            y = carScreen.y - forward * scale,
                        )
                    }

                    // Subtle radar range rings
                    drawCircle(
                        color = EverestSnow.copy(alpha = 0.08f),
                        radius = 30.dp.toPx(),
                        center = carScreen,
                        style = Stroke(width = 1.dp.toPx()),
                    )
                    drawCircle(
                        color = EverestSnow.copy(alpha = 0.05f),
                        radius = 58.dp.toPx(),
                        center = carScreen,
                        style = Stroke(width = 1.dp.toPx()),
                    )

                    // Nearby snow-capped mountain peak markers
                    for (m in track.mountains) {
                        if (kotlin.math.abs(m.z - cz) > 340f) continue
                        val p = project(m.x, m.z)
                        if (p.x < -20f || p.x > w + 20f || p.y < -20f || p.y > h + 20f) continue
                        drawMountainTriangle(p, radius = 6.dp.toPx(), snowColor = EverestSnow.copy(alpha = 0.72f))
                    }

                    // Flowing rivers intersecting bridges
                    for (b in track.bridges) {
                        if (b.endZ < cz - 140f || b.startZ > cz + 300f) continue
                        val midZ = (b.startZ + b.endZ) * 0.5f
                        val midX = track.roadX(midZ)
                        val r0 = project(midX - 130f, midZ)
                        val r1 = project(midX + 130f, midZ)
                        drawLine(
                            color = GlacierBlue.copy(alpha = 0.65f),
                            start = r0,
                            end = r1,
                            strokeWidth = 9.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                    }

                    // Dirt village branch side roads
                    for (sr in track.sideRoads) {
                        if (kotlin.math.abs(sr.z - cz) > 280f) continue
                        drawLine(
                            color = Color(0xFFA1784B).copy(alpha = 0.85f),
                            start = project(sr.startX, sr.z),
                            end = project(sr.endX, sr.z),
                            strokeWidth = 2.6.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                    }

                    // Village clusters (houses, village shops, pagodas)
                    for (vp in track.villageProps) {
                        if (kotlin.math.abs(vp.z - cz) > 270f) continue
                        val p = project(vp.x, vp.z)
                        if (p.x < -8f || p.x > w + 8f || p.y < -8f || p.y > h + 8f) continue
                        val color = when (vp.type) {
                            PropType.PAGODA -> AlpineGoldBright
                            PropType.VILLAGE_SHOP -> Color(0xFFFB923C)
                            else -> Color(0xFFE2B488)
                        }
                        drawCircle(
                            color = color,
                            radius = if (vp.type == PropType.PAGODA) 3.dp.toPx() else 2.2.dp.toPx(),
                            center = p,
                        )
                    }

                    // Main Nepal highway road polyline (day = slate/white, night = indigo tint, bridge = amber rail)
                    val roadPath = Path()
                    var started = false
                    for (s in roadSamples) {
                        if (s.z < cz - 140f || s.z > cz + 310f) continue
                        val pt = project(s.x, s.z)
                        if (!started) {
                            roadPath.moveTo(pt.x, pt.y)
                            started = true
                        } else {
                            roadPath.lineTo(pt.x, pt.y)
                        }
                    }
                    if (started) {
                        drawPath(
                            path = roadPath,
                            color = Color(0xFF475569),
                            style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                        )
                        drawPath(
                            path = roadPath,
                            color = EverestSnow.copy(alpha = 0.85f),
                            style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                        )
                    }

                    // Highlight bridges on top of the road
                    for (b in track.bridges) {
                        if (b.endZ < cz - 140f || b.startZ > cz + 300f) continue
                        val p0 = project(track.roadX(b.startZ), b.startZ)
                        val p1 = project(track.roadX(b.endZ), b.endZ)
                        drawLine(
                            color = AlpineGoldBright,
                            start = p0,
                            end = p1,
                            strokeWidth = 6.dp.toPx(),
                            cap = StrokeCap.Butt,
                        )
                    }

                    // Start marker & Finish destination marker
                    if (cz < 240f) {
                        val sp = project(track.roadX(0f), 0f)
                        drawCircle(color = EmeraldSafe, radius = 4.5.dp.toPx(), center = sp)
                    }
                    if (track.totalLength - cz < 320f) {
                        val fp = project(track.roadX(track.totalLength), track.totalLength)
                        drawCircle(color = NepalCrimson, radius = 5.5.dp.toPx(), center = fp)
                        drawCircle(color = EverestSnow, radius = 2.5.dp.toPx(), center = fp)
                    }

                    // Crisp Player Car Arrow Icon (always pointing upward in heading-up radar!)
                    drawCarMarker(carScreen, scale = 1.0f)
                }

                // Dynamic North compass indicator rotating opposite car heading
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(4.dp)
                        .size(18.dp)
                        .background(ObsidianNight.copy(alpha = 0.78f), CircleShape)
                        .border(0.8.dp, EverestSnow.copy(alpha = 0.35f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "N",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold),
                        color = NepalCrimson,
                    )
                }

                // Expand icon badge (top-right inside mini-map)
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(20.dp)
                        .background(ObsidianNight.copy(alpha = 0.78f), CircleShape)
                        .border(0.8.dp, GlacierBlue.copy(alpha = 0.6f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInFull,
                        contentDescription = null,
                        tint = GlacierBlue,
                        modifier = Modifier.size(11.dp),
                    )
                }
            }

            // Remaining distance readout strip beneath map
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = String.format(Locale.US, "%.2f km left", remainingKm),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                    color = EverestSnow,
                    modifier = Modifier.testTag("mini_map_remaining"),
                )
                Text(
                    text = "MAP",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold),
                    color = GlacierBlue,
                )
            }
        }
    }
}

/**
 * Full-route expanded offline map overlay showing the entire 3.0 km winding Nepal highway,
 * day/night 1.5 km split, rivers & bridges, villages, dirt branch lanes, snow peaks,
 * start/finish markers, remaining distance, and live player car position & direction.
 */
@Composable
fun ExpandedRouteMapOverlay(
    track: NepalTrack,
    hud: RaceHudSnapshot,
    onClose: () -> Unit,
) {
    BackHandler { onClose() }

    val roadSamples = remember(track.location.id) {
        buildList {
            var z = 0f
            while (z <= track.totalLength) {
                add(MapRoadSample(track.roadX(z), z, track.isOnBridge(z)))
                z += 15f
            }
        }
    }
    val remainingKm = ((hud.totalDistanceMeters - hud.distanceMeters).coerceAtLeast(0f)) / 1000f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianNight.copy(alpha = 0.82f))
            .padding(18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = SlateSurface,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.6.dp, GlacierBlue.copy(alpha = 0.78f)),
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize()
                .testTag("expanded_map_overlay"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column {
                            Text(
                                text = "${track.location.name.uppercase()} — ROUTE MAP",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, fontSize = 15.sp),
                                color = EverestSnow,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = String.format(Locale.US, "Remaining: %.2f km / 3.00 km", remainingKm),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = AlpineGoldBright,
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Icon(
                                        imageVector = if (hud.isNightPhase) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                                        contentDescription = null,
                                        tint = if (hud.isNightPhase) Color(0xFFA5B4FC) else AlpineGoldBright,
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Text(
                                        text = if (hud.isNightPhase) "Night Zone (1.5–3.0 km)" else "Day Zone (0–1.5 km)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MutedSteel,
                                    )
                                }
                            }
                        }
                    }

                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .background(ObsidianNight.copy(alpha = 0.8f), CircleShape)
                            .border(1.dp, SlateOutline, CircleShape)
                            .testTag("close_map_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_close_map),
                            tint = EverestSnow,
                        )
                    }
                }

                // Full 3 km Horizontal Route Map Canvas (Start Left -> 1.5km Night Split -> Finish Right)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF0B1626))
                        .border(1.dp, SlateOutline, RoundedCornerShape(14.dp)),
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val padX = 34.dp.toPx()
                        val padY = 24.dp.toPx()
                        val drawW = (size.width - padX * 2f).coerceAtLeast(10f)
                        val drawH = (size.height - padY * 2f).coerceAtLeast(10f)

                        var minX = Float.MAX_VALUE
                        var maxX = Float.MIN_VALUE
                        for (s in roadSamples) {
                            minX = min(minX, s.x)
                            maxX = max(maxX, s.x)
                        }
                        val lateralRange = max(140f, (maxX - minX) * 0.5f + 165f)
                        val centerX = (minX + maxX) * 0.5f

                        fun mapPt(wx: Float, wz: Float): Offset {
                            val u = (wz / track.totalLength).coerceIn(-0.02f, 1.06f)
                            val sx = padX + u * drawW
                            val sy = padY + drawH * 0.5f - ((wx - centerX) / (lateralRange * 2f)) * drawH
                            return Offset(sx, sy)
                        }

                        // Day Zone vs Night Zone subtle background split at 1.5 km!
                        val splitX = mapPt(centerX, GameCatalog.DAY_DISTANCE_METERS).x
                        drawRect(
                            color = Color(0xFF14312C).copy(alpha = 0.55f),
                            topLeft = Offset.Zero,
                            size = androidx.compose.ui.geometry.Size(splitX, size.height),
                        )
                        drawRect(
                            color = Color(0xFF0E1535).copy(alpha = 0.65f),
                            topLeft = Offset(splitX, 0f),
                            size = androidx.compose.ui.geometry.Size(size.width - splitX, size.height),
                        )
                        drawLine(
                            color = Color(0xFF818CF8).copy(alpha = 0.65f),
                            start = Offset(splitX, 0f),
                            end = Offset(splitX, size.height),
                            strokeWidth = 1.5.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
                        )

                        // Rivers under bridges
                        for (b in track.bridges) {
                            val midZ = (b.startZ + b.endZ) * 0.5f
                            val rx = mapPt(track.roadX(midZ), midZ).x
                            drawLine(
                                color = GlacierBlue.copy(alpha = 0.55f),
                                start = Offset(rx, 0f),
                                end = Offset(rx, size.height),
                                strokeWidth = 10.dp.toPx(),
                            )
                        }

                        // Mountains ringing the route
                        for (m in track.mountains) {
                            if (m.z > track.totalLength + 20f) continue
                            val pt = mapPt(m.x, m.z)
                            drawMountainTriangle(pt, radius = 6.5.dp.toPx(), snowColor = EverestSnow.copy(alpha = 0.68f))
                        }

                        // Dirt village branch lanes
                        for (sr in track.sideRoads) {
                            drawLine(
                                color = Color(0xFFB58652).copy(alpha = 0.8f),
                                start = mapPt(sr.startX, sr.z),
                                end = mapPt(sr.endX, sr.z),
                                strokeWidth = 2.5.dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                        }

                        // Villages (houses, shops, pagodas)
                        for (vp in track.villageProps) {
                            val pt = mapPt(vp.x, vp.z)
                            val col = when (vp.type) {
                                PropType.PAGODA -> AlpineGoldBright
                                PropType.VILLAGE_SHOP -> Color(0xFFFB923C)
                                else -> Color(0xFFE2B488)
                            }
                            drawCircle(color = col, radius = 2.4.dp.toPx(), center = pt)
                        }

                        // Main curved road
                        val path = Path()
                        roadSamples.forEachIndexed { idx, s ->
                            val pt = mapPt(s.x, s.z)
                            if (idx == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
                        }
                        drawPath(
                            path = path,
                            color = Color(0xFF64748B),
                            style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                        )
                        drawPath(
                            path = path,
                            color = EverestSnow.copy(alpha = 0.9f),
                            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                        )

                        // Driven progress highlight along road
                        val drivenPath = Path()
                        var hasDriven = false
                        for (s in roadSamples) {
                            if (s.z > hud.carZ) break
                            val pt = mapPt(s.x, s.z)
                            if (!hasDriven) {
                                drivenPath.moveTo(pt.x, pt.y)
                                hasDriven = true
                            } else {
                                drivenPath.lineTo(pt.x, pt.y)
                            }
                        }
                        if (hasDriven) {
                            drawPath(
                                path = drivenPath,
                                color = EmeraldSafe,
                                style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                            )
                        }

                        // Bridge deck highlights
                        for (b in track.bridges) {
                            drawLine(
                                color = AlpineGoldBright,
                                start = mapPt(track.roadX(b.startZ), b.startZ),
                                end = mapPt(track.roadX(b.endZ), b.endZ),
                                strokeWidth = 6.dp.toPx(),
                                cap = StrokeCap.Butt,
                            )
                        }

                        // Start & Finish badges
                        val startPt = mapPt(track.roadX(0f), 0f)
                        drawCircle(color = EmeraldSafe, radius = 7.dp.toPx(), center = startPt)
                        drawCircle(color = ObsidianNight, radius = 3.dp.toPx(), center = startPt)

                        val endPt = mapPt(track.roadX(track.totalLength), track.totalLength)
                        drawCircle(color = NepalCrimson, radius = 7.5.dp.toPx(), center = endPt)
                        drawCircle(color = EverestSnow, radius = 3.2.dp.toPx(), center = endPt)

                        // Live Car Arrow Marker rotated along horizontal route direction
                        val carPt = mapPt(hud.carWorldX, hud.carZ)
                        val yawScreen = 90f - hud.carYawDeg
                        rotate(degrees = yawScreen, pivot = carPt) {
                            drawCarMarker(carPt, scale = 1.25f)
                        }
                    }

                    // Zone labels pinned cleanly at top corners inside map
                    Text(
                        text = "START (0 km)",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                        color = EmeraldSafe,
                        modifier = Modifier.align(Alignment.TopStart).padding(10.dp),
                    )
                    Text(
                        text = "1.5 km NIGHTFALL",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                        color = Color(0xFFA5B4FC),
                        modifier = Modifier.align(Alignment.TopCenter).padding(top = 10.dp),
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.align(Alignment.TopEnd).padding(10.dp),
                    ) {
                        Icon(Icons.Rounded.Flag, contentDescription = null, tint = NepalCrimson, modifier = Modifier.size(12.dp))
                        Text(
                            text = "FINISH (3 km)",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                            color = NepalCrimson,
                        )
                    }
                }

                // Compact Legend Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MapLegendDot(color = EmeraldSafe, label = "Driven")
                    MapLegendDot(color = GlacierBlue, label = "River")
                    MapLegendDot(color = AlpineGoldBright, label = "Bridge")
                    MapLegendDot(color = Color(0xFFFB923C), label = "Village/Shop")
                    MapLegendDot(color = Color(0xFFB58652), label = "Side Rd")
                    MapLegendDot(color = EverestSnow, label = "Peak")
                    MapLegendDot(color = NepalCrimson, label = "Car / Finish")
                }
            }
        }
    }
}

@Composable
private fun MapLegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(color, CircleShape),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = MutedSteel,
        )
    }
}

private fun DrawScope.drawMountainTriangle(center: Offset, radius: Float, snowColor: Color) {
    val peak = Path().apply {
        moveTo(center.x, center.y - radius)
        lineTo(center.x - radius * 0.95f, center.y + radius * 0.7f)
        lineTo(center.x + radius * 0.95f, center.y + radius * 0.7f)
        close()
    }
    drawPath(peak, color = Color(0xFF475569).copy(alpha = 0.75f))
    val cap = Path().apply {
        moveTo(center.x, center.y - radius)
        lineTo(center.x - radius * 0.44f, center.y - radius * 0.12f)
        lineTo(center.x + radius * 0.44f, center.y - radius * 0.12f)
        close()
    }
    drawPath(cap, color = snowColor)
}

private fun DrawScope.drawCarMarker(center: Offset, scale: Float) {
    val r = 7.dp.toPx() * scale
    // Soft glowing beacon halo under car arrow
    drawCircle(
        color = NepalCrimson.copy(alpha = 0.35f),
        radius = r * 1.45f,
        center = center,
    )
    // Sharp directional racing arrow representing player car
    val arrow = Path().apply {
        moveTo(center.x, center.y - r * 1.25f)
        lineTo(center.x + r * 0.85f, center.y + r * 0.95f)
        lineTo(center.x, center.y + r * 0.42f)
        lineTo(center.x - r * 0.85f, center.y + r * 0.95f)
        close()
    }
    drawPath(arrow, color = NepalCrimson)
    drawPath(arrow, color = EverestSnow, style = Stroke(width = 1.4.dp.toPx()))
}
