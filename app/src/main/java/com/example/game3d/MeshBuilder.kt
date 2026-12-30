package com.example.game3d

import com.example.data.CarBodyStyle
import com.example.data.CarSpec
import com.example.data.NepalLocation
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Interleaved vertex format: 10 floats per vertex
 * [px, py, pz, nx, ny, nz, r, g, b, emissive]
 */
class GpuMesh(val vertexBuffer: FloatBuffer, val vertexCount: Int) {
    companion object {
        const val FLOATS_PER_VERTEX = 10
        const val STRIDE_BYTES = FLOATS_PER_VERTEX * 4
    }
}

class MeshBuilder(initialCapacityFloats: Int = 6000) {
    private var data = FloatArray(initialCapacityFloats)
    private var size = 0

    private fun ensure(extra: Int) {
        if (size + extra > data.size) {
            val newSize = maxOf(data.size * 2, size + extra + 4096)
            data = data.copyOf(newSize)
        }
    }

    fun vertex(
        px: Float, py: Float, pz: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float,
        emissive: Float = 0f,
    ) {
        ensure(10)
        data[size++] = px
        data[size++] = py
        data[size++] = pz
        data[size++] = nx
        data[size++] = ny
        data[size++] = nz
        data[size++] = r
        data[size++] = g
        data[size++] = b
        data[size++] = emissive
    }

    fun tri(
        ax: Float, ay: Float, az: Float,
        bx: Float, by: Float, bz: Float,
        cx: Float, cy: Float, cz: Float,
        r: Float, g: Float, b: Float,
        emissive: Float = 0f,
    ) {
        val ux = bx - ax; val uy = by - ay; val uz = bz - az
        val vx = cx - ax; val vy = cy - ay; val vz = cz - az
        var nx = uy * vz - uz * vy
        var ny = uz * vx - ux * vz
        var nz = ux * vy - uy * vx
        val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
        nx /= len; ny /= len; nz /= len
        vertex(ax, ay, az, nx, ny, nz, r, g, b, emissive)
        vertex(bx, by, bz, nx, ny, nz, r, g, b, emissive)
        vertex(cx, cy, cz, nx, ny, nz, r, g, b, emissive)
    }

    fun quad(
        ax: Float, ay: Float, az: Float,
        bx: Float, by: Float, bz: Float,
        cx: Float, cy: Float, cz: Float,
        dx: Float, dy: Float, dz: Float,
        r: Float, g: Float, b: Float,
        emissive: Float = 0f,
    ) {
        tri(ax, ay, az, bx, by, bz, cx, cy, cz, r, g, b, emissive)
        tri(ax, ay, az, cx, cy, cz, dx, dy, dz, r, g, b, emissive)
    }

    fun quadNormal(
        ax: Float, ay: Float, az: Float,
        bx: Float, by: Float, bz: Float,
        cx: Float, cy: Float, cz: Float,
        dx: Float, dy: Float, dz: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float,
        emissive: Float = 0f,
    ) {
        vertex(ax, ay, az, nx, ny, nz, r, g, b, emissive)
        vertex(bx, by, bz, nx, ny, nz, r, g, b, emissive)
        vertex(cx, cy, cz, nx, ny, nz, r, g, b, emissive)
        vertex(ax, ay, az, nx, ny, nz, r, g, b, emissive)
        vertex(cx, cy, cz, nx, ny, nz, r, g, b, emissive)
        vertex(dx, dy, dz, nx, ny, nz, r, g, b, emissive)
    }

    fun box(
        cx: Float, cy: Float, cz: Float,
        hx: Float, hy: Float, hz: Float,
        r: Float, g: Float, b: Float,
        emissive: Float = 0f,
    ) {
        val x0 = cx - hx; val x1 = cx + hx
        val y0 = cy - hy; val y1 = cy + hy
        val z0 = cz - hz; val z1 = cz + hz
        // Front (+z)
        quad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, r, g, b, emissive)
        // Back (-z)
        quad(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, r, g, b, emissive)
        // Left (-x)
        quad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, r, g, b, emissive)
        // Right (+x)
        quad(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, r, g, b, emissive)
        // Top (+y)
        quad(x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, r, g, b, emissive)
        // Bottom (-y)
        quad(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, r, g, b, emissive)
    }

    fun taperedBox(
        y0: Float, y1: Float,
        x0b: Float, x1b: Float, z0b: Float, z1b: Float,
        x0t: Float, x1t: Float, z0t: Float, z1t: Float,
        r: Float, g: Float, b: Float,
        emissive: Float = 0f,
    ) {
        // Front (+z)
        quad(x0b, y0, z1b, x1b, y0, z1b, x1t, y1, z1t, x0t, y1, z1t, r, g, b, emissive)
        // Back (-z)
        quad(x1b, y0, z0b, x0b, y0, z0b, x0t, y1, z0t, x1t, y1, z0t, r, g, b, emissive)
        // Left (-x)
        quad(x0b, y0, z0b, x0b, y0, z1b, x0t, y1, z1t, x0t, y1, z0t, r, g, b, emissive)
        // Right (+x)
        quad(x1b, y0, z1b, x1b, y0, z0b, x1t, y1, z0t, x1t, y1, z1t, r, g, b, emissive)
        // Top (+y)
        quad(x0t, y1, z1t, x1t, y1, z1t, x1t, y1, z0t, x0t, y1, z0t, r, g, b, emissive)
        // Bottom (-y)
        quad(x0b, y0, z0b, x1b, y0, z0b, x1b, y0, z1b, x0b, y0, z1b, r, g, b, emissive)
    }

    fun cone(
        cx: Float, baseY: Float, cz: Float,
        radius: Float, height: Float, segments: Int,
        r: Float, g: Float, b: Float,
        emissive: Float = 0f,
    ) {
        val apexY = baseY + height
        for (i in 0 until segments) {
            val a0 = (i.toDouble() / segments) * 2.0 * PI
            val a1 = ((i + 1).toDouble() / segments) * 2.0 * PI
            val x0 = cx + cos(a0).toFloat() * radius
            val z0 = cz + sin(a0).toFloat() * radius
            val x1 = cx + cos(a1).toFloat() * radius
            val z1 = cz + sin(a1).toFloat() * radius
            val shade = 0.88f + 0.12f * sin(i * 1.9f)
            tri(x0, baseY, z0, x1, baseY, z1, cx, apexY, cz, r * shade, g * shade, b * shade, emissive)
        }
    }

    fun cylinderX(
        cx: Float, cy: Float, cz: Float,
        radius: Float, width: Float, segments: Int,
        r: Float, g: Float, b: Float,
        emissive: Float = 0f,
    ) {
        val hw = width * 0.5f
        for (i in 0 until segments) {
            val a0 = (i.toDouble() / segments) * 2.0 * PI
            val a1 = ((i + 1).toDouble() / segments) * 2.0 * PI
            val y0 = cy + cos(a0).toFloat() * radius
            val z0 = cz + sin(a0).toFloat() * radius
            val y1 = cy + cos(a1).toFloat() * radius
            val z1 = cz + sin(a1).toFloat() * radius
            quad(cx - hw, y0, z0, cx + hw, y0, z0, cx + hw, y1, z1, cx - hw, y1, z1, r, g, b, emissive)
            tri(cx + hw, cy, cz, cx + hw, y1, z1, cx + hw, y0, z0, r * 0.9f, g * 0.9f, b * 0.9f, emissive)
            tri(cx - hw, cy, cz, cx - hw, y0, z0, cx - hw, y1, z1, r * 0.9f, g * 0.9f, b * 0.9f, emissive)
        }
    }

    fun cylinderY(
        cx: Float, y0: Float, y1: Float, cz: Float,
        radiusBottom: Float, radiusTop: Float, segments: Int,
        r: Float, g: Float, b: Float,
        emissive: Float = 0f,
    ) {
        for (i in 0 until segments) {
            val a0 = (i.toDouble() / segments) * 2.0 * PI
            val a1 = ((i + 1).toDouble() / segments) * 2.0 * PI
            val c0 = cos(a0).toFloat(); val s0 = sin(a0).toFloat()
            val c1 = cos(a1).toFloat(); val s1 = sin(a1).toFloat()
            quad(
                cx + c0 * radiusBottom, y0, cz + s0 * radiusBottom,
                cx + c1 * radiusBottom, y0, cz + s1 * radiusBottom,
                cx + c1 * radiusTop, y1, cz + s1 * radiusTop,
                cx + c0 * radiusTop, y1, cz + s0 * radiusTop,
                r, g, b, emissive,
            )
            if (radiusTop > 0.01f) {
                tri(cx, y1, cz, cx + c1 * radiusTop, y1, cz + s1 * radiusTop, cx + c0 * radiusTop, y1, cz + s0 * radiusTop, r, g, b, emissive)
            }
        }
    }

    fun build(): GpuMesh {
        val bb = ByteBuffer.allocateDirect(size * 4).order(ByteOrder.nativeOrder())
        val fb = bb.asFloatBuffer()
        fb.put(data, 0, size)
        fb.position(0)
        return GpuMesh(fb, size / GpuMesh.FLOATS_PER_VERTEX)
    }
}

