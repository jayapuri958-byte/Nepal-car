package com.example.game3d

import com.example.data.GameCatalog
import com.example.data.NepalLocation
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

enum class ObstacleKind {
    BOULDER,
    BARRIER,
    CONE_CLUSTER,
}

data class RoadObstacle(
    val id: Int,
    val z: Float,
    val lateralOffset: Float, // relative to road centerline
    val kind: ObstacleKind,
    val halfWidth: Float,
    val halfLength: Float,
    val scale: Float,
    val yawDeg: Float,
)

data class RoadCoin(
    val id: Int,
    val z: Float,
    val lateralOffset: Float,
    var collected: Boolean = false,
)

data class BridgeSpan(
    val startZ: Float,
    val endZ: Float,
    val riverLevelY: Float,
)

data class MountainMarker(
    val x: Float,
    val baseY: Float,
    val z: Float,
    val radius: Float,
    val height: Float,
)

data class SideRoadLane(
    val startX: Float,
    val endX: Float,
    val z: Float,
    val side: Float, // -1f or +1f
)

data class WorldProp(
    val x: Float,
    val y: Float,
    val z: Float,
    val scale: Float,
    val yawDeg: Float,
    val type: PropType,
)

enum class PropType {
    PINE_TREE,
    ROUND_TREE,
    HOUSE,
    VILLAGE_SHOP,
    PAGODA,
    PRAYER_ARCH,
    FINISH_ARCH,
    LANTERN_POST,
    ELECTRIC_POLE,
    FARM_PATCH,
    CHEVRON_SIGN,
}

class NepalTrack(val location: NepalLocation) {
    val totalLength: Float = GameCatalog.RACE_LENGTH_METERS
    val roadWidth: Float = location.roadWidth
    val halfRoad: Float = roadWidth * 0.5f

    val bridges: List<BridgeSpan>
    val obstacles: List<RoadObstacle>
    val coins: MutableList<RoadCoin>
    val props: List<WorldProp>
    val mountains: List<MountainMarker>
    val sideRoads: List<SideRoadLane>
    val villageProps: List<WorldProp>

    private val seedFloat = location.seed.toFloat()

