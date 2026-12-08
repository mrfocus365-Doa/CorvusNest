package com.example.ui.canvas

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ApparelDesign
import com.example.model.DecalBadgeStyle
import com.example.model.DecalFontStyle
import com.example.model.DesignLayerData
import com.example.model.GarmentFit
import com.example.model.GarmentSide
import com.example.model.GarmentType
import com.example.model.GraphicEmblemId
import com.example.model.LayerImageCodec
import com.example.model.LayerKind
import com.example.model.parseHexColor
import com.example.model.safeEnumValueOf
import com.example.ui.theme.CrownGold
import com.example.ui.theme.JakartaSansFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SyneFontFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun InteractiveGarmentStage(
    design: ApparelDesign,
    activeSide: GarmentSide,
    selectedLayerId: String?,
    onSelectLayer: (String?) -> Unit,
    onGestureStart: () -> Unit,
    onMoveSelectedLayer: (Float, Float) -> Unit,
    onTransformSelectedLayer: (Float, Float) -> Unit,
    onDeleteSelectedLayer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val garmentType = design.resolvedGarmentType()
    val fit = design.resolvedFit()
    val fabricColor = parseHexColor(design.garmentColorHex)
    val visibleLayers = remember(design.layers, activeSide) {
        design.layers.filter { it.side == activeSide.name }
    }
    var isDragging by remember { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures { onSelectLayer(null) }
            },
        contentAlignment = Alignment.Center
    ) {
        val stageW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val stageH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val density = LocalDensity.current

        // Studio blueprint dot/grid backdrop
        Canvas(modifier = Modifier.fillMaxSize()) {
            val gridStep = 28.dp.toPx()
            val lineColor = Color.White.copy(alpha = 0.045f)
            var gx = gridStep
            while (gx < size.width) {
                drawLine(lineColor, Offset(gx, 0f), Offset(gx, size.height), strokeWidth = 1f)
                gx += gridStep
            }
            var gy = gridStep
            while (gy < size.height) {
                drawLine(lineColor, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1f)
                gy += gridStep
            }
        }

        // Vector garment silhouette
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp)
                .testTag("garment_canvas")
        ) {
            drawGarmentSilhouette(
                garmentType = garmentType,
                fit = fit,
                side = activeSide,
                fabricColor = fabricColor,
                sizeTag = design.sizeTag
            )

            if (isDragging || selectedLayerId != null) {
                val safeLeft = size.width * 0.25f
                val safeTop = size.height * 0.22f
                val safeWidth = size.width * 0.50f
                val safeHeight = size.height * 0.54f
                drawRoundRect(
                    color = CrownGold.copy(alpha = if (isDragging) 0.65f else 0.28f),
                    topLeft = Offset(safeLeft, safeTop),
                    size = Size(safeWidth, safeHeight),
                    cornerRadius = CornerRadius(12.dp.toPx()),
                    style = Stroke(
                        width = 1.4.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)
                    )
                )
            }
        }

        // Placed interactive layers
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
        ) {
            visibleLayers.forEach { layer ->
                val isSelected = layer.layerId == selectedLayerId
                val centerX = (layer.x.toFloat() * stageW)
                val centerY = (layer.y.toFloat() * stageH)
                val baseBoxDp = when (layer.kind) {
                    LayerKind.GRAPHIC.name -> 108.dp
                    LayerKind.IMAGE.name -> 118.dp
                    else -> 170.dp
                }
                val boxPx = with(density) { baseBoxDp.toPx() }

                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = (centerX - boxPx / 2f).roundToInt(),
                                y = (centerY - boxPx / 2f).roundToInt()
                            )
                        }
                        .size(baseBoxDp)
                        .graphicsLayer {
                            scaleX = layer.scale.toFloat()
                            scaleY = layer.scale.toFloat()
                            rotationZ = layer.rotation.toFloat()
                        }
                        .pointerInput(layer.layerId, stageW, stageH) {
                            detectTapGestures {
                                onSelectLayer(layer.layerId)
                            }
                        }
                        .pointerInput(layer.layerId, stageW, stageH) {
                            detectDragGestures(
                                onDragStart = {
                                    onSelectLayer(layer.layerId)
                                    onGestureStart()
                                    isDragging = true
                                },
                                onDragEnd = { isDragging = false },
                                onDragCancel = { isDragging = false },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    onMoveSelectedLayer(
                                        dragAmount.x / stageW,
                                        dragAmount.y / stageH
                                    )
                                }
                            )
                        }
                        .then(
                            if (isSelected) {
                                Modifier.pointerInput(layer.layerId) {
                                    detectTransformGestures { _, _, zoom, rotation ->
                                        if (zoom != 1f || rotation != 0f) {
                                            onTransformSelectedLayer(zoom, rotation)
                                        }
                                    }
                                }
                            } else {
                                Modifier
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .border(
                                    width = 1.6.dp,
                                    color = CrownGold,
                                    shape = RoundedCornerShape(10.dp)
                                )
                        )
                    }

                    LayerArtwork(
                        layer = layer,
                        fabricColor = fabricColor,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp)
                            .alpha(layer.opacity.toFloat().coerceIn(0.2f, 1f))
                    )

                    if (isSelected) {
                        IconButton(
                            onClick = onDeleteSelectedLayer,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = 12.dp, y = (-12).dp)
                                .size(28.dp)
                                .background(MaterialTheme.colorScheme.error, CircleShape)
                                .testTag("layer_quick_delete")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Remove layer",
                                tint = MaterialTheme.colorScheme.onError,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GarmentThumbnailPreview(
    design: ApparelDesign,
    side: GarmentSide = GarmentSide.FRONT,
    modifier: Modifier = Modifier
) {
    val garmentType = design.resolvedGarmentType()
    val fit = design.resolvedFit()
    val fabricColor = parseHexColor(design.garmentColorHex)
    val layers = remember(design.layers, side) {
        design.layers.filter { it.side == side.name }
    }

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        val w = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val h = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val density = LocalDensity.current

        Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
            drawGarmentSilhouette(
                garmentType = garmentType,
                fit = fit,
                side = side,
                fabricColor = fabricColor,
                sizeTag = design.sizeTag,
                isThumbnail = true
            )
        }

        layers.forEach { layer ->
            val miniSizeDp = when (layer.kind) {
                LayerKind.GRAPHIC.name -> 34.dp
                LayerKind.IMAGE.name -> 38.dp
                else -> 64.dp
            }
            val boxPx = with(density) { miniSizeDp.toPx() }
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset {
                        IntOffset(
                            x = (layer.x.toFloat() * w - boxPx / 2f).roundToInt(),
                            y = (layer.y.toFloat() * h - boxPx / 2f).roundToInt()
                        )
                    }
                    .size(miniSizeDp)
                    .graphicsLayer {
                        scaleX = layer.scale.toFloat() * 0.85f
                        scaleY = layer.scale.toFloat() * 0.85f
                        rotationZ = layer.rotation.toFloat()
                    }
                    .alpha(layer.opacity.toFloat()),
                contentAlignment = Alignment.Center
            ) {
                LayerArtwork(
                    layer = layer,
                    fabricColor = fabricColor,
                    isThumbnail = true,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
fun LayerArtwork(
    layer: DesignLayerData,
    fabricColor: Color,
    isThumbnail: Boolean = false,
    modifier: Modifier = Modifier
) {
    val inkColor = parseHexColor(layer.colorHex, CrownGold)
    val kind = safeEnumValueOf(layer.kind, LayerKind.GRAPHIC)

    when (kind) {
        LayerKind.GRAPHIC -> {
            val emblem = safeEnumValueOf(layer.graphicId, GraphicEmblemId.CROWN)
            Canvas(modifier = modifier) {
                drawGraphicEmblem(emblem = emblem, color = inkColor)
            }
        }

        LayerKind.IMAGE -> {
            val imageBitmap = remember(layer.imageBase64) {
                LayerImageCodec.decodeImageBitmap(layer.imageBase64)
            }
            if (imageBitmap != null) {
                Image(
                    bitmap = imageBitmap,
                    contentDescription = "Uploaded graphic artwork",
                    contentScale = ContentScale.Fit,
                    modifier = modifier.clip(RoundedCornerShape(if (isThumbnail) 3.dp else 6.dp))
                )
            }
        }

        LayerKind.TEXT -> {
            val fontStyle = safeEnumValueOf(layer.fontStyle, DecalFontStyle.DISPLAY)
            val badgeStyle = safeEnumValueOf(layer.badgeStyle, DecalBadgeStyle.NONE)
            val fontFamily = when (fontStyle) {
                DecalFontStyle.DISPLAY -> SyneFontFamily
                DecalFontStyle.SANS -> JakartaSansFontFamily
                DecalFontStyle.MONO -> JetBrainsMonoFontFamily
            }
            val textSize = if (isThumbnail) 8.sp else 16.sp
            val contrastText = if (inkColor.luminance() > 0.55f) Color(0xFF111216) else Color(0xFFF6F3EC)

            Box(
                modifier = modifier,
                contentAlignment = Alignment.Center
            ) {
                val pillModifier = when (badgeStyle) {
                    DecalBadgeStyle.NONE -> Modifier
                    DecalBadgeStyle.PILL -> Modifier
                        .background(inkColor, RoundedCornerShape(50))
                        .padding(horizontal = if (isThumbnail) 5.dp else 12.dp, vertical = if (isThumbnail) 2.dp else 6.dp)
                    DecalBadgeStyle.OUTLINE -> Modifier
                        .border(if (isThumbnail) 1.dp else 2.dp, inkColor, RoundedCornerShape(4.dp))
                        .background(fabricColor.copy(alpha = 0.25f), RoundedCornerShape(4.dp))
                        .padding(horizontal = if (isThumbnail) 5.dp else 12.dp, vertical = if (isThumbnail) 2.dp else 6.dp)
                }
                Text(
                    text = layer.text.ifBlank { "CROWN" },
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = textSize,
                    letterSpacing = if (fontStyle == DecalFontStyle.MONO) 1.5.sp else 0.6.sp,
                    color = if (badgeStyle == DecalBadgeStyle.PILL) contrastText else inkColor,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    modifier = pillModifier
                )
            }
        }
    }
}

private fun DrawScope.drawGarmentSilhouette(
    garmentType: GarmentType,
    fit: GarmentFit,
    side: GarmentSide,
    fabricColor: Color,
    sizeTag: String,
    isThumbnail: Boolean = false
) {
    val isDark = fabricColor.luminance() < 0.28f
    val highlight = if (isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.35f)
    val shadow = Color.Black.copy(alpha = if (isDark) 0.45f else 0.18f)
    val seamColor = if (isDark) Color.White.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.18f)
    val outlineColor = if (isDark) Color.White.copy(alpha = 0.25f) else Color.Black.copy(alpha = 0.25f)

    val fitWidthBoost = when (fit) {
        GarmentFit.BOXY -> 0.02f
        GarmentFit.OVERSIZED -> 0.055f
        GarmentFit.RELAXED -> 0f
    }

    val fabricBrush = Brush.verticalGradient(
        colors = listOf(
            fabricColor.copy(alpha = 1f),
            lerpColor(fabricColor, shadow, 0.22f)
        )
    )

    val w = size.width
    val h = size.height
    val strokeW = if (isThumbnail) 1.2.dp.toPx() else 1.8.dp.toPx()
    val seamStroke = Stroke(
        width = if (isThumbnail) 0.8.dp.toPx() else 1.2.dp.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
    )

    when (garmentType) {
        GarmentType.TEE -> {
            val shoulderInset = 0.24f - fitWidthBoost
            val hemInset = 0.24f - fitWidthBoost
            val sleeveEndX = 0.05f - (fitWidthBoost * 0.3f)
            val bodyPath = Path().apply {
                moveTo(w * 0.38f, h * 0.12f) // left collar
                if (side == GarmentSide.FRONT) {
                    quadraticTo(w * 0.50f, h * 0.22f, w * 0.62f, h * 0.12f)
                } else {
                    quadraticTo(w * 0.50f, h * 0.155f, w * 0.62f, h * 0.12f)
                }
                lineTo(w * (1f - shoulderInset), h * 0.17f) // right shoulder
                lineTo(w * (1f - sleeveEndX), h * 0.38f) // right sleeve outer
                lineTo(w * (0.86f - fitWidthBoost * 0.4f), h * 0.46f) // right sleeve cuff
                lineTo(w * (1f - hemInset), h * 0.36f) // right armpit
                lineTo(w * (1f - hemInset), h * 0.88f) // right bottom hem
                lineTo(w * hemInset, h * 0.88f) // left bottom hem
                lineTo(w * hemInset, h * 0.36f) // left armpit
                lineTo(w * (0.14f + fitWidthBoost * 0.4f), h * 0.46f) // left sleeve cuff
                lineTo(w * sleeveEndX, h * 0.38f) // left sleeve outer
                lineTo(w * shoulderInset, h * 0.17f) // left shoulder
                close()
            }
            drawPath(bodyPath, brush = fabricBrush)
            drawPath(bodyPath, color = outlineColor, style = Stroke(strokeW, join = StrokeJoin.Round))

            // Collar ribbing
            val collarPath = Path().apply {
                moveTo(w * 0.37f, h * 0.12f)
                if (side == GarmentSide.FRONT) {
                    quadraticTo(w * 0.50f, h * 0.235f, w * 0.63f, h * 0.12f)
                } else {
                    quadraticTo(w * 0.50f, h * 0.165f, w * 0.63f, h * 0.12f)
                }
            }
            drawPath(collarPath, color = seamColor, style = Stroke(if (isThumbnail) 2.dp.toPx() else 5.dp.toPx()))

            // Neck woven label on front view
            if (side == GarmentSide.FRONT && !isThumbnail) {
                drawRoundRect(
                    color = CrownGold.copy(alpha = 0.85f),
                    topLeft = Offset(w * 0.475f, h * 0.175f),
                    size = Size(w * 0.05f, h * 0.025f),
                    cornerRadius = CornerRadius(3f)
                )
            }

            // Double-needle hem seam
            drawLine(seamColor, Offset(w * hemInset, h * 0.855f), Offset(w * (1f - hemInset), h * 0.855f), strokeWidth = strokeW * 0.7f)
            // Shoulder seams
            drawLine(seamColor, Offset(w * (1f - hemInset), h * 0.36f), Offset(w * (1f - shoulderInset), h * 0.17f), strokeWidth = strokeW * 0.6f)
            drawLine(seamColor, Offset(w * hemInset, h * 0.36f), Offset(w * shoulderInset, h * 0.17f), strokeWidth = strokeW * 0.6f)
            // Subtle chest contour highlight
            drawLine(highlight, Offset(w * 0.32f, h * 0.24f), Offset(w * 0.32f, h * 0.78f), strokeWidth = strokeW)
        }

        GarmentType.HOODIE -> {
            val bodyInset = 0.23f - fitWidthBoost
            val bodyPath = Path().apply {
                moveTo(w * 0.34f, h * 0.19f)
                // Hood arch
                cubicTo(w * 0.33f, h * 0.05f, w * 0.67f, h * 0.05f, w * 0.66f, h * 0.19f)
                // Right shoulder & long sleeve
                lineTo(w * (1f - bodyInset), h * 0.23f)
                lineTo(w * (0.95f), h * 0.64f)
                lineTo(w * (0.85f), h * 0.67f)
                lineTo(w * (1f - bodyInset), h * 0.40f)
                // Right torso & ribbed waistband
                lineTo(w * (1f - bodyInset), h * 0.89f)
                lineTo(w * bodyInset, h * 0.89f)
                lineTo(w * bodyInset, h * 0.40f)
                // Left sleeve
                lineTo(w * 0.15f, h * 0.67f)
                lineTo(w * 0.05f, h * 0.64f)
                lineTo(w * bodyInset, h * 0.23f)
                close()
            }
            drawPath(bodyPath, brush = fabricBrush)
            drawPath(bodyPath, color = outlineColor, style = Stroke(strokeW, join = StrokeJoin.Round))

            if (side == GarmentSide.FRONT) {
                // Hood opening shadow
                val hoodOpening = Path().apply {
                    moveTo(w * 0.38f, h * 0.20f)
                    cubicTo(w * 0.40f, h * 0.09f, w * 0.60f, h * 0.09f, w * 0.62f, h * 0.20f)
                    quadraticTo(w * 0.50f, h * 0.25f, w * 0.38f, h * 0.20f)
                    close()
                }
                drawPath(hoodOpening, color = shadow)
                drawPath(hoodOpening, color = seamColor, style = Stroke(strokeW * 0.8f))

                // Drawstrings
                val cordColor = if (isDark) Color(0xFFE5E0D5) else Color(0xFF282A33)
                drawLine(cordColor, Offset(w * 0.46f, h * 0.23f), Offset(w * 0.455f, h * 0.34f), strokeWidth = if (isThumbnail) 1.2.dp.toPx() else 2.5.dp.toPx(), cap = StrokeCap.Round)
                drawLine(cordColor, Offset(w * 0.54f, h * 0.23f), Offset(w * 0.545f, h * 0.34f), strokeWidth = if (isThumbnail) 1.2.dp.toPx() else 2.5.dp.toPx(), cap = StrokeCap.Round)

                // Kangaroo pocket
                val pocketPath = Path().apply {
                    moveTo(w * 0.36f, h * 0.62f)
                    lineTo(w * 0.64f, h * 0.62f)
                    lineTo(w * 0.69f, h * 0.72f)
                    lineTo(w * 0.69f, h * 0.82f)
                    lineTo(w * 0.31f, h * 0.82f)
                    lineTo(w * 0.31f, h * 0.72f)
                    close()
                }
                drawPath(pocketPath, color = seamColor, style = seamStroke)
            } else {
                // Back hood drape seam
                val backHood = Path().apply {
                    moveTo(w * 0.34f, h * 0.19f)
                    quadraticTo(w * 0.50f, h * 0.27f, w * 0.66f, h * 0.19f)
                }
                drawPath(backHood, color = seamColor, style = Stroke(strokeW))
            }

            // Ribbed waistband & cuffs
            drawLine(seamColor, Offset(w * bodyInset, h * 0.82f), Offset(w * (1f - bodyInset), h * 0.82f), strokeWidth = strokeW)
            drawLine(seamColor, Offset(w * 0.06f, h * 0.61f), Offset(w * 0.155f, h * 0.635f), strokeWidth = strokeW)
            drawLine(seamColor, Offset(w * 0.94f, h * 0.61f), Offset(w * 0.845f, h * 0.635f), strokeWidth = strokeW)
        }

        GarmentType.SWEATPANTS -> {
            val waistInset = 0.24f - (fitWidthBoost * 0.4f)
            val pantsPath = Path().apply {
                moveTo(w * waistInset, h * 0.12f)
                lineTo(w * (1f - waistInset), h * 0.12f)
                // Right outer leg
                quadraticTo(w * (0.83f + fitWidthBoost * 0.5f), h * 0.34f, w * 0.76f, h * 0.89f)
                lineTo(w * 0.59f, h * 0.89f)
                // Right inner seam up to crotch
                lineTo(w * 0.50f, h * 0.43f)
                // Left inner seam down
                lineTo(w * 0.41f, h * 0.89f)
                lineTo(w * 0.24f, h * 0.89f)
                // Left outer leg
                quadraticTo(w * (0.17f - fitWidthBoost * 0.5f), h * 0.34f, w * waistInset, h * 0.12f)
                close()
            }
            drawPath(pantsPath, brush = fabricBrush)
            drawPath(pantsPath, color = outlineColor, style = Stroke(strokeW, join = StrokeJoin.Round))

            // Elasticated waistband
            drawLine(seamColor, Offset(w * waistInset, h * 0.185f), Offset(w * (1f - waistInset), h * 0.185f), strokeWidth = strokeW)

            if (side == GarmentSide.FRONT) {
                // Drawstrings
                val cordColor = if (isDark) Color(0xFFE5E0D5) else Color(0xFF282A33)
                drawLine(cordColor, Offset(w * 0.48f, h * 0.15f), Offset(w * 0.465f, h * 0.27f), strokeWidth = if (isThumbnail) 1.2.dp.toPx() else 2.5.dp.toPx(), cap = StrokeCap.Round)
                drawLine(cordColor, Offset(w * 0.52f, h * 0.15f), Offset(w * 0.535f, h * 0.27f), strokeWidth = if (isThumbnail) 1.2.dp.toPx() else 2.5.dp.toPx(), cap = StrokeCap.Round)
                // Side pocket seams
                drawLine(seamColor, Offset(w * (waistInset + 0.02f), h * 0.19f), Offset(w * 0.22f, h * 0.34f), strokeWidth = strokeW)
                drawLine(seamColor, Offset(w * (1f - waistInset - 0.02f), h * 0.19f), Offset(w * 0.78f, h * 0.34f), strokeWidth = strokeW)
                // Center rise seam
                drawLine(seamColor, Offset(w * 0.50f, h * 0.19f), Offset(w * 0.50f, h * 0.43f), strokeWidth = strokeW * 0.8f)
            } else {
                // Back welt pocket
                drawRoundRect(
                    color = seamColor,
                    topLeft = Offset(w * 0.56f, h * 0.23f),
                    size = Size(w * 0.13f, h * 0.045f),
                    cornerRadius = CornerRadius(3f),
                    style = Stroke(strokeW * 0.9f)
                )
            }

            // Ankle cuffs
            drawLine(seamColor, Offset(w * 0.24f, h * 0.84f), Offset(w * 0.415f, h * 0.84f), strokeWidth = strokeW)
            drawLine(seamColor, Offset(w * 0.585f, h * 0.84f), Offset(w * 0.76f, h * 0.84f), strokeWidth = strokeW)
        }
    }
}

fun DrawScope.drawGraphicEmblem(emblem: GraphicEmblemId, color: Color) {
    val w = size.width
    val h = size.height
    val cx = w / 2f
    val cy = h / 2f
    val strokeW = (w * 0.055f).coerceAtLeast(1.8f)

    when (emblem) {
        GraphicEmblemId.CROWN -> {
            val crown = Path().apply {
                moveTo(w * 0.14f, h * 0.72f)
                lineTo(w * 0.10f, h * 0.30f)
                lineTo(w * 0.34f, h * 0.50f)
                lineTo(w * 0.50f, h * 0.20f)
                lineTo(w * 0.66f, h * 0.50f)
                lineTo(w * 0.90f, h * 0.30f)
                lineTo(w * 0.86f, h * 0.72f)
                close()
            }
            drawPath(crown, color = color)
            drawRoundRect(
                color = color,
                topLeft = Offset(w * 0.14f, h * 0.76f),
                size = Size(w * 0.72f, h * 0.09f),
                cornerRadius = CornerRadius(strokeW)
            )
        }

        GraphicEmblemId.LAUREL -> {
            val radius = w * 0.38f
            drawArc(
                color = color,
                startAngle = 120f,
                sweepAngle = 120f,
                useCenter = false,
                topLeft = Offset(cx - radius, cy - radius),
                size = Size(radius * 2f, radius * 2f),
                style = Stroke(strokeW, cap = StrokeCap.Round)
            )
            drawArc(
                color = color,
                startAngle = 300f,
                sweepAngle = 120f,
                useCenter = false,
                topLeft = Offset(cx - radius, cy - radius),
                size = Size(radius * 2f, radius * 2f),
                style = Stroke(strokeW, cap = StrokeCap.Round)
            )
            val miniCrown = Path().apply {
                moveTo(w * 0.32f, h * 0.58f)
                lineTo(w * 0.30f, h * 0.38f)
                lineTo(w * 0.42f, h * 0.48f)
                lineTo(w * 0.50f, h * 0.32f)
                lineTo(w * 0.58f, h * 0.48f)
                lineTo(w * 0.70f, h * 0.38f)
                lineTo(w * 0.68f, h * 0.58f)
                close()
            }
            drawPath(miniCrown, color = color)
        }

        GraphicEmblemId.STARBURST -> {
            val points = 8
            val outerR = w * 0.44f
            val innerR = w * 0.15f
            val path = Path()
            for (i in 0 until points * 2) {
                val r = if (i % 2 == 0) outerR else innerR
                val angle = (i * PI / points) - PI / 2
                val px = cx + (r * cos(angle)).toFloat()
                val py = cy + (r * sin(angle)).toFloat()
                if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            path.close()
            drawPath(path, color = color)
        }

        GraphicEmblemId.MONOGRAM_CC -> {
            val r = w * 0.27f
            drawArc(
                color = color,
                startAngle = 45f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = Offset(cx - r * 1.15f, cy - r),
                size = Size(r * 2f, r * 2f),
                style = Stroke(strokeW * 1.4f, cap = StrokeCap.Round)
            )
            drawArc(
                color = color,
                startAngle = 45f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = Offset(cx - r * 0.25f, cy - r),
                size = Size(r * 2f, r * 2f),
                style = Stroke(strokeW * 1.4f, cap = StrokeCap.Round)
            )
        }

        GraphicEmblemId.GLOBE -> {
            val r = w * 0.38f
            drawCircle(color, radius = r, center = Offset(cx, cy), style = Stroke(strokeW))
            drawOval(
                color = color,
                topLeft = Offset(cx - r * 0.48f, cy - r),
                size = Size(r * 0.96f, r * 2f),
                style = Stroke(strokeW * 0.8f)
            )
            drawLine(color, Offset(cx - r, cy), Offset(cx + r, cy), strokeWidth = strokeW * 0.8f)
            drawLine(color, Offset(cx - r * 0.86f, cy - r * 0.48f), Offset(cx + r * 0.86f, cy - r * 0.48f), strokeWidth = strokeW * 0.7f)
            drawLine(color, Offset(cx - r * 0.86f, cy + r * 0.48f), Offset(cx + r * 0.86f, cy + r * 0.48f), strokeWidth = strokeW * 0.7f)
        }

        GraphicEmblemId.BOLT -> {
            val bolt = Path().apply {
                moveTo(w * 0.56f, h * 0.10f)
                lineTo(w * 0.24f, h * 0.54f)
                lineTo(w * 0.48f, h * 0.54f)
                lineTo(w * 0.40f, h * 0.90f)
                lineTo(w * 0.76f, h * 0.44f)
                lineTo(w * 0.52f, h * 0.44f)
                close()
            }
            drawPath(bolt, color = color)
        }

        GraphicEmblemId.FLAME -> {
            val shield = Path().apply {
                moveTo(w * 0.20f, h * 0.16f)
                lineTo(w * 0.80f, h * 0.16f)
                lineTo(w * 0.80f, h * 0.56f)
                quadraticTo(w * 0.80f, h * 0.80f, cx, h * 0.90f)
                quadraticTo(w * 0.20f, h * 0.80f, w * 0.20f, h * 0.56f)
                close()
            }
            drawPath(shield, color = color, style = Stroke(strokeW, join = StrokeJoin.Round))
            drawLine(color, Offset(w * 0.30f, h * 0.38f), Offset(w * 0.70f, h * 0.38f), strokeWidth = strokeW)
            drawLine(color, Offset(cx, h * 0.24f), Offset(cx, h * 0.78f), strokeWidth = strokeW)
        }

        GraphicEmblemId.BARCODE -> {
            val bars = listOf(0.08f, 0.04f, 0.11f, 0.03f, 0.07f, 0.04f, 0.10f, 0.05f)
            var xCursor = w * 0.14f
            bars.forEach { widthFrac ->
                val barW = w * widthFrac
                drawRect(
                    color = color,
                    topLeft = Offset(xCursor, h * 0.24f),
                    size = Size(barW, h * 0.52f)
                )
                xCursor += barW + w * 0.025f
            }
        }

        GraphicEmblemId.CHECKER -> {
            val cols = 4
            val rows = 3
            val cellW = (w * 0.76f) / cols
            val cellH = (h * 0.54f) / rows
            val startX = w * 0.12f
            val startY = h * 0.23f
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    if ((r + c) % 2 == 0) {
                        drawRect(
                            color = color,
                            topLeft = Offset(startX + c * cellW, startY + r * cellH),
                            size = Size(cellW, cellH)
                        )
                    }
                }
            }
            drawRect(
                color = color,
                topLeft = Offset(startX, startY),
                size = Size(w * 0.76f, h * 0.54f),
                style = Stroke(strokeW * 0.7f)
            )
        }

        GraphicEmblemId.WING -> {
            val wing = Path().apply {
                moveTo(w * 0.12f, h * 0.32f)
                lineTo(w * 0.88f, h * 0.24f)
                lineTo(w * 0.72f, h * 0.44f)
                lineTo(w * 0.84f, h * 0.44f)
                lineTo(w * 0.62f, h * 0.60f)
                lineTo(w * 0.74f, h * 0.60f)
                lineTo(w * 0.34f, h * 0.76f)
                quadraticTo(w * 0.20f, h * 0.58f, w * 0.12f, h * 0.32f)
                close()
            }
            drawPath(wing, color = color)
        }

        GraphicEmblemId.DIAMOND -> {
            val gem = Path().apply {
                moveTo(w * 0.28f, h * 0.22f)
                lineTo(w * 0.72f, h * 0.22f)
                lineTo(w * 0.88f, h * 0.42f)
                lineTo(cx, h * 0.84f)
                lineTo(w * 0.12f, h * 0.42f)
                close()
            }
            drawPath(gem, color = color, style = Stroke(strokeW, join = StrokeJoin.Round))
            drawLine(color, Offset(w * 0.12f, h * 0.42f), Offset(w * 0.88f, h * 0.42f), strokeWidth = strokeW * 0.8f)
            drawLine(color, Offset(w * 0.28f, h * 0.22f), Offset(cx, h * 0.84f), strokeWidth = strokeW * 0.6f)
            drawLine(color, Offset(w * 0.72f, h * 0.22f), Offset(cx, h * 0.84f), strokeWidth = strokeW * 0.6f)
        }

        GraphicEmblemId.COMPASS -> {
            val star = Path().apply {
                moveTo(cx, h * 0.10f)
                lineTo(w * 0.59f, h * 0.41f)
                lineTo(w * 0.90f, cy)
                lineTo(w * 0.59f, h * 0.59f)
                lineTo(cx, h * 0.90f)
                lineTo(w * 0.41f, h * 0.59f)
                lineTo(w * 0.10f, cy)
                lineTo(w * 0.41f, h * 0.41f)
                close()
            }
            drawPath(star, color = color)
            drawCircle(color, radius = w * 0.22f, center = Offset(cx, cy), style = Stroke(strokeW * 0.75f))
        }
    }
}

private fun lerpColor(start: Color, stop: Color, fraction: Float): Color {
    val t = fraction.coerceIn(0f, 1f)
    return Color(
        red = start.red + (stop.red - start.red) * t,
        green = start.green + (stop.green - start.green) * t,
        blue = start.blue + (stop.blue - start.blue) * t,
        alpha = start.alpha + (stop.alpha - start.alpha) * t
    )
}