object ModelFactory {

    /**
     * Sculpted realistic 3D car body (NO driver or person inside — solid opaque tinted windows!).
     * Forward direction is +Z, Up is +Y, Right is +X.
     */
    fun buildCarBody(spec: CarSpec): GpuMesh {
        val m = MeshBuilder(12000)
        val br = spec.bodyRgb[0]; val bg = spec.bodyRgb[1]; val bb = spec.bodyRgb[2]
        val sr = spec.stripeRgb[0]; val sg = spec.stripeRgb[1]; val sb = spec.stripeRgb[2]
        val isSuv = spec.bodyStyle == CarBodyStyle.OFFROAD_SUV
        val isHyper = spec.bodyStyle == CarBodyStyle.HYPER_RS

        // Underbody shadow plate (dark matte chassis floor)
        m.box(0f, 0.24f, 0f, 0.90f, 0.08f, 2.15f, 0.08f, 0.09f, 0.11f)

        // Lower body skirt + sculpted front splitter
        val bodyHeight = if (isSuv) 0.56f else 0.44f
        m.box(0f, 0.36f + bodyHeight * 0.45f, 0f, 0.96f, bodyHeight * 0.48f, 2.22f, br, bg, bb)
        m.box(0f, 0.26f, 2.28f, 0.98f, 0.06f, 0.14f, 0.10f, 0.11f, 0.13f) // front splitter
        m.box(0f, 0.28f, -2.26f, 0.96f, 0.09f, 0.10f, 0.10f, 0.11f, 0.13f) // rear diffuser

        // Side flared fender bulges
        m.box(-0.96f, 0.52f, 1.38f, 0.11f, 0.23f, 0.56f, br * 0.95f, bg * 0.95f, bb * 0.95f)
        m.box(0.96f, 0.52f, 1.38f, 0.11f, 0.23f, 0.56f, br * 0.95f, bg * 0.95f, bb * 0.95f)
        m.box(-0.98f, 0.54f, -1.35f, 0.12f, 0.25f, 0.62f, br * 0.95f, bg * 0.95f, bb * 0.95f)
        m.box(0.98f, 0.54f, -1.35f, 0.12f, 0.25f, 0.62f, br * 0.95f, bg * 0.95f, bb * 0.95f)

        // Sculpted hood tapering toward front nose
        val hoodY = if (isSuv) 1.06f else 0.85f
        m.taperedBox(
            y0 = 0.68f, y1 = hoodY,
            x0b = -0.94f, x1b = 0.94f, z0b = 0.55f, z1b = 2.22f,
            x0t = -0.86f, x1t = 0.86f, z0t = 0.58f, z1t = 2.02f,
            r = br * 1.04f, g = bg * 1.04f, b = bb * 1.04f,
        )

        // Center racing stripe on hood
        m.box(0f, hoodY + 0.015f, 1.30f, 0.17f, 0.015f, 0.68f, sr, sg, sb)

        // Dark front air intake grille
        m.box(0f, 0.44f, 2.26f, 0.58f, 0.16f, 0.04f, 0.06f, 0.07f, 0.09f)

        // Cabin greenhouse (opaque solid tinted dark obsidian glass — ZERO driver inside!)
        val roofY = if (isSuv) 1.72f else if (isHyper) 1.27f else 1.36f
        val glassBackZ = if (isSuv) -1.78f else -1.16f
        val roofBackZ = if (isSuv) -1.62f else -0.84f
        m.taperedBox(
            y0 = hoodY - 0.02f, y1 = roofY,
            x0b = -0.84f, x1b = 0.84f, z0b = glassBackZ, z1b = 0.84f,
            x0t = -0.68f, x1t = 0.68f, z0t = roofBackZ, z1t = 0.24f,
            r = 0.05f, g = 0.08f, b = 0.13f, // heavily tinted opaque obsidian glass
        )
        // Painted roof panel
        m.box(0f, roofY + 0.02f, (roofBackZ + 0.24f) * 0.5f, 0.66f, 0.035f, (0.24f - roofBackZ) * 0.49f, br, bg, bb)
        // Roof racing stripe
        m.box(0f, roofY + 0.058f, (roofBackZ + 0.24f) * 0.5f, 0.16f, 0.012f, (0.24f - roofBackZ) * 0.47f, sr, sg, sb)

        // Subtle roof rack on SUV
        if (isSuv) {
            m.box(-0.56f, roofY + 0.11f, -0.7f, 0.05f, 0.06f, 0.82f, 0.18f, 0.20f, 0.23f)
            m.box(0.56f, roofY + 0.11f, -0.7f, 0.05f, 0.06f, 0.82f, 0.18f, 0.20f, 0.23f)
            m.box(0f, roofY + 0.14f, -0.1f, 0.6f, 0.03f, 0.06f, 0.18f, 0.20f, 0.23f)
            m.box(0f, roofY + 0.14f, -1.25f, 0.6f, 0.03f, 0.06f, 0.18f, 0.20f, 0.23f)
        }

        // Rear deck trunk
        m.taperedBox(
            y0 = 0.68f, y1 = if (isSuv) 1.08f else 0.90f,
            x0b = -0.94f, x1b = 0.94f, z0b = -2.22f, z1b = -0.95f,
            x0t = -0.84f, x1t = 0.84f, z0t = -2.06f, z1t = -1.05f,
            r = br * 0.96f, g = bg * 0.96f, b = bb * 0.96f,
        )

        // Side wing mirrors
        m.box(-0.98f, hoodY + 0.12f, 0.56f, 0.14f, 0.06f, 0.08f, br, bg, bb)
        m.box(0.98f, hoodY + 0.12f, 0.56f, 0.14f, 0.06f, 0.08f, br, bg, bb)

        // Rear GT wing / spoiler (for non-SUV models)
        if (!isSuv) {
            val wingY = if (isHyper) 1.24f else 1.18f
            val wingW = if (isHyper) 1.06f else 0.94f
            m.box(-0.56f, 1.02f, -1.96f, 0.04f, 0.16f, 0.08f, 0.12f, 0.13f, 0.16f)
            m.box(0.56f, 1.02f, -1.96f, 0.04f, 0.16f, 0.08f, 0.12f, 0.13f, 0.16f)
            m.box(0f, wingY, -2.00f, wingW, 0.035f, 0.20f, 0.10f, 0.12f, 0.15f)
            m.box(-wingW, wingY - 0.01f, -2.00f, 0.03f, 0.11f, 0.24f, sr, sg, sb)
            m.box(wingW, wingY - 0.01f, -2.00f, 0.03f, 0.11f, 0.24f, sr, sg, sb)
        }

        // Front headlights (emissive warm white)
        m.box(-0.62f, 0.69f, 2.22f, 0.24f, 0.08f, 0.05f, 1.0f, 0.96f, 0.84f, emissive = 1.0f)
        m.box(0.62f, 0.69f, 2.22f, 0.24f, 0.08f, 0.05f, 1.0f, 0.96f, 0.84f, emissive = 1.0f)

        // Rear chrome license plate accent (Nepal white/crimson accent)
        m.box(0f, 0.56f, -2.24f, 0.28f, 0.08f, 0.03f, 0.94f, 0.94f, 0.96f, emissive = 0.25f)

        // Dual metallic exhaust tips
        m.cylinderY(-0.46f, 0.30f, 0.34f, -2.26f, 0.07f, 0.07f, 8, 0.72f, 0.75f, 0.80f)
        m.cylinderY(0.46f, 0.30f, 0.34f, -2.26f, 0.07f, 0.07f, 8, 0.72f, 0.75f, 0.80f)

        return m.build()
    }

