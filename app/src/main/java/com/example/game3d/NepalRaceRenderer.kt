package com.example.game3d

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.data.CameraViewMode
import com.example.data.CarSpec
import com.example.data.GameCatalog
import com.example.data.NepalLocation
import com.example.data.RaceHudSnapshot
import com.example.data.RaceStatus
import com.example.data.TimeOfDayMode
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Shared thread-safe control state written by Compose touch handlers and read by GL thread.
 */
class RaceControlInput {
    @Volatile var steer: Float = 0f // -1f (left) to +1f (right)
    @Volatile var throttle: Boolean = false
    @Volatile var brake: Boolean = false
    @Volatile var reverse: Boolean = false
}

class NepalRaceRenderer(
    initialLocation: NepalLocation,
    initialCar: CarSpec,
    private val controlInput: RaceControlInput,
    private val showroomMode: Boolean = false,
    private val onHudUpdate: (RaceHudSnapshot) -> Unit = {},
    private val onCoinCollected: () -> Unit = {},
    private val onCollisionHit: (Int, Boolean) -> Unit = { _, _ -> },
    private val onRaceFinished: (Boolean, Float, Int, Int) -> Unit = { _, _, _, _ -> },
) : GLSurfaceView.Renderer {

    @Volatile private var pendingLocation: NepalLocation? = null
    @Volatile private var pendingCar: CarSpec? = null
    @Volatile private var timeMode: TimeOfDayMode = TimeOfDayMode.AUTO
    @Volatile private var highQuality: Boolean = true
    @Volatile private var paused: Boolean = false
    @Volatile private var resetRequested: Boolean = false

    private var currentLocation: NepalLocation = initialLocation
    private var currentCar: CarSpec = initialCar
    private var track: NepalTrack = NepalTrack(currentLocation)

    // Shaders
    private var mainProgram = 0
    private var skyProgram = 0

    // Main shader handles
    private var uMvpHandle = 0
    private var uModelHandle = 0
    private var uLightDirHandle = 0
    private var uLightColorHandle = 0
    private var uAmbientColorHandle = 0
    private var uFogColorHandle = 0
    private var uFogStartHandle = 0
    private var uFogEndHandle = 0
    private var uCamPosHandle = 0
    private var uNightBlendHandle = 0
    private var uAlphaHandle = 0
    private var uEmissiveBoostHandle = 0
    private var aPosHandle = 0
    private var aNormalHandle = 0
    private var aColorHandle = 0
    private var aEmissiveHandle = 0

    // Sky shader handles
    private var sPosHandle = 0
    private var sColorHandle = 0
    private var sSizeHandle = 0
    private var sMvpHandle = 0

    // Meshes
    private var roadMesh: GpuMesh? = null
    private var terrainMesh: GpuMesh? = null
    private var riverMesh: GpuMesh? = null
    private var carBodyMesh: GpuMesh? = null
    private var tailLightMesh: GpuMesh? = null
    private var reverseLightMesh: GpuMesh? = null
    private var wheelMesh: GpuMesh? = null
    private var headlightBeamMesh: GpuMesh? = null
    private var carShadowMesh: GpuMesh? = null
    private var coinMesh: GpuMesh? = null
    private var coinHaloMesh: GpuMesh? = null
    private var brakeGlowMesh: GpuMesh? = null
    private var pineTreeMesh: GpuMesh? = null
    private var roundTreeMesh: GpuMesh? = null
    private var houseMesh: GpuMesh? = null
    private var villageShopMesh: GpuMesh? = null
    private var electricPoleMesh: GpuMesh? = null
    private var farmPatchMesh: GpuMesh? = null
    private var chevronSignMesh: GpuMesh? = null
    private var pagodaMesh: GpuMesh? = null
    private var prayerArchMesh: GpuMesh? = null
    private var finishArchMesh: GpuMesh? = null
    private var lanternMesh: GpuMesh? = null
    private var boulderMesh: GpuMesh? = null
    private var barrierMesh: GpuMesh? = null
    private var coneMesh: GpuMesh? = null
    private var pedestalMesh: GpuMesh? = null

    // Sky & Celestial buffers
    private var skyDomeBuffer: FloatBuffer? = null
    private var starBuffer: FloatBuffer? = null
    private var starCount = 240
    private var moonDiscBuffer: FloatBuffer? = null
    private var sunDiscBuffer: FloatBuffer? = null

    // Matrices
    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val skyVpMatrix = FloatArray(16)

    // Viewport (16:9 widescreen landscape default)
    private var aspect = 16f / 9f
    private var lastFrameNs = 0L
    private var hudEmitAccum = 0f
    private var elapsedRaceSec = 0f
    private var totalAnimTime = 0f

    // Physics state
    private var carZ = 10f
    private var carLateral = 0f
    private var carSpeed = 0f // m/s (negative when reversing!)
    private var carYawOffset = 0f
    private var wheelSpinDeg = 0f
    private var visualSteerAngle = 0f
    private var chassisRollDeg = 0f
    private var chassisPitchDeg = 0f
    private var camX = 0f
    private var camY = 16f
    private var camZ = -2f
    private var camShake = 0f
    private var brakeStopHoldTimer = 0f

    // Gameplay state
    private var collisions = 0
    private var coinsThisRace = 0
    private var invulnTimer = 0f
    private var collisionEventId = 0L
    private var coinEventId = 0L
    private var nightBannerShown = false
    private var phaseNotice: String? = null
    private var phaseNoticeTimer = 0f
    private var raceStatus = RaceStatus.RACING
    private var outcomeReported = false
    private var smoothedNightBlend = 0f
    private var showroomAngleDeg = 28f

    fun setLocation(loc: NepalLocation) {
        if (loc.id != currentLocation.id) {
            pendingLocation = loc
        }
    }

    fun setCar(car: CarSpec) {
        if (car.id != currentCar.id) {
            pendingCar = car
        }
    }

    fun setTimeMode(mode: TimeOfDayMode) {
        timeMode = mode
    }

    @Volatile private var cameraMode: CameraViewMode = CameraViewMode.CHASE

    fun setHighQuality(hq: Boolean) {
        highQuality = hq
    }

    fun currentTrack(): NepalTrack = track

    fun setCameraMode(mode: CameraViewMode) {
        cameraMode = mode
        emitHud()
    }

    fun cycleCameraMode(): CameraViewMode {
        val next = when (cameraMode) {
            CameraViewMode.CHASE -> CameraViewMode.FRONT
            CameraViewMode.FRONT -> CameraViewMode.REAR
            CameraViewMode.REAR -> CameraViewMode.CHASE
        }
        cameraMode = next
        emitHud()
        return next
    }

    fun setPaused(isPaused: Boolean) {
        paused = isPaused
        if (!showroomMode && raceStatus == RaceStatus.RACING && isPaused) {
            raceStatus = RaceStatus.PAUSED
            emitHud()
        } else if (!showroomMode && raceStatus == RaceStatus.PAUSED && !isPaused) {
            raceStatus = RaceStatus.RACING
            lastFrameNs = System.nanoTime()
            emitHud()
        }
    }

    fun restartRace() {
        resetRequested = true
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthFunc(GLES20.GL_LEQUAL)
        GLES20.glDisable(GLES20.GL_CULL_FACE) // double-sided safe rendering for terrain/prayer flags
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        compileShaders()
        buildStaticSharedMeshes()
        rebuildWorldMeshes()
        rebuildCarMeshes()
        buildCelestialBuffers()
        resetRaceInternal()
        lastFrameNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        val safeW = width.coerceAtLeast(1)
        val safeH = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, safeW, safeH)
        aspect = safeW.toFloat() / safeH.toFloat()
        updateProjection(56f)
    }

    private fun updateProjection(fovDeg: Float) {
        val near = 0.5f
        val far = if (highQuality) 480f else 360f
        Matrix.perspectiveM(projMatrix, 0, fovDeg, aspect, near, far)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val rawDt = if (lastFrameNs == 0L) 0.016f else (now - lastFrameNs) / 1_000_000_000f
        lastFrameNs = now
        val dt = rawDt.coerceIn(0.001f, 0.05f)
        totalAnimTime += dt

        pendingLocation?.let { loc ->
            pendingLocation = null
            currentLocation = loc
            track = NepalTrack(loc)
            rebuildWorldMeshes()
            resetRaceInternal()
        }
        pendingCar?.let { car ->
            pendingCar = null
            currentCar = car
            rebuildCarMeshes()
        }
        if (resetRequested) {
            resetRequested = false
            resetRaceInternal()
        }

        if (showroomMode) {
            drawShowroom(dt)
            return
        }

        if (!paused && raceStatus == RaceStatus.RACING) {
            stepPhysics(dt)
        }

        renderRaceWorld(dt)

        hudEmitAccum += dt
        if (hudEmitAccum >= 0.05f) {
            hudEmitAccum = 0f
            emitHud()
        }
    }

    private fun resetRaceInternal() {
        carZ = 10f
        carLateral = 0f
        carSpeed = 0f
        carYawOffset = 0f
        wheelSpinDeg = 0f
        visualSteerAngle = 0f
        chassisRollDeg = 0f
        chassisPitchDeg = 0f
        collisions = 0
        coinsThisRace = 0
        invulnTimer = 0f
        elapsedRaceSec = 0f
        camShake = 0f
        brakeStopHoldTimer = 0f
        nightBannerShown = false
        phaseNotice = null
        phaseNoticeTimer = 0f
        outcomeReported = false
        paused = false
        raceStatus = RaceStatus.RACING
        track.resetCoins()

        val rx = track.roadX(carZ)
        val ry = track.roadY(carZ)
        camX = rx
        camY = ry + 4.8f
        camZ = carZ - 10.5f

        smoothedNightBlend = when (timeMode) {
            TimeOfDayMode.NIGHT -> 1f
            TimeOfDayMode.DAY, TimeOfDayMode.AUTO -> 0f
        }
        emitHud()
    }

    private fun stepPhysics(dt: Float) {
        elapsedRaceSec += dt
        if (invulnTimer > 0f) invulnTimer = (invulnTimer - dt).coerceAtLeast(0f)
        if (camShake > 0f) camShake = (camShake - dt * 2.8f).coerceAtLeast(0f)
        if (phaseNoticeTimer > 0f) {
            phaseNoticeTimer -= dt
            if (phaseNoticeTimer <= 0f) phaseNotice = null
        }

        // Road slope gravity effect (realistic Himalayan climb/descent feel)
        val slope = track.roadSlopeDYDZ(carZ)
        val gravityForce = -slope * 6.5f

        val accel = currentCar.acceleration
        val brakePow = currentCar.brakePower
        val maxFwd = currentCar.maxSpeedMps
        val maxRev = -18.5f // brisk reverse driving speed

        var targetPitch = 0f
        when {
            controlInput.throttle -> {
                brakeStopHoldTimer = 0f
                if (carSpeed < -0.5f) {
                    // Smoothly brake out of reverse before accelerating forward
                    carSpeed = (carSpeed + brakePow * 0.9f * dt).coerceAtMost(0f)
                    targetPitch = 1.8f
                } else {
                    val drag = 0.0045f * carSpeed * abs(carSpeed)
                    carSpeed = (carSpeed + (accel + gravityForce - drag) * dt).coerceAtMost(maxFwd)
                    targetPitch = 2.2f
                }
            }
            controlInput.brake -> {
                if (carSpeed > 0.45f) {
                    // Moving forward: apply brakes firmly to stop first
                    brakeStopHoldTimer = 0f
                    carSpeed = (carSpeed - brakePow * dt).coerceAtLeast(0f)
                    targetPitch = -2.8f
                } else if (carSpeed < -0.05f) {
                    // Already reversing: continue accelerating smoothly backward
                    brakeStopHoldTimer = 0.25f
                    carSpeed = (carSpeed - accel * 0.78f * dt).coerceAtLeast(maxRev)
                    targetPitch = -1.6f
                } else {
                    // Stopped: hold briefly (140ms) then engage reverse smoothly!
                    carSpeed = 0f
                    brakeStopHoldTimer += dt
                    if (brakeStopHoldTimer >= 0.14f) {
                        carSpeed = (carSpeed - accel * 0.78f * dt).coerceAtLeast(maxRev)
                        targetPitch = -1.6f
                    }
                }
            }
            controlInput.reverse -> {
                brakeStopHoldTimer = 0.25f
                carSpeed = (carSpeed - accel * 0.78f * dt).coerceAtLeast(maxRev)
                targetPitch = -1.6f
            }
            else -> {
                brakeStopHoldTimer = 0f
                // Natural engine braking & rolling resistance — car NEVER moves automatically!
                val rolling = 5.4f
                val drag = 0.006f * carSpeed * abs(carSpeed)
                if (carSpeed > 0.08f) {
                    carSpeed = (carSpeed - (rolling + drag - gravityForce * 0.5f) * dt).coerceAtLeast(0f)
                } else if (carSpeed < -0.08f) {
                    carSpeed = (carSpeed + (rolling - drag) * dt).coerceAtMost(0f)
                } else {
                    carSpeed = 0f
                }
            }
        }

        // Off-shoulder slight slowdown (inside guardrail bounds)
        val maxLat = track.halfRoad - 1.35f
        val onShoulder = abs(carLateral) > (track.halfRoad - 1.9f)
        if (onShoulder && abs(carSpeed) > 12f) {
            carSpeed *= (1f - 0.65f * dt)
        }

        // Smooth steering response scaled naturally by speed (reversing flips lateral response!)
        val steerInput = controlInput.steer.coerceIn(-1f, 1f)
        visualSteerAngle += (steerInput * 28f - visualSteerAngle) * (dt * 12f).coerceAtMost(1f)

        val speedFactor = (abs(carSpeed) / 14f).coerceIn(0f, 1.0f)
        val steerSign = if (carSpeed < -0.2f) -1f else 1f
        val lateralSpeed = 12.2f * currentCar.steerAgility * speedFactor
        // Note: on screen right is -X when camera looks toward +Z!
        carLateral += -steerInput * steerSign * lateralSpeed * dt
        carLateral = carLateral.coerceIn(-maxLat, maxLat)

        // Subtle chassis yaw & roll feel
        val desiredYawOffset = -steerInput * 9.5f * speedFactor
        carYawOffset += (desiredYawOffset - carYawOffset) * (dt * 8f).coerceAtMost(1f)
        val desiredRoll = steerInput * 3.8f * speedFactor
        chassisRollDeg += (desiredRoll - chassisRollDeg) * (dt * 9f).coerceAtMost(1f)
        chassisPitchDeg += (targetPitch - chassisPitchDeg) * (dt * 8f).coerceAtMost(1f)

        // Advance along the curved mountain highway
        carZ = (carZ + carSpeed * dt).coerceIn(2f, track.totalLength + 2f)
        wheelSpinDeg = (wheelSpinDeg + (carSpeed / 0.38f) * (180f / Math.PI.toFloat()) * dt) % 360f

        // Smooth day-to-night cycle transition
        val targetNight = when (timeMode) {
            TimeOfDayMode.DAY -> 0f
            TimeOfDayMode.NIGHT -> 1f
            TimeOfDayMode.AUTO -> {
                // First 1.5 km = daytime (0.0); next 1.5 km = nighttime (1.0)
                ((carZ - 1420f) / 160f).coerceIn(0f, 1f)
            }
        }
        smoothedNightBlend += (targetNight - smoothedNightBlend) * (dt * 2.5f).coerceAtMost(1f)

        if (timeMode == TimeOfDayMode.AUTO && carZ >= GameCatalog.DAY_DISTANCE_METERS && !nightBannerShown) {
            nightBannerShown = true
            phaseNotice = "NIGHTFALL — 1.5 KM"
            phaseNoticeTimer = 3.2f
        }

        // Physical Coin Collection (ONLY when car actually reaches each coin!)
        for (coin in track.coins) {
            if (!coin.collected) {
                val dz = abs(coin.z - carZ)
                val dx = abs(coin.lateralOffset - carLateral)
                if (dz < 3.1f && dx < 2.15f) {
                    coin.collected = true
                    coinsThisRace += 1
                    coinEventId += 1
                    onCoinCollected()
                }
            }
        }

        // Exact 4-Collision Rule (Hit 1,2,3 continue; Hit 4 immediately fails!)
        if (invulnTimer <= 0f && abs(carSpeed) > 2.2f) {
            for (obs in track.obstacles) {
                val dz = abs(obs.z - carZ)
                if (dz < (obs.halfLength + 1.85f)) {
                    val dx = abs(obs.lateralOffset - carLateral)
                    if (dx < (obs.halfWidth + 0.85f)) {
                        handleCollision(obs.z)
                        break
                    }
                }
            }
        }

        // Victory Finish Check at 3.0 km!
        if (carZ >= track.totalLength && !outcomeReported) {
            outcomeReported = true
            raceStatus = RaceStatus.COMPLETED
            carSpeed *= 0.25f
            onRaceFinished(true, carZ, coinsThisRace, collisions)
            emitHud()
        }
    }

    private fun handleCollision(obsZ: Float) {
        collisions += 1
        collisionEventId += 1
        invulnTimer = 1.65f
        camShake = 1.0f

        // Knockback bounce away from obstacle
        val bounceDir = if (carZ <= obsZ) -1f else 1f
        carSpeed = bounceDir * 6.5f
        carZ = (carZ + bounceDir * 1.4f).coerceAtLeast(2f)

        val failedNow = collisions >= 4
        onCollisionHit(collisions, failedNow)

        if (failedNow) {
            raceStatus = RaceStatus.FAILED
            carSpeed = 0f
            phaseNotice = "RACE FAILED (4/4)"
            phaseNoticeTimer = 5f
            if (!outcomeReported) {
                outcomeReported = true
                onRaceFinished(false, carZ, coinsThisRace, collisions)
            }
        } else {
            val remaining = 4 - collisions
            phaseNotice = "COLLISION $collisions/4 — $remaining LEFT"
            phaseNoticeTimer = 2.0f
        }
        emitHud()
    }

    private fun emitHud() {
        val speedKmh = abs(carSpeed * 3.6f).toInt().coerceAtMost(currentCar.maxSpeedKmh)
        val normRpm = (0.12f + (abs(carSpeed) / currentCar.maxSpeedMps) * 0.88f).coerceIn(0.12f, 1f)
        val isActuallyReversing = carSpeed < -0.15f || (controlInput.brake && carSpeed <= 0.1f && brakeStopHoldTimer >= 0.14f) || controlInput.reverse
        val isActuallyBraking = controlInput.brake && carSpeed > 0.45f
        val roadYawDeg = Math.toDegrees(track.roadYawRad(carZ).toDouble()).toFloat()
        onHudUpdate(
            RaceHudSnapshot(
                speedKmh = speedKmh,
                distanceMeters = carZ.coerceIn(0f, track.totalLength),
                totalDistanceMeters = track.totalLength,
                coinsThisRace = coinsThisRace,
                collisions = collisions,
                maxCollisions = 4,
                isReversing = isActuallyReversing,
                isBraking = isActuallyBraking,
                isThrottling = controlInput.throttle,
                isNightPhase = smoothedNightBlend >= 0.5f,
                nightBlend = smoothedNightBlend,
                elapsedSeconds = elapsedRaceSec,
                status = raceStatus,
                lastCollisionEventId = collisionEventId,
                lastCoinEventId = coinEventId,
                phaseNotice = phaseNotice,
                steeringAngleDeg = visualSteerAngle * 3.2f,
                onBridge = track.isOnBridge(carZ),
                rpmNormalized = normRpm,
                cameraMode = cameraMode,
                carWorldX = track.roadX(carZ) + carLateral,
                carZ = carZ,
                carYawDeg = roadYawDeg + carYawOffset,
                carSpeedMps = carSpeed,
            )
        )
    }

    private fun drawShowroom(dt: Float) {
        showroomAngleDeg = (showroomAngleDeg + dt * 22f) % 360f
        val isNight = timeMode == TimeOfDayMode.NIGHT
        val night = if (isNight) 0.92f else 0.12f
        smoothedNightBlend = night

        GLES20.glClearColor(0.04f, 0.07f, 0.14f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        updateProjection(42f)
        val eyeX = sin(Math.toRadians(showroomAngleDeg.toDouble())).toFloat() * 7.8f
        val eyeZ = cos(Math.toRadians(showroomAngleDeg.toDouble())).toFloat() * 7.8f
        val eyeY = 2.6f
        Matrix.setLookAtM(viewMatrix, 0, eyeX, eyeY, eyeZ, 0f, 0.85f, 0f, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        // Draw subtle night/day sky gradient
        drawSkyAndCelestials(night, 0f, 0f, 0f)

        GLES20.glUseProgram(mainProgram)
        setLightingUniforms(night, eyeX, eyeY, eyeZ, fogEnd = 280f)

        // Draw glowing turntable pedestal
        Matrix.setIdentityM(modelMatrix, 0)
        drawMesh(pedestalMesh, modelMatrix, alpha = 1f, emissiveBoost = 1.0f)

        // Draw car centered on pedestal
        Matrix.setIdentityM(modelMatrix, 0)
        drawMesh(carShadowMesh, modelMatrix, alpha = 0.55f, emissiveBoost = 0f)
        drawMesh(carBodyMesh, modelMatrix, alpha = 1f, emissiveBoost = 1.0f)
        drawMesh(tailLightMesh, modelMatrix, alpha = 1f, emissiveBoost = 0.7f)
        drawCarWheels(steerDeg = 12f, spinDeg = showroomAngleDeg * 2f)
    }

    private fun renderRaceWorld(dt: Float) {
        val roadCenterX = track.roadX(carZ)
        val carWorldX = roadCenterX + carLateral
        val carWorldY = track.roadY(carZ)
        val roadYawDeg = Math.toDegrees(track.roadYawRad(carZ).toDouble()).toFloat()
        val roadPitchDeg = -Math.toDegrees(atan2(track.roadSlopeDYDZ(carZ), 1f).toDouble()).toFloat()

        // Realistic 3-mode Camera System: CHASE (third-person), FRONT (hood view), REAR (rear look-back)
        val isRearCam = cameraMode == CameraViewMode.REAR
        val isFrontCam = cameraMode == CameraViewMode.FRONT
        val speedNorm = (abs(carSpeed) / currentCar.maxSpeedMps).coerceIn(0f, 1f)
        val fov = when {
            isFrontCam -> 60f + speedNorm * 11f
            isRearCam -> 56f + speedNorm * 6f
            aspect >= 1.3f -> 52f + speedNorm * 10f
            else -> 58f + speedNorm * 10f
        }
        updateProjection(fov)

        val lookAheadZ: Float
        val lookAtX: Float
        val lookAtY: Float
        val desiredCamX: Float
        val desiredCamY: Float
        val backZ: Float
        when {
            isFrontCam -> {
                // Hood/front bumper perspective looking cleanly over the winding road ahead
                val targetZ = (carZ + 30f).coerceAtMost(track.totalLength + 80f)
                lookAheadZ = targetZ
                lookAtX = track.roadX(targetZ) + carLateral * 0.72f - controlInput.steer * 2.2f
                lookAtY = track.roadY(targetZ) + 1.15f
                backZ = carZ + 1.75f
                desiredCamX = carWorldX
                desiredCamY = carWorldY + 1.52f
            }
            isRearCam -> {
                // Rear look-back camera facing directly behind the car
                val targetZ = (carZ - 26f).coerceAtLeast(-30f)
                lookAheadZ = targetZ
                lookAtX = track.roadX(targetZ) + carLateral * 0.55f
                lookAtY = track.roadY(targetZ) + 1.5f
                backZ = carZ + 8.8f
                desiredCamX = track.roadX(backZ) + carLateral * 0.8f
                desiredCamY = track.roadY(backZ) + 3.6f
            }
            else -> {
                // Smooth third-person chase camera turning naturally with curves & hills
                val targetZ = (carZ + 18f).coerceAtMost(track.totalLength + 60f)
                lookAheadZ = targetZ
                lookAtX = track.roadX(targetZ) + carLateral * 0.45f - controlInput.steer * 1.4f
                lookAtY = track.roadY(targetZ) + 1.50f
                val camDistBack = if (carSpeed < -1f) 11.4f else 9.6f + speedNorm * 1.5f
                backZ = carZ - camDistBack
                desiredCamX = track.roadX(backZ) + carLateral * 0.85f
                desiredCamY = track.roadY(backZ) + 4.10f + speedNorm * 0.40f
            }
        }

        val camLerp = if (isFrontCam) 1f else (dt * 8.2f).coerceAtMost(1f)
        camX += (desiredCamX - camX) * camLerp
        camY += (desiredCamY - camY) * camLerp
        camZ = if (isFrontCam) backZ else camZ + (backZ - camZ) * (dt * 12.5f).coerceAtMost(1f)

        // Subtle shoulder/kerb rumble micro-vibration when brushing edge of road
        val onShoulder = abs(carLateral) > (track.halfRoad - 1.9f) && abs(carSpeed) > 6f
        val rumble = if (onShoulder) sin(totalAnimTime * 46f) * 0.06f else 0f
        val shakeX = (if (camShake > 0f) sin(totalAnimTime * 55f) * camShake * 0.45f else 0f) + rumble
        val shakeY = (if (camShake > 0f) cos(totalAnimTime * 48f) * camShake * 0.35f else 0f) + abs(rumble) * 0.6f

        Matrix.setLookAtM(
            viewMatrix, 0,
            camX + shakeX, camY + shakeY, camZ,
            lookAtX, lookAtY, lookAheadZ,
            0f, 1f, 0f,
        )
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        val night = smoothedNightBlend
        GLES20.glClearColor(
            lerp(currentLocation.skyDayHorizon[0], 0.04f, night),
            lerp(currentLocation.skyDayHorizon[1], 0.07f, night),
            lerp(currentLocation.skyDayHorizon[2], 0.16f, night),
            1f,
        )
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        // 1. Sky Dome + Sun (day) OR Moon + Twinkling Stars (night)
        drawSkyAndCelestials(night, camX, camY, camZ)

        // 2. Main Lit 3D World
        GLES20.glUseProgram(mainProgram)
        setLightingUniforms(night, camX, camY, camZ, fogEnd = if (highQuality) 360f else 255f)

        Matrix.setIdentityM(modelMatrix, 0)
        drawMesh(terrainMesh, modelMatrix, alpha = 1f, emissiveBoost = 0.6f)
        drawMesh(roadMesh, modelMatrix, alpha = 1f, emissiveBoost = 0.7f + night * 0.8f)
        drawMesh(riverMesh, modelMatrix, alpha = 0.88f, emissiveBoost = 0.25f)

        // 3. Culled Scenery Props (automatically flips cull window when in REAR view!)
        val drawFar = if (highQuality) 250f else 185f
        val minZ = if (isRearCam) carZ - drawFar else carZ - 36f
        val maxZ = if (isRearCam) carZ + 32f else carZ + drawFar
        for (p in track.props) {
            if (p.z < minZ || p.z > maxZ) continue
            val mesh = when (p.type) {
                PropType.PINE_TREE -> pineTreeMesh
                PropType.ROUND_TREE -> roundTreeMesh
                PropType.HOUSE -> houseMesh
                PropType.VILLAGE_SHOP -> villageShopMesh
                PropType.PAGODA -> pagodaMesh
                PropType.PRAYER_ARCH -> prayerArchMesh
                PropType.FINISH_ARCH -> finishArchMesh
                PropType.LANTERN_POST -> lanternMesh
                PropType.ELECTRIC_POLE -> electricPoleMesh
                PropType.FARM_PATCH -> farmPatchMesh
                PropType.CHEVRON_SIGN -> chevronSignMesh
            } ?: continue
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, p.x, p.y, p.z)
            Matrix.rotateM(modelMatrix, 0, p.yawDeg, 0f, 1f, 0f)
            if (p.scale != 1f) Matrix.scaleM(modelMatrix, 0, p.scale, p.scale, p.scale)
            val emBoost = when (p.type) {
                PropType.HOUSE, PropType.VILLAGE_SHOP, PropType.PAGODA, PropType.LANTERN_POST, PropType.ELECTRIC_POLE ->
                    0.18f + night * 1.48f
                PropType.CHEVRON_SIGN -> 0.55f + night * 0.9f
                else -> 0.5f + night * 0.5f
            }
            drawMesh(mesh, modelMatrix, alpha = 1f, emissiveBoost = emBoost)
        }

        // 4. Road Obstacles (boulders, barriers, cones)
        for (obs in track.obstacles) {
            if (obs.z < minZ || obs.z > maxZ) continue
            val ox = track.roadX(obs.z) + obs.lateralOffset
            val oy = track.roadY(obs.z)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, ox, oy, obs.z)
            Matrix.rotateM(modelMatrix, 0, obs.yawDeg, 0f, 1f, 0f)
            if (obs.scale != 1f) Matrix.scaleM(modelMatrix, 0, obs.scale, obs.scale, obs.scale)
            val mesh = when (obs.kind) {
                ObstacleKind.BOULDER -> boulderMesh
                ObstacleKind.BARRIER -> barrierMesh
                ObstacleKind.CONE_CLUSTER -> coneMesh
            }
            val beaconPulse = if (obs.kind == ObstacleKind.BARRIER) 0.55f + 0.55f * sin(totalAnimTime * 9f + obs.id) else 0.7f
            drawMesh(mesh, modelMatrix, alpha = 1f, emissiveBoost = beaconPulse + night * 0.65f)
        }

        // 5. Spinning 3D Gold Coins (spaced far apart!) with golden road halo rings
        val coinSpin = (totalAnimTime * 135f) % 360f
        for (coin in track.coins) {
            if (coin.collected || coin.z < minZ || coin.z > maxZ) continue
            val cx = track.roadX(coin.z) + coin.lateralOffset
            val roadH = track.roadY(coin.z)
            val cy = roadH + 1.25f + sin(totalAnimTime * 3.8f + coin.id) * 0.22f
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, cx, roadH + 0.02f, coin.z)
            drawMesh(coinHaloMesh, modelMatrix, alpha = 0.62f, emissiveBoost = 1.15f + night * 0.4f)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, cx, cy, coin.z)
            Matrix.rotateM(modelMatrix, 0, coinSpin + coin.id * 27f, 0f, 1f, 0f)
            drawMesh(coinMesh, modelMatrix, alpha = 1f, emissiveBoost = 0.95f + night * 0.45f)
        }

        // 6. Player 3D Car (NO driver inside — dark opaque tinted glass!)
        // Flash subtly during brief post-collision invulnerability
        val blinkAlpha = if (invulnTimer > 0f && ((totalAnimTime * 16f).toInt() % 2 == 0)) 0.68f else 1.0f

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, carWorldX, carWorldY + 0.02f, carZ)
        Matrix.rotateM(modelMatrix, 0, roadYawDeg + carYawOffset, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, roadPitchDeg + chassisPitchDeg, 1f, 0f, 0f)
        Matrix.rotateM(modelMatrix, 0, chassisRollDeg, 0f, 0f, 1f)

        // Contact shadow
        drawMesh(carShadowMesh, modelMatrix, alpha = 0.48f, emissiveBoost = 0f)
        // Body
        drawMesh(carBodyMesh, modelMatrix, alpha = blinkAlpha, emissiveBoost = 0.7f + night * 0.65f)
        // Brake/Tail lights (glow brightest when braking or at night!)
        val tailGlow = if (controlInput.brake) 1.85f else 0.55f + night * 0.85f
        drawMesh(tailLightMesh, modelMatrix, alpha = blinkAlpha, emissiveBoost = tailGlow)
        // Reverse white lights
        if (carSpeed < -0.3f || controlInput.reverse) {
            drawMesh(reverseLightMesh, modelMatrix, alpha = 1f, emissiveBoost = 1.6f)
        }
        // Rotating & steering wheels
        drawCarWheels(
            steerDeg = visualSteerAngle * 0.85f,
            spinDeg = wheelSpinDeg,
            baseTransform = modelMatrix,
        )

        // Translucent warm headlight cones & red brake ground reflection glow
        GLES20.glDepthMask(false)
        if (night > 0.15f) {
            drawMesh(headlightBeamMesh, modelMatrix, alpha = (night * 0.26f).coerceAtMost(0.30f), emissiveBoost = 1.25f)
        }
        val brakeGlowAlpha = if (controlInput.brake) 0.42f else if (night > 0.2f) night * 0.20f else 0f
        if (brakeGlowAlpha > 0.02f) {
            drawMesh(brakeGlowMesh, modelMatrix, alpha = brakeGlowAlpha, emissiveBoost = 1.4f)
        }
        GLES20.glDepthMask(true)
    }

    private fun drawCarWheels(steerDeg: Float, spinDeg: Float, baseTransform: FloatArray? = null) {
        val mesh = wheelMesh ?: return
        val parent = baseTransform ?: FloatArray(16).also { Matrix.setIdentityM(it, 0) }
        val wheelPositions = arrayOf(
            floatArrayOf(-0.98f, 0.39f, 1.38f, 1f), // FL (steers)
            floatArrayOf(0.98f, 0.39f, 1.38f, 1f),  // FR (steers)
            floatArrayOf(-0.99f, 0.39f, -1.35f, 0f), // RL
            floatArrayOf(0.99f, 0.39f, -1.35f, 0f),  // RR
        )
        val local = FloatArray(16)
        val combined = FloatArray(16)
        for (wp in wheelPositions) {
            Matrix.setIdentityM(local, 0)
            Matrix.translateM(local, 0, wp[0], wp[1], wp[2])
            if (wp[3] > 0.5f) {
                Matrix.rotateM(local, 0, -steerDeg, 0f, 1f, 0f)
            }
            Matrix.rotateM(local, 0, spinDeg, 1f, 0f, 0f)
            Matrix.multiplyMM(combined, 0, parent, 0, local, 0)
            drawMesh(mesh, combined, alpha = 1f, emissiveBoost = 0f)
        }
    }

    private fun setLightingUniforms(night: Float, eyeX: Float, eyeY: Float, eyeZ: Float, fogEnd: Float) {
        val lx = lerp(0.45f, -0.25f, night)
        val ly = lerp(0.76f, 0.65f, night)
        val lz = lerp(0.42f, 0.72f, night)
        GLES20.glUniform3f(uLightDirHandle, lx, ly, lz)
        // Warm bright sunlight -> silvery cool moonlight
        GLES20.glUniform3f(uLightColorHandle, lerp(1.0f, 0.44f, night), lerp(0.96f, 0.52f, night), lerp(0.88f, 0.76f, night))
        // Hemisphere ambient
        GLES20.glUniform3f(uAmbientColorHandle, lerp(0.44f, 0.14f, night), lerp(0.48f, 0.17f, night), lerp(0.56f, 0.30f, night))
        // Distance fog color matches horizon
        GLES20.glUniform3f(
            uFogColorHandle,
            lerp(currentLocation.skyDayHorizon[0], 0.05f, night),
            lerp(currentLocation.skyDayHorizon[1], 0.08f, night),
            lerp(currentLocation.skyDayHorizon[2], 0.18f, night),
        )
        GLES20.glUniform1f(uFogStartHandle, lerp(105f, 65f, night))
        GLES20.glUniform1f(uFogEndHandle, fogEnd)
        GLES20.glUniform3f(uCamPosHandle, eyeX, eyeY, eyeZ)
        GLES20.glUniform1f(uNightBlendHandle, night)
    }

    private fun drawMesh(mesh: GpuMesh?, model: FloatArray, alpha: Float, emissiveBoost: Float) {
        mesh ?: return
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, model, 0)
        GLES20.glUniformMatrix4fv(uMvpHandle, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(uModelHandle, 1, false, model, 0)
        GLES20.glUniform1f(uAlphaHandle, alpha)
        GLES20.glUniform1f(uEmissiveBoostHandle, emissiveBoost)

        val buf = mesh.vertexBuffer
        buf.position(0)
        GLES20.glEnableVertexAttribArray(aPosHandle)
        GLES20.glVertexAttribPointer(aPosHandle, 3, GLES20.GL_FLOAT, false, GpuMesh.STRIDE_BYTES, buf)

        buf.position(3)
        GLES20.glEnableVertexAttribArray(aNormalHandle)
        GLES20.glVertexAttribPointer(aNormalHandle, 3, GLES20.GL_FLOAT, false, GpuMesh.STRIDE_BYTES, buf)

        buf.position(6)
        GLES20.glEnableVertexAttribArray(aColorHandle)
        GLES20.glVertexAttribPointer(aColorHandle, 3, GLES20.GL_FLOAT, false, GpuMesh.STRIDE_BYTES, buf)

        buf.position(9)
        GLES20.glEnableVertexAttribArray(aEmissiveHandle)
        GLES20.glVertexAttribPointer(aEmissiveHandle, 1, GLES20.GL_FLOAT, false, GpuMesh.STRIDE_BYTES, buf)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)
    }

    private fun drawSkyAndCelestials(night: Float, camX: Float, camY: Float, camZ: Float) {
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glUseProgram(skyProgram)

        // Strip translation from view matrix so sky is infinitely far away
        val skyView = viewMatrix.copyOf()
        skyView[12] = 0f; skyView[13] = 0f; skyView[14] = 0f
        Matrix.multiplyMM(skyVpMatrix, 0, projMatrix, 0, skyView, 0)
        GLES20.glUniformMatrix4fv(sMvpHandle, 1, false, skyVpMatrix, 0)

        // Seamless 360-degree cylindrical sky dome with twilight dusk transition around 1.5 km
        val dusk = (1f - abs(night - 0.5f) * 2.2f).coerceIn(0f, 1f)
        val topR = lerp(currentLocation.skyDayTop[0], 0.02f, night)
        val topG = lerp(currentLocation.skyDayTop[1], 0.04f, night)
        val topB = lerp(currentLocation.skyDayTop[2], 0.12f, night)
        val horR = lerp(lerp(currentLocation.skyDayHorizon[0], 0.08f, night), 0.92f, dusk * 0.55f)
        val horG = lerp(lerp(currentLocation.skyDayHorizon[1], 0.12f, night), 0.48f, dusk * 0.55f)
        val horB = lerp(lerp(currentLocation.skyDayHorizon[2], 0.28f, night), 0.36f, dusk * 0.55f)

        val segs = 16
        val domeR = 200f
        val yLow = -45f
        val yHigh = 165f
        val floatCount = segs * 6 * 7
        val domeBuf = skyDomeBuffer?.takeIf { it.capacity() >= floatCount }
            ?: ByteBuffer.allocateDirect(floatCount * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().also { skyDomeBuffer = it }
        domeBuf.position(0)
        for (i in 0 until segs) {
            val a0 = (i.toDouble() / segs) * 2.0 * Math.PI
            val a1 = ((i + 1).toDouble() / segs) * 2.0 * Math.PI
            val x0 = sin(a0).toFloat() * domeR
            val z0 = cos(a0).toFloat() * domeR
            val x1 = sin(a1).toFloat() * domeR
            val z1 = cos(a1).toFloat() * domeR
            domeBuf.put(x0); domeBuf.put(yLow); domeBuf.put(z0); domeBuf.put(horR); domeBuf.put(horG); domeBuf.put(horB); domeBuf.put(1f)
            domeBuf.put(x1); domeBuf.put(yLow); domeBuf.put(z1); domeBuf.put(horR); domeBuf.put(horG); domeBuf.put(horB); domeBuf.put(1f)
            domeBuf.put(x1); domeBuf.put(yHigh); domeBuf.put(z1); domeBuf.put(topR); domeBuf.put(topG); domeBuf.put(topB); domeBuf.put(1f)
            domeBuf.put(x0); domeBuf.put(yLow); domeBuf.put(z0); domeBuf.put(horR); domeBuf.put(horG); domeBuf.put(horB); domeBuf.put(1f)
            domeBuf.put(x1); domeBuf.put(yHigh); domeBuf.put(z1); domeBuf.put(topR); domeBuf.put(topG); domeBuf.put(topB); domeBuf.put(1f)
            domeBuf.put(x0); domeBuf.put(yHigh); domeBuf.put(z0); domeBuf.put(topR); domeBuf.put(topG); domeBuf.put(topB); domeBuf.put(1f)
        }
        domeBuf.position(0)
        drawSkyTris(domeBuf, segs * 6)

        // Glowing Sun during Daytime
        if (night < 0.85f) {
            val sunAlpha = (1f - night).coerceIn(0f, 1f)
            sunDiscBuffer?.let { sb ->
                updateCelestialDisc(sb, cx = 28f, cy = 48f - dusk * 16f, cz = 148f, radius = 14.5f, r = 1.0f, g = 0.86f, b = 0.45f, a = sunAlpha * 0.25f)
                drawSkyTris(sb, 36)
                updateCelestialDisc(sb, cx = 28f, cy = 48f - dusk * 16f, cz = 146f, radius = 7.8f, r = 1.0f, g = 0.95f, b = 0.78f, a = sunAlpha)
                drawSkyTris(sb, 36)
            }
        }

        // Twinkling Stars + Luminous Full Moon during Nighttime (next 1.5 km!)
        if (night > 0.08f) {
            starBuffer?.let { st ->
                val starAlpha = ((night - 0.08f) / 0.65f).coerceIn(0f, 1f)
                st.position(0)
                GLES20.glEnableVertexAttribArray(sPosHandle)
                GLES20.glVertexAttribPointer(sPosHandle, 3, GLES20.GL_FLOAT, false, 7 * 4, st)
                st.position(3)
                GLES20.glEnableVertexAttribArray(sColorHandle)
                GLES20.glVertexAttribPointer(sColorHandle, 4, GLES20.GL_FLOAT, false, 7 * 4, st)
                GLES20.glUniform1f(sSizeHandle, (if (highQuality) 3.4f else 2.6f) * (0.65f + 0.55f * starAlpha) * (0.85f + 0.15f * sin(totalAnimTime * 2.4f)))
                GLES20.glDrawArrays(GLES20.GL_POINTS, 0, starCount)
            }
            // Full moon halo + bright luminous disc
            moonDiscBuffer?.let { mb ->
                val moonAlpha = ((night - 0.1f) / 0.6f).coerceIn(0f, 1f)
                updateCelestialDisc(mb, cx = -34f, cy = 50f, cz = 146f, radius = 14.5f, r = 0.65f, g = 0.80f, b = 1.0f, a = moonAlpha * 0.28f)
                drawSkyTris(mb, 36)
                updateCelestialDisc(mb, cx = -34f, cy = 50f, cz = 144f, radius = 7.6f, r = 0.96f, g = 0.98f, b = 1.0f, a = moonAlpha)
                drawSkyTris(mb, 36)
            }
        }

        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
    }

    private fun drawSkyTris(buf: FloatBuffer, vertexCount: Int) {
        buf.position(0)
        GLES20.glEnableVertexAttribArray(sPosHandle)
        GLES20.glVertexAttribPointer(sPosHandle, 3, GLES20.GL_FLOAT, false, 7 * 4, buf)
        buf.position(3)
        GLES20.glEnableVertexAttribArray(sColorHandle)
        GLES20.glVertexAttribPointer(sColorHandle, 4, GLES20.GL_FLOAT, false, 7 * 4, buf)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount)
    }

    private fun updateCelestialDisc(buf: FloatBuffer, cx: Float, cy: Float, cz: Float, radius: Float, r: Float, g: Float, b: Float, a: Float) {
        buf.position(0)
        val segs = 12
        for (i in 0 until segs) {
            val a0 = (i.toDouble() / segs) * 2.0 * Math.PI
            val a1 = ((i + 1).toDouble() / segs) * 2.0 * Math.PI
            val x0 = cx + cos(a0).toFloat() * radius
            val y0 = cy + sin(a0).toFloat() * radius
            val x1 = cx + cos(a1).toFloat() * radius
            val y1 = cy + sin(a1).toFloat() * radius
            buf.put(cx); buf.put(cy); buf.put(cz); buf.put(r); buf.put(g); buf.put(b); buf.put(a)
            buf.put(x0); buf.put(y0); buf.put(cz); buf.put(r); buf.put(g); buf.put(b); buf.put(a * 0.9f)
            buf.put(x1); buf.put(y1); buf.put(cz); buf.put(r); buf.put(g); buf.put(b); buf.put(a * 0.9f)
        }
        buf.position(0)
    }

    private fun buildCelestialBuffers() {
        val rng = Random(4201)
        val sb = ByteBuffer.allocateDirect(starCount * 7 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        for (i in 0 until starCount) {
            val angle = rng.nextFloat() * 2f * Math.PI.toFloat()
            val radius = 152f
            val sx = sin(angle) * radius
            val sz = cos(angle) * radius
            val sy = 16f + rng.nextFloat() * 112f
            val bright = 0.65f + rng.nextFloat() * 0.35f
            sb.put(sx); sb.put(sy); sb.put(sz)
            sb.put(bright); sb.put(bright * (0.94f + rng.nextFloat() * 0.06f)); sb.put(1.0f); sb.put(0.95f)
        }
        sb.position(0)
        starBuffer = sb
        moonDiscBuffer = ByteBuffer.allocateDirect(36 * 7 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        sunDiscBuffer = ByteBuffer.allocateDirect(36 * 7 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
    }

    private fun buildStaticSharedMeshes() {
        tailLightMesh = ModelFactory.buildTailLights()
        reverseLightMesh = ModelFactory.buildReverseLights()
        headlightBeamMesh = ModelFactory.buildHeadlightBeams()
        carShadowMesh = ModelFactory.buildCarShadow()
        coinMesh = ModelFactory.buildGoldCoin()
        coinHaloMesh = ModelFactory.buildCoinHalo()
        brakeGlowMesh = ModelFactory.buildBrakeGroundGlow()
        villageShopMesh = ModelFactory.buildVillageShop()
        electricPoleMesh = ModelFactory.buildElectricPole()
        farmPatchMesh = ModelFactory.buildFarmPatch()
        chevronSignMesh = ModelFactory.buildChevronSign()
        pagodaMesh = ModelFactory.buildPagodaTemple()
        lanternMesh = ModelFactory.buildLanternPost()
        boulderMesh = ModelFactory.buildBoulderObstacle()
        barrierMesh = ModelFactory.buildBarrierObstacle()
        coneMesh = ModelFactory.buildConeClusterObstacle()
        pedestalMesh = ModelFactory.buildGaragePedestal()
    }

    private fun rebuildWorldMeshes() {
        val (road, terrain, river) = ModelFactory.buildWorldMeshes(track, currentLocation)
        roadMesh = road
        terrainMesh = terrain
        riverMesh = river
        pineTreeMesh = ModelFactory.buildPineTree(currentLocation.foliageColor)
        roundTreeMesh = ModelFactory.buildRoundTree(currentLocation.foliageColor)
        houseMesh = ModelFactory.buildNepaliHouse(currentLocation.houseWall, currentLocation.houseRoof)
        prayerArchMesh = ModelFactory.buildPrayerFlagArch(currentLocation.roadWidth)
        finishArchMesh = ModelFactory.buildFinishArch(currentLocation.roadWidth)
    }

    private fun rebuildCarMeshes() {
        carBodyMesh = ModelFactory.buildCarBody(currentCar)
        wheelMesh = ModelFactory.buildWheel(currentCar.rimRgb)
    }

    private fun compileShaders() {
        val mainVert = """
            uniform mat4 uMVP;
            uniform mat4 uModel;
            attribute vec3 aPos;
            attribute vec3 aNormal;
            attribute vec3 aColor;
            attribute float aEmissive;
            varying vec3 vWorldPos;
            varying vec3 vNormal;
            varying vec3 vColor;
            varying float vEmissive;
            void main() {
                vec4 wp = uModel * vec4(aPos, 1.0);
                vWorldPos = wp.xyz;
                vNormal = normalize(mat3(uModel[0].xyz, uModel[1].xyz, uModel[2].xyz) * aNormal);
                vColor = aColor;
                vEmissive = aEmissive;
                gl_Position = uMVP * vec4(aPos, 1.0);
            }
        """.trimIndent()

        val mainFrag = """
            precision mediump float;
            uniform vec3 uLightDir;
            uniform vec3 uLightColor;
            uniform vec3 uAmbientColor;
            uniform vec3 uFogColor;
            uniform float uFogStart;
            uniform float uFogEnd;
            uniform vec3 uCamPos;
            uniform float uNightBlend;
            uniform float uAlpha;
            uniform float uEmissiveBoost;
            varying vec3 vWorldPos;
            varying vec3 vNormal;
            varying vec3 vColor;
            varying float vEmissive;
            void main() {
                vec3 n = normalize(vNormal);
                vec3 l = normalize(uLightDir);
                float ndl = max(dot(n, l), 0.0);
                vec3 viewDir = normalize(uCamPos - vWorldPos);
                vec3 halfVec = normalize(l + viewDir);
                float spec = pow(max(dot(n, halfVec), 0.0), 28.0) * (1.0 - uNightBlend * 0.45) * 0.32;

                vec3 lit = vColor * (uAmbientColor + uLightColor * ndl) + uLightColor * spec;
                vec3 emissiveTerm = vColor * vEmissive * uEmissiveBoost;
                vec3 color = lit + emissiveTerm;

                float dist = length(vWorldPos - uCamPos);
                float fogFactor = clamp((dist - uFogStart) / (uFogEnd - uFogStart), 0.0, 1.0);
                color = mix(color, uFogColor, fogFactor);
                gl_FragColor = vec4(color, uAlpha);
            }
        """.trimIndent()

        mainProgram = linkProgram(mainVert, mainFrag)
        uMvpHandle = GLES20.glGetUniformLocation(mainProgram, "uMVP")
        uModelHandle = GLES20.glGetUniformLocation(mainProgram, "uModel")
        uLightDirHandle = GLES20.glGetUniformLocation(mainProgram, "uLightDir")
        uLightColorHandle = GLES20.glGetUniformLocation(mainProgram, "uLightColor")
        uAmbientColorHandle = GLES20.glGetUniformLocation(mainProgram, "uAmbientColor")
        uFogColorHandle = GLES20.glGetUniformLocation(mainProgram, "uFogColor")
        uFogStartHandle = GLES20.glGetUniformLocation(mainProgram, "uFogStart")
        uFogEndHandle = GLES20.glGetUniformLocation(mainProgram, "uFogEnd")
        uCamPosHandle = GLES20.glGetUniformLocation(mainProgram, "uCamPos")
        uNightBlendHandle = GLES20.glGetUniformLocation(mainProgram, "uNightBlend")
        uAlphaHandle = GLES20.glGetUniformLocation(mainProgram, "uAlpha")
        uEmissiveBoostHandle = GLES20.glGetUniformLocation(mainProgram, "uEmissiveBoost")
        aPosHandle = GLES20.glGetAttribLocation(mainProgram, "aPos")
        aNormalHandle = GLES20.glGetAttribLocation(mainProgram, "aNormal")
        aColorHandle = GLES20.glGetAttribLocation(mainProgram, "aColor")
        aEmissiveHandle = GLES20.glGetAttribLocation(mainProgram, "aEmissive")

        val skyVert = """
            uniform mat4 uSkyMVP;
            uniform float uPointSize;
            attribute vec3 aSkyPos;
            attribute vec4 aSkyColor;
            varying vec4 vSkyColor;
            void main() {
                vSkyColor = aSkyColor;
                gl_PointSize = uPointSize;
                gl_Position = uSkyMVP * vec4(aSkyPos, 1.0);
            }
        """.trimIndent()
        val skyFrag = """
            precision mediump float;
            varying vec4 vSkyColor;
            void main() {
                gl_FragColor = vSkyColor;
            }
        """.trimIndent()
        skyProgram = linkProgram(skyVert, skyFrag)
        sMvpHandle = GLES20.glGetUniformLocation(skyProgram, "uSkyMVP")
        sSizeHandle = GLES20.glGetUniformLocation(skyProgram, "uPointSize")
        sPosHandle = GLES20.glGetAttribLocation(skyProgram, "aSkyPos")
        sColorHandle = GLES20.glGetAttribLocation(skyProgram, "aSkyColor")
    }

    private fun linkProgram(vertSrc: String, fragSrc: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vertSrc)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragSrc)
        val prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vs)
        GLES20.glAttachShader(prog, fs)
        GLES20.glLinkProgram(prog)
        return prog
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        return shader
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t
}
