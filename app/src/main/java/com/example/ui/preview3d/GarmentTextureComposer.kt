package com.example.ui.preview3d

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.model.ApparelDesign
import com.example.model.DecalBadgeStyle
import com.example.model.DecalFontStyle
import com.example.model.DesignLayerData
import com.example.model.GarmentSide
import com.example.model.GarmentType
import com.example.model.GraphicEmblemId
import com.example.model.LayerImageCodec
import com.example.model.LayerKind
import com.example.model.parseHexColor
import com.example.model.safeEnumValueOf
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

object GarmentTextureComposer {
    private const val TEX_SIZE = 1024
    private const val HALF_W = 512f

    fun composeTexture(context: Context, design: ApparelDesign): Bitmap {
        val bitmap = Bitmap.createBitmap(TEX_SIZE, TEX_SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val baseComposeColor = parseHexColor(design.garmentColorHex)
        val baseColor = baseComposeColor.toArgb()
        canvas.drawColor(baseColor)

        val isDark = android.graphics.Color.luminance(baseColor) < 0.28f
        val seamColor = if (isDark) {
            android.graphics.Color.argb(46, 255, 255, 255)
        } else {
            android.graphics.Color.argb(48, 0, 0, 0)
        }

        val syneTypeface = try {
            ResourcesCompat.getFont(context, R.font.syne) ?: Typeface.DEFAULT_BOLD
        } catch (_: Exception) {
            Typeface.DEFAULT_BOLD
        }
        val sansTypeface = try {
            ResourcesCompat.getFont(context, R.font.plus_jakarta_sans) ?: Typeface.SANS_SERIF
        } catch (_: Exception) {
            Typeface.SANS_SERIF
        }
        val monoTypeface = try {
            ResourcesCompat.getFont(context, R.font.jetbrains_mono) ?: Typeface.MONOSPACE
        } catch (_: Exception) {
            Typeface.MONOSPACE
        }

        // Draw subtle fabric stitch details on Front (left half) and Back (right half)
        drawGarmentTextureDetails(
            canvas = canvas,
            garmentType = design.resolvedGarmentType(),
            seamColor = seamColor,
            isDark = isDark
        )

        // Draw FRONT layers onto [0..512] and BACK layers onto [512..1024]
        design.layers.forEach { layer ->
            val side = safeEnumValueOf(layer.side, GarmentSide.FRONT)
            val panelLeft = if (side == GarmentSide.FRONT) 0f else HALF_W
            drawLayerOntoPanel(
                canvas = canvas,
                layer = layer,
                panelLeft = panelLeft,
                panelWidth = HALF_W,
                panelHeight = TEX_SIZE.toFloat(),
                syne = syneTypeface,
                sans = sansTypeface,
                mono = monoTypeface
            )
        }

        return bitmap
    }

    private fun drawGarmentTextureDetails(
        canvas: Canvas,
        garmentType: GarmentType,
        seamColor: Int,
        isDark: Boolean
    ) {
        val seamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = seamColor
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        val dashPaint = Paint(seamPaint).apply {
            pathEffect = android.graphics.DashPathEffect(floatArrayOf(10f, 8f), 0f)
        }

        // Subtle weave ribbing lines across front and back
        val weavePaint = Paint().apply {
            color = if (isDark) android.graphics.Color.argb(10, 255, 255, 255) else android.graphics.Color.argb(10, 0, 0, 0)
            strokeWidth = 1f
        }
        var y = 0f
        while (y < TEX_SIZE) {
            canvas.drawLine(0f, y, TEX_SIZE.toFloat(), y, weavePaint)
            y += 6f
        }

        // Hem double-stitch across front and back
        canvas.drawLine(0f, TEX_SIZE * 0.94f, TEX_SIZE.toFloat(), TEX_SIZE * 0.94f, seamPaint)

        when (garmentType) {
            GarmentType.TEE -> {
                // Woven crown neck tag at top center of Front
                val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.rgb(226, 183, 75)
                }
                canvas.drawRoundRect(
                    RectF(HALF_W * 0.45f, 36f, HALF_W * 0.55f, 56f),
                    4f,
                    4f,
                    tagPaint
                )
            }

            GarmentType.HOODIE -> {
                // Kangaroo pocket outline on Front bottom
                val pocketPath = Path().apply {
                    moveTo(HALF_W * 0.28f, TEX_SIZE * 0.64f)
                    lineTo(HALF_W * 0.72f, TEX_SIZE * 0.64f)
                    lineTo(HALF_W * 0.80f, TEX_SIZE * 0.76f)
                    lineTo(HALF_W * 0.80f, TEX_SIZE * 0.89f)
                    lineTo(HALF_W * 0.20f, TEX_SIZE * 0.89f)
                    lineTo(HALF_W * 0.20f, TEX_SIZE * 0.76f)
                    close()
                }
                canvas.drawPath(pocketPath, dashPaint)
            }

            GarmentType.SWEATPANTS -> {
                // Center rise & side pocket seams on Front
                canvas.drawLine(HALF_W * 0.5f, 40f, HALF_W * 0.5f, TEX_SIZE * 0.42f, seamPaint)
                canvas.drawLine(HALF_W * 0.14f, 60f, HALF_W * 0.06f, TEX_SIZE * 0.28f, seamPaint)
                canvas.drawLine(HALF_W * 0.86f, 60f, HALF_W * 0.94f, TEX_SIZE * 0.28f, seamPaint)
                // Back pocket welt
                canvas.drawRoundRect(
                    RectF(HALF_W + HALF_W * 0.58f, TEX_SIZE * 0.16f, HALF_W + HALF_W * 0.78f, TEX_SIZE * 0.21f),
                    4f,
                    4f,
                    seamPaint
                )
            }
        }
    }