    /**
     * Separate tail light bar mesh so brightness dynamically intensifies on Brake / Reverse!
     */
    fun buildTailLights(): GpuMesh {
        val m = MeshBuilder(600)
        m.box(-0.62f, 0.72f, -2.24f, 0.25f, 0.075f, 0.04f, 1.0f, 0.12f, 0.14f, emissive = 1.0f)
        m.box(0.62f, 0.72f, -2.24f, 0.25f, 0.075f, 0.04f, 1.0f, 0.12f, 0.14f, emissive = 1.0f)
        m.box(0f, 0.72f, -2.245f, 0.36f, 0.025f, 0.035f, 0.95f, 0.10f, 0.12f, emissive = 0.85f)
        return m.build()
    }

    /**
     * Reverse white lamps (visible clearly when reversing).
     */
    fun buildReverseLights(): GpuMesh {
        val m = MeshBuilder(400)
        m.box(-0.34f, 0.72f, -2.25f, 0.10f, 0.05f, 0.04f, 1.0f, 1.0f, 1.0f, emissive = 1.0f)
        m.box(0.34f, 0.72f, -2.25f, 0.10f, 0.05f, 0.04f, 1.0f, 1.0f, 1.0f, emissive = 1.0f)
        return m.build()
    }

    /**
     * Single 3D tire + alloy rim wheel centered at origin (rotates around X axis).
     */
    fun buildWheel(rimRgb: FloatArray): GpuMesh {
        val m = MeshBuilder(2400)
        // Outer dark rubber tire
        m.cylinderX(0f, 0f, 0f, 0.38f, 0.30f, 14, 0.10f, 0.10f, 0.11f)
        // Metallic alloy hub rim
        m.cylinderX(0f, 0f, 0f, 0.23f, 0.32f, 10, rimRgb[0], rimRgb[1], rimRgb[2])
        // Cross spokes so spin is clearly visible
        m.box(0f, 0f, 0f, 0.175f, 0.05f, 0.22f, rimRgb[0] * 0.45f, rimRgb[1] * 0.45f, rimRgb[2] * 0.45f)
        m.box(0f, 0f, 0f, 0.175f, 0.22f, 0.05f, rimRgb[0] * 0.45f, rimRgb[1] * 0.45f, rimRgb[2] * 0.45f)
        return m.build()
    }

    /**
     * Soft translucent headlight ground beam cone (rendered additively at night).
     */
    fun buildHeadlightBeams(): GpuMesh {
        val m = MeshBuilder(400)
        for (side in floatArrayOf(-0.62f, 0.62f)) {
            m.tri(side - 0.15f, 0.56f, 2.25f, side + 0.15f, 0.56f, 2.25f, side + 2.1f, 0.12f, 22f, 1.0f, 0.96f, 0.80f, emissive = 1.0f)
            m.tri(side - 0.15f, 0.56f, 2.25f, side + 2.1f, 0.12f, 22f, side - 2.1f, 0.12f, 22f, 0.95f, 0.91f, 0.72f, emissive = 1.0f)
        }
        return m.build()
    }

    /**
     * Grounded contact shadow quad under the car.
     */
    fun buildCarShadow(): GpuMesh {
        val m = MeshBuilder(200)
        m.quadNormal(-1.18f, 0.04f, -2.5f, 1.18f, 0.04f, -2.5f, 1.18f, 0.04f, 2.5f, -1.18f, 0.04f, 2.5f, 0f, 1f, 0f, 0f, 0f, 0f, 0f)
        return m.build()
    }

    fun buildGoldCoin(): GpuMesh {
        val m = MeshBuilder(2200)
        val segs = 16
        val radius = 0.68f
        val thick = 0.16f
        for (i in 0 until segs) {
            val a0 = (i.toDouble() / segs) * 2.0 * PI
            val a1 = ((i + 1).toDouble() / segs) * 2.0 * PI
            val x0 = cos(a0).toFloat() * radius
            val y0 = sin(a0).toFloat() * radius
            val x1 = cos(a1).toFloat() * radius
            val y1 = sin(a1).toFloat() * radius
            // Outer rim edge
            m.quad(x0, y0, -thick, x1, y1, -thick, x1, y1, thick, x0, y0, thick, 0.96f, 0.68f, 0.06f, emissive = 0.45f)
            // Front & back gold faces
            m.tri(0f, 0f, thick, x0, y0, thick, x1, y1, thick, 1.0f, 0.84f, 0.18f, emissive = 0.58f)
            m.tri(0f, 0f, -thick, x1, y1, -thick, x0, y0, -thick, 1.0f, 0.80f, 0.14f, emissive = 0.50f)
        }
        // Raised inner star emblem on both faces
        m.box(0f, 0f, thick + 0.02f, 0.24f, 0.24f, 0.03f, 1.0f, 0.96f, 0.55f, emissive = 0.72f)
        m.box(0f, 0f, -thick - 0.02f, 0.24f, 0.24f, 0.03f, 1.0f, 0.96f, 0.55f, emissive = 0.72f)
        return m.build()
    }

