package com.example.ui.preview3d

import com.example.model.GarmentFit
import com.example.model.GarmentType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class MeshData(
    val vertices: FloatArray,
    val indices: ShortArray
)

object GarmentMeshBuilder {
    private data class Vertex(
        val x: Float,
        val y: Float,
        val z: Float,
        val u: Float,
        val v: Float
    )

    private class Builder {
        val vertices = mutableListOf<Vertex>()
        val triangles = mutableListOf<Int>()

        fun addVertex(x: Float, y: Float, z: Float, u: Float, v: Float): Int {
            vertices.add(Vertex(x, y, z, u, v))
            return vertices.lastIndex
        }

        fun addQuad(a: Int, b: Int, c: Int, d: Int) {
            triangles.add(a); triangles.add(b); triangles.add(c)
            triangles.add(a); triangles.add(c); triangles.add(d)
        }

        fun addRingLoft(
            rings: List<List<Int>>,
            closedCapBottom: Boolean = false,
            closedCapTop: Boolean = false
        ) {
            for (r in 0 until rings.lastIndex) {
                val ringA = rings[r]
                val ringB = rings[r + 1]
                val count = ringA.size
                for (i in 0 until count - 1) {
                    addQuad(ringA[i], ringA[i + 1], ringB[i + 1], ringB[i])
                }
            }
            if (closedCapBottom && rings.isNotEmpty()) {
                val first = rings.first()
                var cx = 0f; var cy = 0f; var cz = 0f
                first.forEach { idx ->
                    cx += vertices[idx].x; cy += vertices[idx].y; cz += vertices[idx].z
                }
                val n = first.size.toFloat()
                val center = addVertex(cx / n, cy / n, cz / n, 0.02f, 0.96f)
                for (i in 0 until first.size - 1) {
                    triangles.add(center); triangles.add(first[i + 1]); triangles.add(first[i])
                }
            }
            if (closedCapTop && rings.isNotEmpty()) {
                val last = rings.last()
                var cx = 0f; var cy = 0f; var cz = 0f
                last.forEach { idx ->
                    cx += vertices[idx].x; cy += vertices[idx].y; cz += vertices[idx].z
                }
                val n = last.size.toFloat()
                val center = addVertex(cx / n, cy / n, cz / n, 0.02f, 0.04f)
                for (i in 0 until last.size - 1) {
                    triangles.add(center); triangles.add(last[i]); triangles.add(last[i + 1])
                }
            }
        }

        fun build(): MeshData {
            val nx = FloatArray(vertices.size)
            val ny = FloatArray(vertices.size)
            val nz = FloatArray(vertices.size)

            var t = 0
            while (t + 2 < triangles.size) {
                val i0 = triangles[t]
                val i1 = triangles[t + 1]
                val i2 = triangles[t + 2]
                val v0 = vertices[i0]
                val v1 = vertices[i1]
                val v2 = vertices[i2]

                val ux = v1.x - v0.x
                val uy = v1.y - v0.y
                val uz = v1.z - v0.z
                val vx = v2.x - v0.x
                val vy = v2.y - v0.y
                val vz = v2.z - v0.z

                val fnx = uy * vz - uz * vy
                val fny = uz * vx - ux * vz
                val fnz = ux * vy - uy * vx

                nx[i0] += fnx; ny[i0] += fny; nz[i0] += fnz
                nx[i1] += fnx; ny[i1] += fny; nz[i1] += fnz
                nx[i2] += fnx; ny[i2] += fny; nz[i2] += fnz
                t += 3
            }

            val outVerts = FloatArray(vertices.size * 8)
            for (i in vertices.indices) {
                val len = sqrt(nx[i] * nx[i] + ny[i] * ny[i] + nz[i] * nz[i]).coerceAtLeast(1e-5f)
                val v = vertices[i]
                val base = i * 8
                outVerts[base] = v.x
                outVerts[base + 1] = v.y
                outVerts[base + 2] = v.z
                outVerts[base + 3] = nx[i] / len
                outVerts[base + 4] = ny[i] / len
                outVerts[base + 5] = nz[i] / len
                outVerts[base + 6] = v.u
                outVerts[base + 7] = v.v
            }

            val outIndices = ShortArray(triangles.size) { idx -> triangles[idx].toShort() }
            return MeshData(outVerts, outIndices)
        }
    }