    private fun drawLayerOntoPanel(
        canvas: Canvas,
        layer: DesignLayerData,
        panelLeft: Float,
        panelWidth: Float,
        panelHeight: Float,
        syne: Typeface,
        sans: Typeface,
        mono: Typeface
    ) {
        // Map normalized 2D stage coordinates [0.20..0.80] x [0.14..0.88] onto panel UV
        val uLocal = ((layer.x.toFloat() - 0.20f) / 0.60f).coerceIn(0.05f, 0.95f)
        val vLocal = ((layer.y.toFloat() - 0.14f) / 0.74f).coerceIn(0.05f, 0.95f)
        val cx = panelLeft + uLocal * panelWidth
        val cy = vLocal * panelHeight
        val alphaInt = (layer.opacity.toFloat().coerceIn(0.2f, 1.0f) * 255).toInt()
        val inkArgb = parseHexColor(layer.colorHex).toArgb()
        val scale = layer.scale.toFloat().coerceIn(0.35f, 2.4f)

        canvas.save()
        canvas.clipRect(panelLeft, 0f, panelLeft + panelWidth, panelHeight)
        canvas.translate(cx, cy)
        canvas.rotate(layer.rotation.toFloat())
        canvas.scale(scale, scale)

        when (safeEnumValueOf(layer.kind, LayerKind.GRAPHIC)) {
            LayerKind.GRAPHIC -> {
                val emblem = safeEnumValueOf(layer.graphicId, GraphicEmblemId.CROWN)
                val boxSize = 156f
                drawGraphicEmblemAndroid(
                    canvas = canvas,
                    emblem = emblem,
                    color = inkArgb,
                    alpha = alphaInt,
                    size = boxSize
                )
            }

            LayerKind.IMAGE -> {
                val bmp = LayerImageCodec.decodeBitmap(layer.imageBase64)
                if (bmp != null && !bmp.isRecycled) {
                    val maxSide = 175f
                    val ratio = bmp.width.toFloat() / bmp.height.toFloat().coerceAtLeast(1f)
                    val drawW = if (ratio >= 1f) maxSide else maxSide * ratio
                    val drawH = if (ratio >= 1f) maxSide / ratio else maxSide
                    val dst = RectF(-drawW / 2f, -drawH / 2f, drawW / 2f, drawH / 2f)
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                        alpha = alphaInt
                    }
                    canvas.drawBitmap(bmp, null, dst, paint)
                }
            }

            LayerKind.TEXT -> {
                val label = layer.text.ifBlank { "CROWN" }
                val fontStyle = safeEnumValueOf(layer.fontStyle, DecalFontStyle.DISPLAY)
                val badgeStyle = safeEnumValueOf(layer.badgeStyle, DecalBadgeStyle.NONE)
                val tf = when (fontStyle) {
                    DecalFontStyle.DISPLAY -> syne
                    DecalFontStyle.SANS -> sans
                    DecalFontStyle.MONO -> mono
                }
                val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = Typeface.create(tf, Typeface.BOLD)
                    textSize = 40f
                    textAlign = Paint.Align.CENTER
                    letterSpacing = if (fontStyle == DecalFontStyle.MONO) 0.1f else 0.04f
                }

                val bounds = Rect()
                textPaint.getTextBounds(label, 0, label.length, bounds)
                val padX = 24f
                val padY = 14f
                val boxRect = RectF(
                    -bounds.width() / 2f - padX,
                    -bounds.height() / 2f - padY,
                    bounds.width() / 2f + padX,
                    bounds.height() / 2f + padY
                )

                val isLightInk = android.graphics.Color.luminance(inkArgb) > 0.55f
                val contrastColor = if (isLightInk) {
                    android.graphics.Color.rgb(17, 18, 22)
                } else {
                    android.graphics.Color.rgb(246, 243, 236)
                }

                when (badgeStyle) {
                    DecalBadgeStyle.NONE -> {
                        textPaint.color = inkArgb
                        textPaint.alpha = alphaInt
                    }

                    DecalBadgeStyle.PILL -> {
                        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = inkArgb
                            alpha = alphaInt
                        }
                        canvas.drawRoundRect(boxRect, 40f, 40f, bgPaint)
                        textPaint.color = contrastColor
                        textPaint.alpha = alphaInt
                    }

                    DecalBadgeStyle.OUTLINE -> {
                        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = inkArgb
                            alpha = alphaInt
                            style = Paint.Style.STROKE
                            strokeWidth = 4f
                        }
                        canvas.drawRoundRect(boxRect, 10f, 10f, strokePaint)
                        textPaint.color = inkArgb
                        textPaint.alpha = alphaInt
                    }
                }

                val fm = textPaint.fontMetrics
                val baselineY = -(fm.ascent + fm.descent) / 2f
                canvas.drawText(label, 0f, baselineY, textPaint)
            }
        }

        canvas.restore()
    }

    private fun drawGraphicEmblemAndroid(
        canvas: Canvas,
        emblem: GraphicEmblemId,
        color: Int,
        alpha: Int,
        size: Float
    ) {
        val half = size / 2f
        val left = -half
        val top = -half
        val strokeW = (size * 0.055f).coerceAtLeast(3f)

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            this.alpha = alpha
            style = Paint.Style.FILL
        }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            this.alpha = alpha
            style = Paint.Style.STROKE
            strokeWidth = strokeW
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        fun px(frac: Float) = left + frac * size
        fun py(frac: Float) = top + frac * size

        when (emblem) {
            GraphicEmblemId.CROWN -> {
                val p = Path().apply {
                    moveTo(px(0.14f), py(0.72f))
                    lineTo(px(0.10f), py(0.30f))
                    lineTo(px(0.34f), py(0.50f))
                    lineTo(px(0.50f), py(0.20f))
                    lineTo(px(0.66f), py(0.50f))
                    lineTo(px(0.90f), py(0.30f))
                    lineTo(px(0.86f), py(0.72f))
                    close()
                }
                canvas.drawPath(p, fillPaint)
                canvas.drawRoundRect(
                    RectF(px(0.14f), py(0.76f), px(0.86f), py(0.85f)),
                    strokeW,
                    strokeW,
                    fillPaint
                )
            }

            GraphicEmblemId.LAUREL -> {
                val r = size * 0.38f
                val oval = RectF(-r, -r, r, r)
                canvas.drawArc(oval, 120f, 120f, false, strokePaint)
                canvas.drawArc(oval, 300f, 120f, false, strokePaint)
                val p = Path().apply {
                    moveTo(px(0.32f), py(0.58f))
                    lineTo(px(0.30f), py(0.38f))
                    lineTo(px(0.42f), py(0.48f))
                    lineTo(px(0.50f), py(0.32f))
                    lineTo(px(0.58f), py(0.48f))
                    lineTo(px(0.70f), py(0.38f))
                    lineTo(px(0.68f), py(0.58f))
                    close()
                }
                canvas.drawPath(p, fillPaint)
            }

            GraphicEmblemId.STARBURST -> {
                val points = 8
                val outerR = size * 0.44f
                val innerR = size * 0.15f
                val p = Path()
                for (i in 0 until points * 2) {
                    val r = if (i % 2 == 0) outerR else innerR
                    val angle = (i * PI / points) - PI / 2
                    val x = (r * cos(angle)).toFloat()
                    val y = (r * sin(angle)).toFloat()
                    if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
                }
                p.close()
                canvas.drawPath(p, fillPaint)
            }

            GraphicEmblemId.MONOGRAM_CC -> {
                val r = size * 0.27f
                val thick = Paint(strokePaint).apply { strokeWidth = strokeW * 1.4f }
                canvas.drawArc(RectF(-r * 1.15f, -r, r * 0.85f, r), 45f, 270f, false, thick)
                canvas.drawArc(RectF(-r * 0.25f, -r, r * 1.75f, r), 45f, 270f, false, thick)
            }

            GraphicEmblemId.GLOBE -> {
                val r = size * 0.38f
                canvas.drawCircle(0f, 0f, r, strokePaint)
                canvas.drawOval(RectF(-r * 0.48f, -r, r * 0.48f, r), strokePaint)
                canvas.drawLine(-r, 0f, r, 0f, strokePaint)
                canvas.drawLine(-r * 0.86f, -r * 0.48f, r * 0.86f, -r * 0.48f, strokePaint)
                canvas.drawLine(-r * 0.86f, r * 0.48f, r * 0.86f, r * 0.48f, strokePaint)
            }

            GraphicEmblemId.BOLT -> {
                val p = Path().apply {
                    moveTo(px(0.56f), py(0.10f))
                    lineTo(px(0.24f), py(0.54f))
                    lineTo(px(0.48f), py(0.54f))
                    lineTo(px(0.40f), py(0.90f))
                    lineTo(px(0.76f), py(0.44f))
                    lineTo(px(0.52f), py(0.44f))
                    close()
                }
                canvas.drawPath(p, fillPaint)
            }

            GraphicEmblemId.FLAME -> {
                val p = Path().apply {
                    moveTo(px(0.20f), py(0.16f))
                    lineTo(px(0.80f), py(0.16f))
                    lineTo(px(0.80f), py(0.56f))
                    quadTo(px(0.80f), py(0.80f), 0f, py(0.90f))
                    quadTo(px(0.20f), py(0.80f), px(0.20f), py(0.56f))
                    close()
                }
                canvas.drawPath(p, strokePaint)
                canvas.drawLine(px(0.30f), py(0.38f), px(0.70f), py(0.38f), strokePaint)
                canvas.drawLine(0f, py(0.24f), 0f, py(0.78f), strokePaint)
            }

            GraphicEmblemId.BARCODE -> {
                val bars = listOf(0.08f, 0.04f, 0.11f, 0.03f, 0.07f, 0.04f, 0.10f, 0.05f)
                var xCursor = px(0.14f)
                bars.forEach { wf ->
                    val bw = size * wf
                    canvas.drawRect(xCursor, py(0.24f), xCursor + bw, py(0.76f), fillPaint)
                    xCursor += bw + size * 0.025f
                }
            }

            GraphicEmblemId.CHECKER -> {
                val cols = 4
                val rows = 3
                val cellW = (size * 0.76f) / cols
                val cellH = (size * 0.54f) / rows
                val sx = px(0.12f)
                val sy = py(0.23f)
                for (r in 0 until rows) {
                    for (c in 0 until cols) {
                        if ((r + c) % 2 == 0) {
                            canvas.drawRect(
                                sx + c * cellW,
                                sy + r * cellH,
                                sx + (c + 1) * cellW,
                                sy + (r + 1) * cellH,
                                fillPaint
                            )
                        }
                    }
                }
                canvas.drawRect(sx, sy, sx + size * 0.76f, sy + size * 0.54f, strokePaint)
            }

            GraphicEmblemId.WING -> {
                val p = Path().apply {
                    moveTo(px(0.12f), py(0.32f))
                    lineTo(px(0.88f), py(0.24f))
                    lineTo(px(0.72f), py(0.44f))
                    lineTo(px(0.84f), py(0.44f))
                    lineTo(px(0.62f), py(0.60f))
                    lineTo(px(0.74f), py(0.60f))
                    lineTo(px(0.34f), py(0.76f))
                    quadTo(px(0.20f), py(0.58f), px(0.12f), py(0.32f))
                    close()
                }
                canvas.drawPath(p, fillPaint)
            }

            GraphicEmblemId.DIAMOND -> {
                val p = Path().apply {
                    moveTo(px(0.28f), py(0.22f))
                    lineTo(px(0.72f), py(0.22f))
                    lineTo(px(0.88f), py(0.42f))
                    lineTo(0f, py(0.84f))
                    lineTo(px(0.12f), py(0.42f))
                    close()
                }
                canvas.drawPath(p, strokePaint)
                canvas.drawLine(px(0.12f), py(0.42f), px(0.88f), py(0.42f), strokePaint)
                canvas.drawLine(px(0.28f), py(0.22f), 0f, py(0.84f), strokePaint)
                canvas.drawLine(px(0.72f), py(0.22f), 0f, py(0.84f), strokePaint)
            }

            GraphicEmblemId.COMPASS -> {
                val p = Path().apply {
                    moveTo(0f, py(0.10f))
                    lineTo(px(0.59f), py(0.41f))
                    lineTo(px(0.90f), 0f)
                    lineTo(px(0.59f), py(0.59f))
                    lineTo(0f, py(0.90f))
                    lineTo(px(0.41f), py(0.59f))
                    lineTo(px(0.10f), 0f)
                    lineTo(px(0.41f), py(0.41f))
                    close()
                }
                canvas.drawPath(p, fillPaint)
                canvas.drawCircle(0f, 0f, size * 0.22f, strokePaint)
            }
        }
    }
}