    fun buildCoinHalo(): GpuMesh {
        val m = MeshBuilder(600)
        val segs = 14
        val outerR = 1.08f
        val innerR = 0.78f
        for (i in 0 until segs) {
            val a0 = (i.toDouble() / segs) * 2.0 * PI
            val a1 = ((i + 1).toDouble() / segs) * 2.0 * PI
            val c0 = cos(a0).toFloat(); val s0 = sin(a0).toFloat()
            val c1 = cos(a1).toFloat(); val s1 = sin(a1).toFloat()
            m.quadNormal(
                c0 * innerR, 0.05f, s0 * innerR,
                c0 * outerR, 0.05f, s0 * outerR,
                c1 * outerR, 0.05f, s1 * outerR,
                c1 * innerR, 0.05f, s1 * innerR,
                0f, 1f, 0f,
                1.0f, 0.80f, 0.16f,
                emissive = 1.0f,
            )
        }
        return m.build()
    }

    fun buildBrakeGroundGlow(): GpuMesh {
        val m = MeshBuilder(300)
        m.quadNormal(-1.1f, 0.07f, -4.6f, 1.1f, 0.07f, -4.6f, 0.85f, 0.07f, -2.2f, -0.85f, 0.07f, -2.2f, 0f, 1f, 0f, 1.0f, 0.10f, 0.10f, emissive = 1.0f)
        return m.build()
    }

    fun buildPineTree(foliage: FloatArray): GpuMesh {
        val m = MeshBuilder(1800)
        // Trunk
        m.cylinderY(0f, 0f, 2.2f, 0f, 0.34f, 0.24f, 7, 0.34f, 0.22f, 0.14f)
        // 3 lush conical tiers
        m.cone(0f, 1.8f, 0f, 2.35f, 3.1f, 8, foliage[0], foliage[1], foliage[2])
        m.cone(0f, 3.6f, 0f, 1.85f, 2.7f, 8, foliage[0] * 1.08f, foliage[1] * 1.12f, foliage[2] * 1.06f)
        m.cone(0f, 5.2f, 0f, 1.25f, 2.4f, 8, foliage[0] * 1.15f, foliage[1] * 1.2f, foliage[2] * 1.14f)
        return m.build()
    }

    fun buildRoundTree(foliage: FloatArray): GpuMesh {
        val m = MeshBuilder(1400)
        m.cylinderY(0f, 0f, 2.8f, 0f, 0.32f, 0.22f, 7, 0.36f, 0.24f, 0.15f)
        // Layered rounded canopy cluster
        m.box(0f, 3.8f, 0f, 1.85f, 1.25f, 1.85f, foliage[0] * 1.05f, foliage[1] * 1.1f, foliage[2] * 0.96f)
        m.box(0.6f, 4.3f, 0.5f, 1.3f, 1.05f, 1.3f, foliage[0] * 1.16f, foliage[1] * 1.2f, foliage[2] * 1.02f)
        m.box(-0.7f, 4.1f, -0.4f, 1.25f, 1.0f, 1.25f, foliage[0] * 0.95f, foliage[1] * 1.05f, foliage[2] * 0.90f)
        return m.build()
    }

    fun buildNepaliHouse(wall: FloatArray, roof: FloatArray): GpuMesh {
        val m = MeshBuilder(1800)
        // Stone foundation base
        m.box(0f, 0.4f, 0f, 2.8f, 0.45f, 2.2f, 0.46f, 0.44f, 0.41f)
        // Main house body
        m.box(0f, 2.2f, 0f, 2.6f, 1.5f, 2.0f, wall[0], wall[1], wall[2])
        // Pitched corrugated/slate roof
        m.taperedBox(
            y0 = 3.6f, y1 = 5.1f,
            x0b = -3.1f, x1b = 3.1f, z0b = -2.4f, z1b = 2.4f,
            x0t = -3.0f, x1t = 3.0f, z0t = -0.1f, z1t = 0.1f,
            r = roof[0], g = roof[1], b = roof[2],
        )
        // Warm glowing windows (emissive flag = 0.95f so shader lights them up warmly at night!)
        val wEm = 0.92f
        m.box(-1.2f, 2.4f, 2.02f, 0.42f, 0.42f, 0.05f, 1.0f, 0.78f, 0.34f, emissive = wEm)
        m.box(1.2f, 2.4f, 2.02f, 0.42f, 0.42f, 0.05f, 1.0f, 0.78f, 0.34f, emissive = wEm)
        m.box(0f, 1.55f, 2.02f, 0.45f, 0.72f, 0.05f, 0.30f, 0.18f, 0.10f)
        m.box(2.62f, 2.4f, 0f, 0.05f, 0.40f, 0.42f, 1.0f, 0.76f, 0.32f, emissive = wEm)
        m.box(-2.62f, 2.4f, 0f, 0.05f, 0.40f, 0.42f, 1.0f, 0.76f, 0.32f, emissive = wEm)
        // Soft grounded drop shadow under house
        m.quadNormal(-3.4f, 0.05f, -2.7f, 3.4f, 0.05f, -2.7f, 3.4f, 0.05f, 2.7f, -3.4f, 0.05f, 2.7f, 0f, 1f, 0f, 0.06f, 0.08f, 0.07f)
        return m.build()
    }

    /**
     * Authentic Nepali roadside tea & grocery shop (Chiya Pasal / Kirana)
     * with corrugated awning, colorful fascia board, stacked crates, and warm night light.
     */
    fun buildVillageShop(): GpuMesh {
        val m = MeshBuilder(2200)
        // Concrete plinth step
        m.box(0f, 0.25f, 0.2f, 3.0f, 0.25f, 2.2f, 0.48f, 0.46f, 0.43f)
        // Cream stone shop walls
        m.box(0f, 1.9f, -0.2f, 2.8f, 1.4f, 1.7f, 0.88f, 0.82f, 0.70f)
        // Glowing open front shop counter & interior (lights up warmly at night!)
        m.box(0f, 1.65f, 1.52f, 2.0f, 0.88f, 0.08f, 1.0f, 0.82f, 0.38f, emissive = 0.96f)
        // Wooden counter shelf
        m.box(0f, 1.0f, 1.68f, 2.1f, 0.22f, 0.26f, 0.48f, 0.28f, 0.14f)
        // Painted teal/blue shop signboard fascia
        m.box(0f, 2.82f, 1.64f, 2.85f, 0.34f, 0.08f, 0.12f, 0.46f, 0.62f, emissive = 0.22f)
        // Sloped corrugated zinc main roof
        m.taperedBox(
            y0 = 3.1f, y1 = 4.25f,
            x0b = -3.2f, x1b = 3.2f, z0b = -2.2f, z1b = 1.9f,
            x0t = -3.1f, x1t = 3.1f, z0t = -0.3f, z1t = -0.1f,
            r = 0.24f, g = 0.48f, b = 0.68f,
        )
        // Front projecting rain awning
        m.box(0f, 2.55f, 2.25f, 2.95f, 0.06f, 0.78f, 0.80f, 0.18f, 0.18f)
        // Bamboo awning support poles
        m.cylinderY(-2.65f, 0.25f, 2.55f, 2.82f, 0.07f, 0.07f, 6, 0.42f, 0.30f, 0.16f)
        m.cylinderY(2.65f, 0.25f, 2.55f, 2.82f, 0.07f, 0.07f, 6, 0.42f, 0.30f, 0.16f)
        // Stacked supply crates & wooden tea bench outside
        m.box(-1.8f, 0.62f, 2.45f, 0.52f, 0.22f, 0.32f, 0.56f, 0.38f, 0.20f)
        m.box(1.9f, 0.68f, 2.38f, 0.40f, 0.36f, 0.36f, 0.78f, 0.56f, 0.24f)
        return m.build()
    }