    fun buildMesh(garmentType: GarmentType, fit: GarmentFit): MeshData {
        return when (garmentType) {
            GarmentType.TEE -> buildTeeMesh(fit)
            GarmentType.HOODIE -> buildHoodieMesh(fit)
            GarmentType.SWEATPANTS -> buildSweatpantsMesh(fit)
        }
    }

    private fun buildTeeMesh(fit: GarmentFit): MeshData {
        val builder = Builder()
        val widthScale = when (fit) {
            GarmentFit.BOXY -> 1.0f
            GarmentFit.OVERSIZED -> 1.12f
            GarmentFit.RELAXED -> 0.96f
        }

        // Front panel & Back panel built as clean UV-continuous halves around torso
        val heightSteps = 24
        val halfSegs = 20

        fun buildTorsoSide(isFront: Boolean) {
            val rings = mutableListOf<List<Int>>()
            for (yi in 0..heightSteps) {
                val vFrac = yi / heightSteps.toFloat() // 0 = bottom, 1 = shoulder/collar
                val yBase = -0.68f + vFrac * 1.32f
                val rxBase = when {
                    vFrac < 0.15f -> 0.44f - (0.15f - vFrac) * 0.08f
                    vFrac < 0.72f -> 0.44f + (vFrac - 0.15f) * 0.08f
                    else -> 0.49f - (vFrac - 0.72f) * 0.85f
                } * widthScale
                val rzBase = (0.21f + 0.04f * sin(vFrac * PI).toFloat()) * (if (fit == GarmentFit.OVERSIZED) 1.06f else 1f)

                val ring = mutableListOf<Int>()
                for (si in 0..halfSegs) {
                    val sFrac = si / halfSegs.toFloat() // 0 = left side (-X), 1 = right side (+X) for front
                    val angle = if (isFront) {
                        PI.toFloat() - sFrac * PI.toFloat()
                    } else {
                        -sFrac * PI.toFloat()
                    }
                    val cosA = cos(angle)
                    val sinA = sin(angle)

                    val x = cosA * rxBase
                    val drape = 0.012f * sin(sFrac * PI * 3f).toFloat() * (1f - vFrac * 0.5f)
                    val z = sinA * rzBase + (if (isFront) drape else -drape)

                    // Neck scoop near top center
                    val centerProximity = (1f - kotlin.math.abs(cosA)).coerceIn(0f, 1f)
                    val neckScoop = if (vFrac > 0.85f) {
                        val tNeck = (vFrac - 0.85f) / 0.15f
                        val scoopDepth = if (isFront) 0.14f else 0.05f
                        -tNeck * scoopDepth * centerProximity * centerProximity
                    } else 0f

                    val y = yBase + neckScoop

                    // UV mapping: Front occupies u in [0.02..0.48], Back occupies u in [0.52..0.98]
                    val u = if (isFront) {
                        0.02f + sFrac * 0.46f
                    } else {
                        // Back: sFrac=0 is +X (viewer's left when rotated 180 deg) -> u=0.52
                        0.52f + sFrac * 0.46f
                    }
                    val v = 0.96f - vFrac * 0.92f
                    ring.add(builder.addVertex(x, y, z, u, v))
                }
                rings.add(ring)
            }
            builder.addRingLoft(rings, closedCapBottom = true, closedCapTop = false)
        }

        buildTorsoSide(isFront = true)
        buildTorsoSide(isFront = false)

        // Ribbed crew collar ring
        addCollarRing(builder, widthScale)

        // Left and Right short sleeves
        addSleeveTube(
            builder = builder,
            isLeft = true,
            shoulderX = -0.45f * widthScale,
            shoulderY = 0.44f,
            length = 0.34f,
            dropAngle = 0.56f,
            radiusStart = 0.165f,
            radiusEnd = 0.145f
        )
        addSleeveTube(
            builder = builder,
            isLeft = false,
            shoulderX = 0.45f * widthScale,
            shoulderY = 0.44f,
            length = 0.34f,
            dropAngle = 0.56f,
            radiusStart = 0.165f,
            radiusEnd = 0.145f
        )

        return builder.build()
    }