    init {
        val rng = Random(location.seed * 7919)

        // Four dramatic river bridge crossings across the 3 km course (2 in day, 2 in night)
        bridges = listOf(
            BridgeSpan(startZ = 420f, endZ = 515f, riverLevelY = roadY(468f) - 10.5f),
            BridgeSpan(startZ = 1090f, endZ = 1190f, riverLevelY = roadY(1140f) - 11.5f),
            BridgeSpan(startZ = 1860f, endZ = 1960f, riverLevelY = roadY(1910f) - 11.0f),
            BridgeSpan(startZ = 2490f, endZ = 2595f, riverLevelY = roadY(2542f) - 12.0f),
        )

        // Place coins FAR APART along the road (minimum 64m - 88m spacing, never bunched!)
        val coinList = mutableListOf<RoadCoin>()
        var cz = 75f
        var cid = 0
        while (cz < totalLength - 80f) {
            val laneChoices = floatArrayOf(-halfRoad * 0.55f, 0f, halfRoad * 0.55f)
            val lane = laneChoices[rng.nextInt(laneChoices.size)]
            coinList.add(RoadCoin(id = cid++, z = cz, lateralOffset = lane))
            // Wide spacing: 64m to 86m apart so each coin is a distinct sightline target
            cz += 64f + rng.nextFloat() * 22f
        }
        coins = coinList

        // Fair, clearly spaced obstacles that never completely block a coin or overlap bridges poorly
        val obsList = mutableListOf<RoadObstacle>()
        var oz = 115f
        var oid = 0
        val stepBase = (92f / location.obstacleDensity).coerceIn(58f, 118f)
        while (oz < totalLength - 95f) {
            // Leave bridge center decks slightly cleaner, with occasional barrier on approach/exit
            val nearCoin = coinList.firstOrNull { abs(it.z - oz) < 14f }
            val lane = if (nearCoin != null) {
                // Place obstacle on opposite lane so players can smoothly steer around
                if (nearCoin.lateralOffset >= 0f) -halfRoad * 0.52f else halfRoad * 0.52f
            } else {
                val options = floatArrayOf(-halfRoad * 0.56f, -halfRoad * 0.14f, halfRoad * 0.16f, halfRoad * 0.56f)
                options[rng.nextInt(options.size)]
            }

            val roll = rng.nextFloat()
            val kind = when {
                roll < 0.42f -> ObstacleKind.BOULDER
                roll < 0.78f -> ObstacleKind.BARRIER
                else -> ObstacleKind.CONE_CLUSTER
            }
            val (hw, hl, sc) = when (kind) {
                ObstacleKind.BOULDER -> Triple(1.25f, 1.2f, 1.0f + rng.nextFloat() * 0.35f)
                ObstacleKind.BARRIER -> Triple(1.75f, 0.75f, 1.0f)
                ObstacleKind.CONE_CLUSTER -> Triple(1.15f, 0.9f, 1.0f)
            }
            obsList.add(
                RoadObstacle(
                    id = oid++,
                    z = oz,
                    lateralOffset = lane,
                    kind = kind,
                    halfWidth = hw,
                    halfLength = hl,
                    scale = sc,
                    yawDeg = if (kind == ObstacleKind.BOULDER) rng.nextFloat() * 360f else (rng.nextFloat() - 0.5f) * 14f,
                )
            )
            oz += stepBase + rng.nextFloat() * 44f
        }
        obstacles = obsList

        // Scenery props: pine forests, round trees, Nepali villages, pagodas, prayer flags, lanterns
        val propList = mutableListOf<WorldProp>()

        // Prayer flag arches along key stretches
        val archStep = 280f
        var az = 180f
        while (az < totalLength - 180f) {
            if (!isOnBridge(az)) {
                propList.add(
                    WorldProp(
                        x = roadX(az),
                        y = roadY(az),
                        z = az,
                        scale = 1f,
                        yawDeg = Math.toDegrees(roadYawRad(az).toDouble()).toFloat(),
                        type = PropType.PRAYER_ARCH,
                    )
                )
            }
            az += archStep
        }

        // Start & Finish arches
        propList.add(WorldProp(roadX(28f), roadY(28f), 28f, 1f, Math.toDegrees(roadYawRad(28f).toDouble()).toFloat(), PropType.PRAYER_ARCH))
        propList.add(WorldProp(roadX(totalLength), roadY(totalLength), totalLength, 1f, Math.toDegrees(roadYawRad(totalLength).toDouble()).toFloat(), PropType.FINISH_ARCH))

        // Bridge lantern posts so night crossings glow warmly
        for (bridge in bridges) {
            var lz = bridge.startZ + 8f
            while (lz <= bridge.endZ - 6f) {
                val cx = roadX(lz)
                val cy = roadY(lz)
                propList.add(WorldProp(cx - halfRoad - 0.6f, cy, lz, 1f, 0f, PropType.LANTERN_POST))
                propList.add(WorldProp(cx + halfRoad + 0.6f, cy, lz, 1f, 180f, PropType.LANTERN_POST))
                lz += 22f
            }
        }

        // Roadside trees & hillside villages from z = -40m to totalLength + 240m
        var pz = -20f
        while (pz < totalLength + 220f) {
            val onBridge = isNearBridge(pz, 14f)
            if (!onBridge) {
                val cx = roadX(pz)
                val cy = roadY(pz)

                // Left & right forests
                if (rng.nextFloat() < (0.72f * location.treeDensity).coerceAtMost(0.95f)) {
                    for (side in intArrayOf(-1, 1)) {
                        if (rng.nextFloat() < 0.78f) {
                            val distFromEdge = 5.5f + rng.nextFloat() * 34f
                            val tx = cx + side * (halfRoad + distFromEdge)
                            val ty = terrainHeight(tx, pz)
                            val isPine = rng.nextFloat() < if (location.id == "chitwan") 0.25f else 0.72f
                            propList.add(
                                WorldProp(
                                    x = tx,
                                    y = ty - 0.25f,
                                    z = pz + (rng.nextFloat() - 0.5f) * 8f,
                                    scale = 0.85f + rng.nextFloat() * 0.85f,
                                    yawDeg = rng.nextFloat() * 360f,
                                    type = if (isPine) PropType.PINE_TREE else PropType.ROUND_TREE,
                                )
                            )
                        }
                    }
                }

                // Hillside village clusters: traditional houses, small village shops, pagodas, and green farms
                val villageWave = sin((pz * 0.014f) + seedFloat * 0.1f)
                if (villageWave > (0.62f - 0.18f * location.villageDensity) && rng.nextFloat() < 0.68f * location.villageDensity) {
                    val side = if (rng.nextBoolean()) -1f else 1f
                    val distFromRoad = if (rng.nextFloat() < 0.36f) 8.2f + rng.nextFloat() * 6f else 14f + rng.nextFloat() * 26f
                    val hx = cx + side * (halfRoad + distFromRoad)
                    val hy = terrainHeight(hx, pz)
                    val roll = rng.nextFloat()
                    val propType = when {
                        roll < 0.10f -> PropType.PAGODA
                        roll < 0.36f && distFromRoad < 15.5f -> PropType.VILLAGE_SHOP
                        else -> PropType.HOUSE
                    }
                    propList.add(
                        WorldProp(
                            x = hx,
                            y = hy - 0.35f,
                            z = pz,
                            scale = if (propType == PropType.PAGODA) 1.05f + rng.nextFloat() * 0.25f else 0.92f + rng.nextFloat() * 0.38f,
                            yawDeg = if (side < 0) 90f + (rng.nextFloat() - 0.5f) * 20f else -90f + (rng.nextFloat() - 0.5f) * 20f,
                            type = propType,
                        )
                    )
                }

                // Lush green terraced farm & rice-paddy fields along hillsides
                if (rng.nextFloat() < 0.42f && location.id != "mustang") {
                    val side = if (rng.nextBoolean()) -1f else 1f
                    val fx = cx + side * (halfRoad + 14f + rng.nextFloat() * 24f)
                    val fy = terrainHeight(fx, pz)
                    propList.add(
                        WorldProp(
                            x = fx,
                            y = fy + 0.08f,
                            z = pz + (rng.nextFloat() - 0.5f) * 6f,
                            scale = 0.85f + rng.nextFloat() * 0.55f,
                            yawDeg = Math.toDegrees(roadYawRad(pz).toDouble()).toFloat() + (rng.nextFloat() - 0.5f) * 14f,
                            type = PropType.FARM_PATCH,
                        )
                    )
                }

                // Electric utility poles along the highway shoulder every ~48m
                if ((pz.toInt() % 48) < 16 && pz > 35f && pz < totalLength - 40f) {
                    val side = -1f
                    val ex = cx + side * (halfRoad + 2.3f)
                    val ey = cy - 0.1f
                    propList.add(WorldProp(ex, ey, pz, 1f, 0f, PropType.ELECTRIC_POLE))
                }

                // Yellow-black chevron curve warning signs on sharp mountain bends
                val slopeX = roadSlopeDXDZ(pz)
                if (abs(slopeX) > 0.28f && (pz.toInt() % 32) < 16) {
                    val outside = if (slopeX > 0f) -1f else 1f
                    val sx = cx + outside * (halfRoad + 1.55f)
                    propList.add(
                        WorldProp(
                            x = sx,
                            y = cy,
                            z = pz,
                            scale = 1f,
                            yawDeg = if (outside < 0) -14f else 14f,
                            type = PropType.CHEVRON_SIGN,
                        )
                    )
                }

                // Occasional night milestone lantern near village turns
                if (pz > 1350f && (pz.toInt() % 96 < 16)) {
                    val side = if (((pz / 96f).toInt() % 2) == 0) -1f else 1f
                    propList.add(WorldProp(cx + side * (halfRoad + 1.4f), cy, pz, 0.95f, if (side < 0) 0f else 180f, PropType.LANTERN_POST))
                }
            }
            pz += 16f
        }
        props = propList
        villageProps = propList.filter {
            it.type == PropType.HOUSE || it.type == PropType.VILLAGE_SHOP || it.type == PropType.PAGODA
        }

        // Exact dirt village branch roads matching MeshBuilder segIdx % 40 == 12 (step = 6f, zStart = -40f)
        val branchList = mutableListOf<SideRoadLane>()
        val step = 6f
        val zStart = -40f
        var bz = zStart
        while (bz < totalLength + 240f) {
            val segIdx = ((bz - zStart) / step).toInt()
            if (!isNearBridge(bz, 6f) && segIdx % 40 == 12 && bz > 80f && bz < totalLength - 120f) {
                val laneSide = if ((segIdx / 40) % 2 == 0) 1f else -1f
                val cx = roadX(bz)
                branchList.add(
                    SideRoadLane(
                        startX = cx + laneSide * (halfRoad + 0.5f),
                        endX = cx + laneSide * (halfRoad + 22f),
                        z = bz,
                        side = laneSide,
                    )
                )
            }
            bz += step
        }
        sideRoads = branchList

        // Exact Himalayan snow peaks ringing both flanks & horizon massif (shared by 3D mesh & offline map!)
        val peakList = mutableListOf<MountainMarker>()
        val peakCount = 54
        for (i in 0 until peakCount) {
            val pz = -80f + (i.toFloat() / peakCount) * (totalLength + 460f)
            val side = if (i % 2 == 0) -1f else 1f
            val cx = roadX(pz.coerceIn(0f, totalLength))
            val cy = roadY(pz.coerceIn(0f, totalLength))
            val dist = 128f + (i * 37 % 75)
            val px = cx + side * dist
            val peakHeight = 68f + (i * 53 % 78)
            val peakRadius = 62f + (i * 29 % 46)
            peakList.add(MountainMarker(x = px, baseY = cy - 18f, z = pz, radius = peakRadius, height = peakHeight))
        }
        val hz = totalLength + 250f
        val hx = roadX(totalLength)
        val hy = roadY(totalLength) - 10f
        peakList.add(MountainMarker(hx - 95f, hy, hz + 30f, 125f, 155f))
        peakList.add(MountainMarker(hx + 15f, hy, hz + 95f, 145f, 195f))
        peakList.add(MountainMarker(hx + 135f, hy, hz + 40f, 120f, 148f))
        mountains = peakList
    }