    /**
     * Roadside concrete/steel electric utility pole with dual cross-arms & insulators.
     */
    fun buildElectricPole(): GpuMesh {
        val m = MeshBuilder(900)
        // Tall concrete pole
        m.cylinderY(0f, 0f, 8.8f, 0f, 0.19f, 0.12f, 6, 0.58f, 0.59f, 0.60f)
        // Steel cross-arms
        m.box(0f, 8.15f, 0f, 1.35f, 0.08f, 0.09f, 0.30f, 0.32f, 0.34f)
        m.box(0f, 7.25f, 0f, 0.95f, 0.07f, 0.08f, 0.30f, 0.32f, 0.34f)
        // Ceramic insulators
        for (ix in floatArrayOf(-1.15f, 0f, 1.15f)) {
            m.cylinderY(ix, 8.22f, 8.46f, 0f, 0.09f, 0.07f, 6, 0.85f, 0.90f, 0.94f)
        }
        // Small glowing village street bulb halfway up (lights up warmly at night!)
        m.box(0.55f, 6.2f, 0f, 0.58f, 0.06f, 0.06f, 0.34f, 0.36f, 0.38f)
        m.box(1.06f, 6.02f, 0f, 0.16f, 0.18f, 0.16f, 1.0f, 0.84f, 0.42f, emissive = 0.95f)
        return m.build()
    }

    /**
     * Lush terraced Nepali farm / rice-paddy & golden mustard field plot.
     */
    fun buildFarmPatch(): GpuMesh {
        val m = MeshBuilder(800)
        // Low raised mud-bund green terrace
        m.box(0f, 0.16f, 0f, 6.2f, 0.16f, 4.8f, 0.24f, 0.56f, 0.18f)
        // Alternating crop rows (vivid rice emerald + mustard gold strip)
        m.box(-2.4f, 0.34f, 0f, 1.6f, 0.08f, 4.2f, 0.30f, 0.68f, 0.20f)
        m.box(1.8f, 0.34f, 0f, 1.8f, 0.08f, 4.2f, 0.78f, 0.70f, 0.18f)
        // Stone retaining ridge edge
        m.box(0f, 0.18f, 4.9f, 6.3f, 0.20f, 0.18f, 0.48f, 0.44f, 0.38f)
        return m.build()
    }

    /**
     * Sharp mountain curve yellow-black chevron warning sign.
     */
    fun buildChevronSign(): GpuMesh {
        val m = MeshBuilder(600)
        m.cylinderY(0f, 0f, 2.2f, 0f, 0.06f, 0.06f, 6, 0.50f, 0.52f, 0.56f)
        m.box(0f, 2.25f, 0f, 0.68f, 0.46f, 0.05f, 0.98f, 0.80f, 0.08f, emissive = 0.50f)
        m.box(-0.18f, 2.25f, 0.06f, 0.16f, 0.36f, 0.02f, 0.08f, 0.08f, 0.09f)
        m.box(0.24f, 2.25f, 0.06f, 0.16f, 0.36f, 0.02f, 0.08f, 0.08f, 0.09f)
        return m.build()
    }

    fun buildPagodaTemple(): GpuMesh {
        val m = MeshBuilder(2400)
        // Brick stepped plinth
        m.box(0f, 0.6f, 0f, 3.6f, 0.6f, 3.6f, 0.56f, 0.28f, 0.22f)
        // Lower sanctuary
        m.box(0f, 2.2f, 0f, 2.4f, 1.2f, 2.4f, 0.68f, 0.22f, 0.18f)
        m.box(0f, 2.0f, 2.42f, 0.7f, 0.7f, 0.06f, 1.0f, 0.76f, 0.28f, emissive = 0.85f)
        // Tier 1 roof
        m.taperedBox(3.3f, 4.4f, -3.5f, 3.5f, -3.5f, 3.5f, -1.6f, 1.6f, -1.6f, 1.6f, 0.28f, 0.17f, 0.14f)
        // Mid shrine
        m.box(0f, 5.1f, 0f, 1.65f, 0.9f, 1.65f, 0.74f, 0.26f, 0.19f)
        // Tier 2 roof
        m.taperedBox(5.9f, 7.0f, -2.5f, 2.5f, -2.5f, 2.5f, -0.7f, 0.7f, -0.7f, 0.7f, 0.30f, 0.18f, 0.14f)
        // Golden gajur pinnacle
        m.cone(0f, 7.0f, 0f, 0.55f, 2.2f, 8, 0.98f, 0.78f, 0.18f, emissive = 0.4f)
        return m.build()
    }

    fun buildPrayerFlagArch(roadWidth: Float): GpuMesh {
        val m = MeshBuilder(1600)
        val half = roadWidth * 0.5f + 0.9f
        // Two wooden poles
        m.cylinderY(-half, 0f, 7.2f, 0f, 0.22f, 0.16f, 6, 0.42f, 0.28f, 0.16f)
        m.cylinderY(half, 0f, 7.2f, 0f, 0.22f, 0.16f, 6, 0.42f, 0.28f, 0.16f)
        // Rope
        m.box(0f, 6.7f, 0f, half, 0.04f, 0.04f, 0.85f, 0.82f, 0.75f)
        // Iconic 5-color Nepali prayer flags (blue, white, red, green, yellow)
        val palette = arrayOf(
            floatArrayOf(0.14f, 0.42f, 0.88f),
            floatArrayOf(0.95f, 0.96f, 0.98f),
            floatArrayOf(0.88f, 0.14f, 0.20f),
            floatArrayOf(0.12f, 0.68f, 0.32f),
            floatArrayOf(0.98f, 0.80f, 0.12f),
        )
        val count = 16
        val span = half * 2f - 0.8f
        val step = span / count
        for (i in 0 until count) {
            val fx = -half + 0.4f + i * step + step * 0.5f
            val sag = (1f - (abs(fx) / half)).let { (it * 0.55f) }
            val c = palette[i % palette.size]
            m.box(fx, 6.22f - sag, 0f, step * 0.42f, 0.46f, 0.03f, c[0], c[1], c[2], emissive = 0.2f)
        }
        return m.build()
    }

    fun buildFinishArch(roadWidth: Float): GpuMesh {
        val m = MeshBuilder(2000)
        val half = roadWidth * 0.5f + 1.1f
        // Bold crimson gantry pillars
        m.box(-half, 4.2f, 0f, 0.55f, 4.2f, 0.55f, 0.82f, 0.09f, 0.20f)
        m.box(half, 4.2f, 0f, 0.55f, 4.2f, 0.55f, 0.82f, 0.09f, 0.20f)
        // Overhead checkered banner
        val blocks = 12
        val span = half * 2f
        val bw = span / blocks
        for (i in 0 until blocks) {
            val bx = -half + i * bw + bw * 0.5f
            for (row in 0..1) {
                val isWhite = (i + row) % 2 == 0
                val v = if (isWhite) 0.96f else 0.08f
                m.box(bx, 7.2f + row * 0.85f, 0f, bw * 0.5f, 0.42f, 0.42f, v, v, v, emissive = if (isWhite) 0.45f else 0f)
            }
        }
        // Gold top crown lights
        m.box(0f, 8.75f, 0f, half + 0.5f, 0.14f, 0.5f, 0.98f, 0.78f, 0.18f, emissive = 0.75f)
        return m.build()
    }