    private fun buildHoodieMesh(fit: GarmentFit): MeshData {
        val builder = Builder()
        val widthScale = when (fit) {
            GarmentFit.BOXY -> 1.05f
            GarmentFit.OVERSIZED -> 1.15f
            GarmentFit.RELAXED -> 1.0f
        }

        val heightSteps = 26
        val halfSegs = 20

        fun buildTorsoSide(isFront: Boolean) {
            val rings = mutableListOf<List<Int>>()
            for (yi in 0..heightSteps) {
                val vFrac = yi / heightSteps.toFloat()
                val yBase = -0.70f + vFrac * 1.32f
                val ribTaper = if (vFrac < 0.10f) 0.94f else 1.0f
                val rxBase = when {
                    vFrac < 0.76f -> (0.47f + 0.04f * sin(vFrac * PI * 0.8f).toFloat()) * ribTaper
                    else -> 0.50f - (vFrac - 0.76f) * 0.88f
                } * widthScale
                val rzBase = (0.24f + 0.05f * sin(vFrac * PI).toFloat()) * ribTaper

                val ring = mutableListOf<Int>()
                for (si in 0..halfSegs) {
                    val sFrac = si / halfSegs.toFloat()
                    val angle = if (isFront) PI.toFloat() - sFrac * PI.toFloat() else -sFrac * PI.toFloat()
                    val cosA = cos(angle)
                    val sinA = sin(angle)

                    val x = cosA * rxBase
                    // Kangaroo pocket slight forward relief on lower front
                    val pocketBump = if (isFront && vFrac in 0.14f..0.40f && kotlin.math.abs(cosA) < 0.55f) {
                        0.025f * sin(((vFrac - 0.14f) / 0.26f) * PI).toFloat()
                    } else 0f
                    val z = sinA * rzBase + pocketBump

                    val u = if (isFront) 0.02f + sFrac * 0.46f else 0.52f + sFrac * 0.46f
                    val v = 0.96f - vFrac * 0.92f
                    ring.add(builder.addVertex(x, yBase, z, u, v))
                }
                rings.add(ring)
            }
            builder.addRingLoft(rings, closedCapBottom = true, closedCapTop = false)
        }

        buildTorsoSide(isFront = true)
        buildTorsoSide(isFront = false)

        // Sculpted 3D Hood rising above collar
        addHoodMesh(builder, widthScale)

        // Two front drawstrings
        addDrawstringCord(builder, xOffset = -0.07f, zFront = 0.21f)
        addDrawstringCord(builder, xOffset = 0.07f, zFront = 0.21f)

        // Long Sleeves
        addSleeveTube(
            builder = builder,
            isLeft = true,
            shoulderX = -0.47f * widthScale,
            shoulderY = 0.44f,
            length = 0.72f,
            dropAngle = 0.82f,
            radiusStart = 0.18f,
            radiusEnd = 0.115f
        )
        addSleeveTube(
            builder = builder,
            isLeft = false,
            shoulderX = 0.47f * widthScale,
            shoulderY = 0.44f,
            length = 0.72f,
            dropAngle = 0.82f,
            radiusStart = 0.18f,
            radiusEnd = 0.115f
        )

        return builder.build()
    }