    fun resetCoins() {
        for (c in coins) c.collected = false
    }

    fun roadX(z: Float): Float {
        val cs = location.curveScale
        // Smooth mountain highway S-curves with gentle straightaway at start/finish
        val startFade = (z / 80f).coerceIn(0f, 1f)
        val raw =
            sin(z * 0.0052f + seedFloat * 0.17f) * 34f * cs +
                sin(z * 0.0118f + seedFloat * 0.31f) * 14f * cs +
                cos(z * 0.0029f + seedFloat * 0.09f) * 18f * cs -
                cos(seedFloat * 0.09f) * 18f * cs
        return raw * startFade
    }

    fun roadY(z: Float): Float {
        val hs = location.hillScale
        val base = 12f
        val startFade = (z / 60f).coerceIn(0f, 1f)
        val hills =
            sin(z * 0.0061f + seedFloat * 0.23f) * 7.5f * hs +
                sin(z * 0.0135f + 1.4f) * 3.2f * hs +
                cos(z * 0.0034f) * 5.0f * hs
        return base + hills * startFade
    }

    fun roadSlopeDXDZ(z: Float): Float {
        val eps = 0.75f
        return (roadX(z + eps) - roadX(z - eps)) / (2f * eps)
    }

    fun roadSlopeDYDZ(z: Float): Float {
        val eps = 0.75f
        return (roadY(z + eps) - roadY(z - eps)) / (2f * eps)
    }