    fun buildLanternPost(): GpuMesh {
        val m = MeshBuilder(600)
        m.cylinderY(0f, 0f, 4.9f, 0f, 0.14f, 0.10f, 6, 0.22f, 0.24f, 0.28f)
        m.box(0.45f, 4.85f, 0f, 0.52f, 0.08f, 0.08f, 0.22f, 0.24f, 0.28f)
        // Glowing warm amber lantern bulb
        m.box(0.92f, 4.55f, 0f, 0.20f, 0.26f, 0.20f, 1.0f, 0.80f, 0.34f, emissive = 1.0f)
        return m.build()
    }

    fun buildBoulderObstacle(): GpuMesh {
        val m = MeshBuilder(900)
        m.taperedBox(0f, 0.95f, -1.25f, 1.25f, -1.05f, 1.05f, -1.05f, 1.15f, -0.88f, 0.95f, 0.44f, 0.42f, 0.39f)
        m.taperedBox(0.92f, 1.72f, -1.02f, 1.10f, -0.86f, 0.90f, -0.45f, 0.58f, -0.40f, 0.38f, 0.52f, 0.49f, 0.46f)
        m.box(0.55f, 0.65f, 0.68f, 0.55f, 0.48f, 0.42f, 0.38f, 0.37f, 0.36f)
        return m.build()
    }

    fun buildBarrierObstacle(): GpuMesh {
        val m = MeshBuilder(1200)
        // Legs
        m.box(-1.35f, 0.55f, 0f, 0.12f, 0.55f, 0.42f, 0.28f, 0.28f, 0.30f)
        m.box(1.35f, 0.55f, 0f, 0.12f, 0.55f, 0.42f, 0.28f, 0.28f, 0.30f)
        // Striped red-white warning board
        val segs = 6
        val sw = 3.2f / segs
        for (i in 0 until segs) {
            val sx = -1.6f + i * sw + sw * 0.5f
            val isOrange = i % 2 == 0
            val r = if (isOrange) 0.95f else 0.96f
            val g = if (isOrange) 0.28f else 0.96f
            val b = if (isOrange) 0.10f else 0.96f
            m.box(sx, 1.12f, 0f, sw * 0.5f, 0.28f, 0.12f, r, g, b, emissive = if (isOrange) 0.35f else 0.2f)
            m.box(sx, 0.62f, 0f, sw * 0.5f, 0.18f, 0.10f, r, g, b, emissive = if (isOrange) 0.30f else 0.15f)
        }
        // Flashing amber warning beacons on top
        m.box(-1.1f, 1.54f, 0f, 0.16f, 0.16f, 0.16f, 1.0f, 0.68f, 0.08f, emissive = 1.0f)
        m.box(1.1f, 1.54f, 0f, 0.16f, 0.16f, 0.16f, 1.0f, 0.68f, 0.08f, emissive = 1.0f)
        return m.build()
    }

    fun buildConeClusterObstacle(): GpuMesh {
        val m = MeshBuilder(1000)
        for (offset in floatArrayOf(-0.72f, 0f, 0.72f)) {
            m.box(offset, 0.06f, 0f, 0.28f, 0.06f, 0.28f, 0.15f, 0.15f, 0.16f)
            m.cone(offset, 0.10f, 0f, 0.24f, 0.92f, 7, 1.0f, 0.38f, 0.06f, emissive = 0.28f)
            m.cylinderY(offset, 0.42f, 0.60f, 0f, 0.17f, 0.12f, 7, 0.98f, 0.98f, 0.98f, emissive = 0.55f)
        }
        return m.build()
    }