    private fun buildSweatpantsMesh(fit: GarmentFit): MeshData {
        val builder = Builder()
        val widthScale = when (fit) {
            GarmentFit.BOXY -> 1.0f
            GarmentFit.OVERSIZED -> 1.12f
            GarmentFit.RELAXED -> 1.05f
        }

        // Upper pelvis/waist section (y: 0.15..0.68)
        val waistRings = 12
        val halfSegs = 18
        fun buildPelvisSide(isFront: Boolean) {
            val rings = mutableListOf<List<Int>>()
            for (yi in 0..waistRings) {
                val frac = yi / waistRings.toFloat()
                val y = 0.12f + frac * 0.56f
                val rx = (0.40f - frac * 0.04f) * widthScale
                val rz = 0.22f - frac * 0.02f
                val ring = mutableListOf<Int>()
                for (si in 0..halfSegs) {
                    val sFrac = si / halfSegs.toFloat()
                    val angle = if (isFront) PI.toFloat() - sFrac * PI.toFloat() else -sFrac * PI.toFloat()
                    val x = cos(angle) * rx
                    val z = sin(angle) * rz
                    val u = if (isFront) 0.02f + sFrac * 0.46f else 0.52f + sFrac * 0.46f
                    val v = 0.42f - frac * 0.38f
                    ring.add(builder.addVertex(x, y, z, u, v))
                }
                rings.add(ring)
            }
            builder.addRingLoft(rings, closedCapBottom = true, closedCapTop = true)
        }
        buildPelvisSide(isFront = true)
        buildPelvisSide(isFront = false)

        // Left & Right tapered legs (y: -0.78..0.16)
        fun addPantLeg(isLeft: Boolean) {
            val sign = if (isLeft) -1f else 1f
            val legRings = 18
            val segs = 20
            val rings = mutableListOf<List<Int>>()
            for (yi in 0..legRings) {
                val frac = yi / legRings.toFloat() // 0 = ankle, 1 = hip
                val y = -0.78f + frac * 0.94f
                val cuffTaper = if (frac < 0.08f) 0.85f else 1.0f
                val r = (0.115f + frac * 0.095f) * cuffTaper * widthScale
                val cx = sign * (0.20f + frac * 0.02f) * widthScale
                val ring = mutableListOf<Int>()
                for (si in 0..segs) {
                    val sFrac = si / segs.toFloat()
                    val theta = sFrac * 2f * PI.toFloat()
                    val x = cx + cos(theta) * r
                    val z = sin(theta) * r * 0.95f
                    val isFrontFace = sin(theta) >= 0f
                    val xNorm = ((x / (0.45f * widthScale)) + 1f) * 0.5f
                    val u = if (isFrontFace) {
                        0.02f + xNorm.coerceIn(0f, 1f) * 0.46f
                    } else {
                        0.52f + (1f - xNorm.coerceIn(0f, 1f)) * 0.46f
                    }
                    val v = 0.96f - frac * 0.54f
                    ring.add(builder.addVertex(x, y, z, u, v))
                }
                rings.add(ring)
            }
            builder.addRingLoft(rings, closedCapBottom = true, closedCapTop = false)
        }
        addPantLeg(isLeft = true)
        addPantLeg(isLeft = false)

        return builder.build()
    }

    private fun addCollarRing(builder: Builder, widthScale: Float) {
        val segs = 28
        val rings = mutableListOf<List<Int>>()
        val profileSteps = 5
        for (pi in 0..profileSteps) {
            val pFrac = pi / profileSteps.toFloat()
            val pAngle = pFrac * PI.toFloat()
            val ring = mutableListOf<Int>()
            for (si in 0..segs) {
                val sFrac = si / segs.toFloat()
                val theta = sFrac * 2f * PI.toFloat()
                val cosT = cos(theta)
                val sinT = sin(theta)
                val rx = 0.21f * widthScale + sin(pAngle) * 0.028f
                val rz = 0.14f + sin(pAngle) * 0.025f
                val scoop = if (sinT > 0f) -0.10f * sinT else -0.03f * (-sinT)
                val y = 0.58f + scoop + cos(pAngle) * 0.03f
                ring.add(builder.addVertex(cosT * rx, y, sinT * rz, 0.03f, 0.03f))
            }
            rings.add(ring)
        }
        builder.addRingLoft(rings)
    }