    fun roadYawRad(z: Float): Float = atan2(roadSlopeDXDZ(z), 1f)

    fun bridgeAt(z: Float): BridgeSpan? = bridges.firstOrNull { z >= it.startZ && z <= it.endZ }

    fun isOnBridge(z: Float): Boolean = bridgeAt(z) != null

    fun isNearBridge(z: Float, pad: Float): Boolean =
        bridges.any { z >= it.startZ - pad && z <= it.endZ + pad }

    /**
     * Terrain height outside the road corridor — creates realistic valleys around rivers,
     * terraced green hills, and steep rising mountain slopes on the flanks!
     */
    fun terrainHeight(x: Float, z: Float): Float {
        val cx = roadX(z)
        val cy = roadY(z)
        val dist = abs(x - cx)
        val edge = halfRoad + 1.6f

        // Drop sharply into river valley beneath bridges
        val bridge = bridges.firstOrNull { z >= it.startZ - 26f && z <= it.endZ + 26f }
        if (bridge != null) {
            val mid = (bridge.startZ + bridge.endZ) * 0.5f
            val half = (bridge.endZ - bridge.startZ) * 0.5f + 26f
            val t = (1f - (abs(z - mid) / half)).coerceIn(0f, 1f)
            val smoothT = t * t * (3f - 2f * t)
            val valleyDepth = cy - (bridge.riverLevelY - 2.6f)
            val valleyDrop = valleyDepth * smoothT
            return cy - valleyDrop + sin(x * 0.05f + z * 0.03f) * 1.4f
        }

        if (dist <= edge) {
            return cy - 0.12f
        }

        val d = dist - edge
        val sideSign = if (x >= cx) 1f else -1f
        // Terraced hillsides rising on one flank, gentle river gorge on the opposite occasionally
        val flankNoise = sin(z * 0.011f + seedFloat * 0.37f)
        val isValleySide = flankNoise * sideSign > 0.35f && d < 58f
        val undulation =
            sin(x * 0.042f + z * 0.031f + seedFloat) * 4.2f +
                cos(x * 0.088f - z * 0.054f) * 2.1f

        return if (isValleySide) {
            val dip = (sin((d / 58f) * Math.PI.toFloat())) * 10.5f
            cy - dip + undulation * 0.35f - 0.4f
        } else {
            val rise = (d * 0.24f) + (d * d * 0.0022f).coerceAtMost(28f)
            // Subtle Himalayan farming terrace stepping
            val terrace = sin(rise * 0.85f) * 0.65f
            cy + rise + terrace + undulation * (d / 32f).coerceAtMost(1f)
        }
    }
}