    /**
     * Builds the full static 3D mountain road, guardrails, bridges, rivers, terraced hills, and snow peaks!
     */
    fun buildWorldMeshes(track: NepalTrack, loc: NepalLocation): Triple<GpuMesh, GpuMesh, GpuMesh> {
        val roadM = MeshBuilder(90000)
        val terrainM = MeshBuilder(150000)
        val riverM = MeshBuilder(6000)

        val step = 6f
        val zStart = -40f
        val zEnd = track.totalLength + 240f
        val half = track.halfRoad
        val railOffset = half + 0.65f

        var z = zStart
        while (z < zEnd) {
            val zNext = z + step
            val cx0 = track.roadX(z); val cy0 = track.roadY(z)
            val cx1 = track.roadX(zNext); val cy1 = track.roadY(zNext)

            val segIdx = ((z - zStart) / step).toInt()
            val asphaltAlt = if (segIdx % 2 == 0) 1.0f else 0.94f
            val rr = loc.roadTint[0] * asphaltAlt
            val rg = loc.roadTint[1] * asphaltAlt
            val rb = loc.roadTint[2] * asphaltAlt

            val bridge0 = track.bridgeAt(z)
            val bridge1 = track.bridgeAt(zNext)
            val onBridge = bridge0 != null || bridge1 != null

            // Main asphalt carriageway
            roadM.quadNormal(
                cx0 - half, cy0, z,
                cx0 + half, cy0, z,
                cx1 + half, cy1, zNext,
                cx1 - half, cy1, zNext,
                0f, 1f, 0f,
                rr, rg, rb,
            )

            // Subtle crisp white road edge lines
            val lw = 0.24f
            roadM.quadNormal(cx0 - half + 0.28f, cy0 + 0.03f, z, cx0 - half + 0.28f + lw, cy0 + 0.03f, z, cx1 - half + 0.28f + lw, cy1 + 0.03f, zNext, cx1 - half + 0.28f, cy1 + 0.03f, zNext, 0f, 1f, 0f, 0.92f, 0.93f, 0.95f, 0.14f)
            roadM.quadNormal(cx0 + half - 0.28f - lw, cy0 + 0.03f, z, cx0 + half - 0.28f, cy0 + 0.03f, z, cx1 + half - 0.28f, cy1 + 0.03f, zNext, cx1 + half - 0.28f - lw, cy1 + 0.03f, zNext, 0f, 1f, 0f, 0.92f, 0.93f, 0.95f, 0.14f)

            // Dashed golden center line
            if (segIdx % 3 != 0) {
                roadM.quadNormal(cx0 - 0.14f, cy0 + 0.035f, z, cx0 + 0.14f, cy0 + 0.035f, z, cx1 + 0.14f, cy1 + 0.035f, zNext, cx1 - 0.14f, cy1 + 0.035f, zNext, 0f, 1f, 0f, 0.96f, 0.78f, 0.18f, 0.18f)
            }

            // Red/white mountain kerb rumble strips on tight curves
            val curvature = abs(track.roadSlopeDXDZ(z))
            if (curvature > 0.18f || onBridge) {
                val isRed = segIdx % 2 == 0
                val kr = if (isRed) 0.86f else 0.94f
                val kg = if (isRed) 0.14f else 0.94f
                val kb = if (isRed) 0.18f else 0.94f
                roadM.quadNormal(cx0 - half - 0.55f, cy0 + 0.04f, z, cx0 - half, cy0 + 0.04f, z, cx1 - half, cy1 + 0.04f, zNext, cx1 - half - 0.55f, cy1 + 0.04f, zNext, 0f, 1f, 0f, kr, kg, kb)
                roadM.quadNormal(cx0 + half, cy0 + 0.04f, z, cx0 + half + 0.55f, cy0 + 0.04f, z, cx1 + half + 0.55f, cy1 + 0.04f, zNext, cx1 + half, cy1 + 0.04f, zNext, 0f, 1f, 0f, kr, kg, kb)
            }

            // Guardrails (solid tall walls on bridges, crisp steel rails along turns)
            val railH = if (onBridge) 1.35f else 0.82f
            val railColor = if (onBridge) loc.bridgeColor else floatArrayOf(0.74f, 0.76f, 0.80f)
            roadM.quad(cx0 - railOffset, cy0, z, cx0 - railOffset, cy0 + railH, z, cx1 - railOffset, cy1 + railH, zNext, cx1 - railOffset, cy1, zNext, railColor[0], railColor[1], railColor[2])
            roadM.quad(cx0 + railOffset, cy0 + railH, z, cx0 + railOffset, cy0, z, cx1 + railOffset, cy1, zNext, cx1 + railOffset, cy1 + railH, zNext, railColor[0], railColor[1], railColor[2])

            // Bridge underside girder slab + vertical piers
            if (onBridge) {
                val deckDepth = 1.6f
                roadM.quad(cx0 - railOffset - 0.3f, cy0 - deckDepth, z, cx0 - railOffset - 0.3f, cy0 + 0.02f, z, cx1 - railOffset - 0.3f, cy1 + 0.02f, zNext, cx1 - railOffset - 0.3f, cy1 - deckDepth, zNext, loc.bridgeColor[0] * 0.85f, loc.bridgeColor[1] * 0.85f, loc.bridgeColor[2] * 0.85f)
                roadM.quad(cx0 + railOffset + 0.3f, cy0 + 0.02f, z, cx0 + railOffset + 0.3f, cy0 - deckDepth, z, cx1 + railOffset + 0.3f, cy1 - deckDepth, zNext, cx1 + railOffset + 0.3f, cy1 + 0.02f, zNext, loc.bridgeColor[0] * 0.85f, loc.bridgeColor[1] * 0.85f, loc.bridgeColor[2] * 0.85f)
                if (segIdx % 4 == 0) {
                    val ry = (bridge0 ?: bridge1)!!.riverLevelY - 1.5f
                    val pierH = (cy0 - deckDepth - ry).coerceAtLeast(3f)
                    roadM.box(cx0 - half * 0.65f, ry + pierH * 0.5f, z, 0.9f, pierH * 0.5f, 1.3f, loc.bridgeColor[0] * 0.72f, loc.bridgeColor[1] * 0.72f, loc.bridgeColor[2] * 0.72f)
                    roadM.box(cx0 + half * 0.65f, ry + pierH * 0.5f, z, 0.9f, pierH * 0.5f, 1.3f, loc.bridgeColor[0] * 0.72f, loc.bridgeColor[1] * 0.72f, loc.bridgeColor[2] * 0.72f)
                }
            }

            // Road shoulders & continuous undulating 3D Himalayan terrain strips
            val lateralOffsets = floatArrayOf(-120f, -66f, -34f, -16f, -(half + 1.0f), half + 1.0f, 16f, 34f, 66f, 120f)
            for (li in 0 until lateralOffsets.size - 1) {
                val oA = lateralOffsets[li]
                val oB = lateralOffsets[li + 1]
                // Skip road surface slot
                if (oA == -(half + 1.0f) && oB == half + 1.0f) continue

                val x0a = cx0 + oA; val x0b = cx0 + oB
                val x1a = cx1 + oA; val x1b = cx1 + oB
                val y0a = track.terrainHeight(x0a, z); val y0b = track.terrainHeight(x0b, z)
                val y1a = track.terrainHeight(x1a, zNext); val y1b = track.terrainHeight(x1b, zNext)

                val avgH = ((y0a + y0b + y1a + y1b) * 0.25f) - cy0
                val distFactor = (abs((oA + oB) * 0.5f) / 110f).coerceIn(0f, 1f)
                val mixT = (avgH / 26f + distFactor * 0.25f).coerceIn(0f, 1f)
                val patch = 0.92f + 0.08f * sin(z * 0.09f + li * 1.4f)
                val tr: Float
                val tg: Float
                val tb: Float
                if (avgH > 18f) {
                    val rockT = ((avgH - 18f) / 14f).coerceIn(0f, 1f)
                    tr = lerp(loc.terrainHigh[0], loc.mountainRock[0], rockT) * patch
                    tg = lerp(loc.terrainHigh[1], loc.mountainRock[1], rockT) * patch
                    tb = lerp(loc.terrainHigh[2], loc.mountainRock[2], rockT) * patch
                } else {
                    tr = lerp(loc.terrainLow[0], loc.terrainHigh[0], mixT) * patch
                    tg = lerp(loc.terrainLow[1], loc.terrainHigh[1], mixT) * patch
                    tb = lerp(loc.terrainLow[2], loc.terrainHigh[2], mixT) * patch
                }

                terrainM.quad(x0a, y0a, z, x0b, y0b, z, x1b, y1b, zNext, x1a, y1a, zNext, tr, tg, tb)
            }

            // Overhead sagging electric power line connecting roadside poles along village stretches
            if (z > 40f && z < track.totalLength - 48f && !onBridge) {
                val px0 = cx0 - (half + 2.3f)
                val px1 = cx1 - (half + 2.3f)
                val wireSag0 = abs(sin((z / 48f) * PI.toFloat())) * 0.75f
                val wireSag1 = abs(sin((zNext / 48f) * PI.toFloat())) * 0.75f
                val wy0 = cy0 + 8.15f - wireSag0
                val wy1 = cy1 + 8.15f - wireSag1
                roadM.quad(px0 - 1.1f, wy0, z, px0 - 1.0f, wy0 + 0.04f, z, px1 - 1.0f, wy1 + 0.04f, zNext, px1 - 1.1f, wy1, zNext, 0.08f, 0.09f, 0.11f)
                roadM.quad(px0 + 1.0f, wy0, z, px0 + 1.1f, wy0 + 0.04f, z, px1 + 1.1f, wy1 + 0.04f, zNext, px1 + 1.0f, wy1, zNext, 0.08f, 0.09f, 0.11f)
            }

            // Short dirt village lane turnoffs leading into roadside houses every ~240m
            if (!onBridge && segIdx % 40 == 12 && z > 80f && z < track.totalLength - 120f) {
                val laneSide = if ((segIdx / 40) % 2 == 0) 1f else -1f
                val lx0 = cx0 + laneSide * (half + 0.5f)
                val lx1 = cx0 + laneSide * (half + 15.5f)
                val ly0 = cy0 + 0.04f
                val ly1 = track.terrainHeight(lx1, z) + 0.12f
                terrainM.quadNormal(lx0, ly0, z - 2.6f, lx1, ly1, z - 2.6f, lx1, ly1, z + 2.6f, lx0, ly0, z + 2.6f, 0f, 1f, 0f, 0.56f, 0.43f, 0.28f)
            }

            z = zNext
        }

        // Dramatic flowing Himalayan rivers underneath each bridge
        for (bridge in track.bridges) {
            val midZ = (bridge.startZ + bridge.endZ) * 0.5f
            val cx = track.roadX(midZ)
            val ry = bridge.riverLevelY
            val rz0 = bridge.startZ - 26f
            val rz1 = bridge.endZ + 26f
            riverM.quadNormal(
                cx - 125f, ry, rz0,
                cx + 125f, ry, rz0,
                cx + 125f, ry, rz1,
                cx - 125f, ry, rz1,
                0f, 1f, 0f,
                loc.riverColor[0], loc.riverColor[1], loc.riverColor[2],
                emissive = 0.22f,
            )

            // Iconic Nepali steel suspension bridge portal towers & overhead catenary cables
            val towerOffset = half + 0.9f
            val towerH = 9.4f
            val br = loc.bridgeColor[0]
            val bg = loc.bridgeColor[1]
            val bb = loc.bridgeColor[2]
            val towerZs = floatArrayOf(bridge.startZ + 4f, bridge.endZ - 4f)
            for (tz in towerZs) {
                val tx = track.roadX(tz)
                val ty = track.roadY(tz)
                // Twin steel portal legs
                roadM.box(tx - towerOffset, ty + towerH * 0.5f, tz, 0.42f, towerH * 0.5f, 0.45f, br * 0.95f, bg * 0.95f, bb * 0.95f)
                roadM.box(tx + towerOffset, ty + towerH * 0.5f, tz, 0.42f, towerH * 0.5f, 0.45f, br * 0.95f, bg * 0.95f, bb * 0.95f)
                // Upper portal crossbeam & decorative safety band
                roadM.box(tx, ty + towerH - 0.5f, tz, towerOffset + 0.5f, 0.38f, 0.42f, br * 1.06f, bg * 1.06f, bb * 1.06f)
                roadM.box(tx, ty + towerH + 0.08f, tz, towerOffset + 0.52f, 0.16f, 0.46f, 0.86f, 0.16f, 0.20f)
                // Warm night warning beacons atop each tower
                roadM.box(tx - towerOffset, ty + towerH + 0.35f, tz, 0.24f, 0.24f, 0.24f, 1.0f, 0.82f, 0.38f, emissive = 0.95f)
                roadM.box(tx + towerOffset, ty + towerH + 0.35f, tz, 0.24f, 0.24f, 0.24f, 1.0f, 0.82f, 0.38f, emissive = 0.95f)
            }
            // Sweeping steel suspension cables + vertical hanger rods between the two towers
            val cableSegs = 10
            val tzStart = towerZs[0]
            val tzEnd = towerZs[1]
            for (s in 0 until cableSegs) {
                val u0 = s.toFloat() / cableSegs
                val u1 = (s + 1).toFloat() / cableSegs
                val z0 = tzStart + (tzEnd - tzStart) * u0
                val z1 = tzStart + (tzEnd - tzStart) * u1
                val sag0 = 4f * u0 * (1f - u0) * 6.4f
                val sag1 = 4f * u1 * (1f - u1) * 6.4f
                val x0 = track.roadX(z0)
                val x1 = track.roadX(z1)
                val deckY0 = track.roadY(z0)
                val deckY1 = track.roadY(z1)
                val cy0 = deckY0 + towerH - sag0
                val cy1 = deckY1 + towerH - sag1
                val cableLen = kotlin.math.sqrt((z1 - z0) * (z1 - z0) + (cy1 - cy0) * (cy1 - cy0) + (x1 - x0) * (x1 - x0))
                if (cableLen > 0.1f) {
                    val mx = (x0 + x1) * 0.5f
                    val my = (cy0 + cy1) * 0.5f
                    val mz = (z0 + z1) * 0.5f
                    val halfSpanZ = (z1 - z0) * 0.52f
                    roadM.box(mx - towerOffset, my, mz, 0.10f, 0.11f, halfSpanZ, 0.28f, 0.32f, 0.38f)
                    roadM.box(mx + towerOffset, my, mz, 0.10f, 0.11f, halfSpanZ, 0.28f, 0.32f, 0.38f)
                }
                if (s > 0) {
                    val hangerH = (cy0 - deckY0).coerceAtLeast(0.5f)
                    roadM.box(x0 - towerOffset, deckY0 + hangerH * 0.5f, z0, 0.045f, hangerH * 0.5f, 0.045f, 0.42f, 0.46f, 0.52f)
                    roadM.box(x0 + towerOffset, deckY0 + hangerH * 0.5f, z0, 0.045f, hangerH * 0.5f, 0.045f, 0.42f, 0.46f, 0.52f)
                }
            }
        }

        // Towering snow-capped Himalayan peaks ringing both flanks & horizon massif (shared with offline map)
        for (peak in track.mountains) {
            addSnowPeak(terrainM, peak.x, peak.baseY, peak.z, peak.radius, peak.height, loc)
        }

        return Triple(roadM.build(), terrainM.build(), riverM.build())
    }