    private fun addHoodMesh(builder: Builder, widthScale: Float) {
        val steps = 14
        val segs = 22
        val rings = mutableListOf<List<Int>>()
        for (hi in 0..steps) {
            val hFrac = hi / steps.toFloat() // 0 = base collar, 1 = top crown of hood
            val ring = mutableListOf<Int>()
            val radiusX = (0.24f + 0.05f * sin(hFrac * PI).toFloat()) * widthScale
            val radiusZ = 0.22f + 0.04f * sin(hFrac * PI).toFloat()
            val centerY = 0.56f + hFrac * 0.34f
            val centerZ = -0.04f - hFrac * 0.06f

            for (si in 0..segs) {
                val sFrac = si / segs.toFloat()
                // Open front face of hood (-115 deg .. +115 deg around back)
                val angle = (-1.18f + sFrac * 2.36f) * PI.toFloat() * 0.5f - PI.toFloat() * 0.5f
                val x = cos(angle) * radiusX * (1f - hFrac * 0.35f)
                val z = centerZ + sin(angle) * radiusZ
                val y = centerY - hFrac * hFrac * 0.06f
                ring.add(builder.addVertex(x, y, z, 0.03f, 0.04f))
            }
            rings.add(ring)
        }
        builder.addRingLoft(rings, closedCapBottom = false, closedCapTop = true)
    }

    private fun addDrawstringCord(builder: Builder, xOffset: Float, zFront: Float) {
        val segs = 8
        val rings = mutableListOf<List<Int>>()
        for (yi in 0..6) {
            val frac = yi / 6f
            val y = 0.52f - frac * 0.25f
            val z = zFront + 0.015f - frac * 0.01f
            val ring = mutableListOf<Int>()
            for (si in 0..segs) {
                val theta = (si / segs.toFloat()) * 2f * PI.toFloat()
                ring.add(
                    builder.addVertex(
                        x = xOffset + cos(theta) * 0.012f,
                        y = y,
                        z = z + sin(theta) * 0.012f,
                        u = 0.02f,
                        v = 0.02f
                    )
                )
            }
            rings.add(ring)
        }
        builder.addRingLoft(rings, closedCapBottom = true, closedCapTop = true)
    }

    private fun addSleeveTube(
        builder: Builder,
        isLeft: Boolean,
        shoulderX: Float,
        shoulderY: Float,
        length: Float,
        dropAngle: Float,
        radiusStart: Float,
        radiusEnd: Float
    ) {
        val sign = if (isLeft) -1f else 1f
        val lengthSteps = 12
        val radialSteps = 18
        val rings = mutableListOf<List<Int>>()

        val dirX = sign * cos(dropAngle)
        val dirY = -sin(dropAngle)
        // Perpendicular vector in XY plane for sleeve cross-section
        val perpX = -dirY
        val perpY = dirX

        for (li in 0..lengthSteps) {
            val frac = li / lengthSteps.toFloat()
            val r = radiusStart + (radiusEnd - radiusStart) * frac
            val cx = shoulderX + dirX * length * frac
            val cy = shoulderY + dirY * length * frac
            val ring = mutableListOf<Int>()
            for (ri in 0..radialSteps) {
                val theta = (ri / radialSteps.toFloat()) * 2f * PI.toFloat()
                val c = cos(theta)
                val s = sin(theta)
                val x = cx + perpX * c * r
                val y = cy + perpY * c * r
                val z = s * r * 0.92f
                // Sample fabric corner in texture atlas
                ring.add(builder.addVertex(x, y, z, 0.03f, 0.03f))
            }
            rings.add(ring)
        }
        builder.addRingLoft(rings, closedCapBottom = false, closedCapTop = true)
    }
}