    private fun addSnowPeak(
        m: MeshBuilder,
        cx: Float, baseY: Float, cz: Float,
        radius: Float, height: Float,
        loc: NepalLocation,
    ) {
        val segs = 7
        val snowRatio = 0.56f
        val midY = baseY + height * snowRatio
        val midR = radius * (1f - snowRatio * 0.88f)
        val apexY = baseY + height

        for (i in 0 until segs) {
            val a0 = (i.toDouble() / segs) * 2.0 * PI
            val a1 = ((i + 1).toDouble() / segs) * 2.0 * PI
            val x0 = cx + cos(a0).toFloat() * radius
            val z0 = cz + sin(a0).toFloat() * radius
            val x1 = cx + cos(a1).toFloat() * radius
            val z1 = cz + sin(a1).toFloat() * radius
            val mx0 = cx + cos(a0).toFloat() * midR
            val mz0 = cz + sin(a0).toFloat() * midR
            val mx1 = cx + cos(a1).toFloat() * midR
            val mz1 = cz + sin(a1).toFloat() * midR
            val shade = 0.88f + 0.14f * cos(i * 1.7f)
            // Rocky lower mountain flank
            m.quad(
                x0, baseY, z0, x1, baseY, z1, mx1, midY, mz1, mx0, midY, mz0,
                loc.mountainRock[0] * shade, loc.mountainRock[1] * shade, loc.mountainRock[2] * shade,
            )
            // Bright snow-capped peak summit
            m.tri(
                mx0, midY, mz0, mx1, midY, mz1, cx, apexY, cz,
                loc.snowTint[0] * (0.94f + 0.06f * shade),
                loc.snowTint[1] * (0.94f + 0.06f * shade),
                loc.snowTint[2] * (0.95f + 0.05f * shade),
                emissive = 0.06f,
            )
        }
    }

    fun buildGaragePedestal(): GpuMesh {
        val m = MeshBuilder(3000)
        // Wide dark circular turntable
        m.cylinderY(0f, -0.35f, 0f, 0f, 4.3f, 4.1f, 32, 0.12f, 0.16f, 0.24f)
        // Glowing gold/crimson outer ring accent
        m.cylinderY(0f, -0.02f, 0.02f, 0f, 4.02f, 3.92f, 32, 0.88f, 0.14f, 0.24f, emissive = 0.65f)
        return m.build()
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t
}
