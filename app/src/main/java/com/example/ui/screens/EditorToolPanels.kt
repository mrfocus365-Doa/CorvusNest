package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AlignHorizontalCenter
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.ApparelDesign
import com.example.model.DecalBadgeStyle
import com.example.model.DecalFontStyle
import com.example.model.DesignLayerData
import com.example.model.FabricColorway
import com.example.model.GarmentFit
import com.example.model.GarmentSide
import com.example.model.GarmentSizeTag
import com.example.model.GarmentType
import com.example.model.GraphicEmblemId
import com.example.model.LayerKind
import com.example.model.StudioPalettes
import com.example.model.parseHexColor
import com.example.model.safeEnumValueOf
import com.example.ui.canvas.drawGraphicEmblem

@Composable
fun GarmentToolPanel(
    design: ApparelDesign,
    onSelectGarmentType: (GarmentType) -> Unit,
    onSelectFit: (GarmentFit) -> Unit,
    onSelectSize: (GarmentSizeTag) -> Unit,
    onSelectColorway: (FabricColorway) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GarmentType.entries.forEach { type ->
                val selected = design.resolvedGarmentType() == type
                FilterChip(
                    selected = selected,
                    onClick = { onSelectGarmentType(type) },
                    label = {
                        Text(
                            when (type) {
                                GarmentType.TEE -> "T-Shirt"
                                GarmentType.HOODIE -> "Hoodie"
                                GarmentType.SWEATPANTS -> "Sweatpants"
                            }
                        )
                    },
                    modifier = Modifier.weight(1f),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.primary
                    )
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "FABRIC COLORWAY — ${design.garmentColorName.uppercase()}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StudioPalettes.fabricColorways.forEach { colorway ->
                    val isSelected = colorway.hex.equals(design.garmentColorHex, ignoreCase = true)
                    val color = parseHexColor(colorway.hex)
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(color)
                            .border(
                                width = if (isSelected) 2.5.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                shape = CircleShape
                            )
                            .clickable { onSelectColorway(colorway) },
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = colorway.name,
                                tint = if (color.luminance() > 0.55f) Color.Black else Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "FIT",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GarmentFit.entries.forEach { fit ->
                        FilterChip(
                            selected = design.resolvedFit() == fit,
                            onClick = { onSelectFit(fit) },
                            label = { Text(fit.label.substringBefore(" ")) }
                        )
                    }
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "TAG SIZE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GarmentSizeTag.entries.forEach { sz ->
                        FilterChip(
                            selected = design.resolvedSizeTag() == sz,
                            onClick = { onSelectSize(sz) },
                            label = { Text(sz.label) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun GraphicsToolPanel(
    selectedLayer: DesignLayerData?,
    onAddGraphic: (GraphicEmblemId, String) -> Unit,
    onAddUploadedImage: () -> Unit,
    onChangeInkColor: (String) -> Unit
) {
    var activeInkHex by remember(selectedLayer?.colorHex) {
        mutableStateOf(selectedLayer?.colorHex ?: "#E2B74B")
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onAddUploadedImage,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .testTag("upload_image_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("Upload Image from Photos")
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = if (selectedLayer != null) "PRINT INK COLOR (APPLIES TO SELECTED)" else "DEFAULT PRINT INK",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StudioPalettes.printInks.forEach { ink ->
                    val isSelected = ink.hex.equals(activeInkHex, ignoreCase = true)
                    val color = parseHexColor(ink.hex)
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(color)
                            .border(
                                width = if (isSelected) 2.5.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                shape = CircleShape
                            )
                            .clickable {
                                activeInkHex = ink.hex
                                if (selectedLayer != null) onChangeInkColor(ink.hex)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = ink.name,
                                tint = if (color.luminance() > 0.55f) Color.Black else Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "TAP AN EMBLEM TO DROP ONTO GARMENT",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GraphicEmblemId.entries.forEach { emblem ->
                    val inkColor = parseHexColor(activeInkHex)
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .size(width = 84.dp, height = 88.dp)
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onAddGraphic(emblem, activeInkHex) }
                            .testTag("add_emblem_${emblem.name.lowercase()}")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Canvas(modifier = Modifier.size(44.dp)) {
                                drawGraphicEmblem(emblem, inkColor)
                            }
                            Text(
                                text = emblem.label.substringAfter(" "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TextToolPanel(
    selectedLayer: DesignLayerData?,
    onAddTextLayer: (String, DecalFontStyle, DecalBadgeStyle, String) -> Unit,
    onUpdateTextLayer: (String, DecalFontStyle, DecalBadgeStyle, String) -> Unit
) {
    val isEditingText = selectedLayer?.kind == LayerKind.TEXT.name
    var textInput by remember(selectedLayer?.layerId) {
        mutableStateOf(if (isEditingText) selectedLayer?.text.orEmpty() else "CROWN CULTURE")
    }
    var fontStyle by remember(selectedLayer?.layerId) {
        mutableStateOf(
            if (isEditingText) safeEnumValueOf(selectedLayer?.fontStyle.orEmpty(), DecalFontStyle.DISPLAY)
            else DecalFontStyle.DISPLAY
        )
    }
    var badgeStyle by remember(selectedLayer?.layerId) {
        mutableStateOf(
            if (isEditingText) safeEnumValueOf(selectedLayer?.badgeStyle.orEmpty(), DecalBadgeStyle.NONE)
            else DecalBadgeStyle.NONE
        )
    }
    var inkHex by remember(selectedLayer?.layerId) {
        mutableStateOf(if (isEditingText) selectedLayer?.colorHex ?: "#F6F3EC" else "#F6F3EC")
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = textInput,
                onValueChange = {
                    val trimmed = it.take(40)
                    textInput = trimmed
                    if (isEditingText) {
                        onUpdateTextLayer(trimmed.ifBlank { "CROWN" }, fontStyle, badgeStyle, inkHex)
                    }
                },
                label = { Text(if (isEditingText) "Edit Selected Text" else "New Print Copy") },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("text_decal_input")
            )
            Button(
                onClick = {
                    onAddTextLayer(
                        textInput.ifBlank { "CROWN CULTURE" },
                        fontStyle,
                        badgeStyle,
                        inkHex
                    )
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .height(54.dp)
                    .testTag("add_text_layer_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add")
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DecalFontStyle.entries.forEach { style ->
                FilterChip(
                    selected = fontStyle == style,
                    onClick = {
                        fontStyle = style
                        if (isEditingText) {
                            onUpdateTextLayer(textInput.ifBlank { "CROWN" }, style, badgeStyle, inkHex)
                        }
                    },
                    label = { Text(style.label) }
                )
            }
            DecalBadgeStyle.entries.forEach { badge ->
                FilterChip(
                    selected = badgeStyle == badge,
                    onClick = {
                        badgeStyle = badge
                        if (isEditingText) {
                            onUpdateTextLayer(textInput.ifBlank { "CROWN" }, fontStyle, badge, inkHex)
                        }
                    },
                    label = { Text(badge.label) }
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StudioPalettes.printInks.forEach { ink ->
                val isSelected = ink.hex.equals(inkHex, ignoreCase = true)
                val color = parseHexColor(ink.hex)
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(color)
                        .border(
                            width = if (isSelected) 2.5.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            shape = CircleShape
                        )
                        .clickable {
                            inkHex = ink.hex
                            if (isEditingText) {
                                onUpdateTextLayer(textInput.ifBlank { "CROWN" }, fontStyle, badgeStyle, ink.hex)
                            }
                        }
                )
            }
        }
    }
}

@Composable
fun AdjustToolPanel(
    layersOnSide: List<DesignLayerData>,
    selectedLayer: DesignLayerData?,
    activeSide: GarmentSide,
    onSelectLayer: (String) -> Unit,
    onUpdateScale: (Float) -> Unit,
    onUpdateRotation: (Float) -> Unit,
    onUpdateOpacity: (Float) -> Unit,
    onCenterHorizontal: () -> Unit,
    onBringForward: () -> Unit,
    onSendBackward: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (layersOnSide.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                layersOnSide.reversed().forEach { layer ->
                    val label = when (layer.kind) {
                        LayerKind.GRAPHIC.name -> safeEnumValueOf(layer.graphicId, GraphicEmblemId.CROWN).label
                        LayerKind.IMAGE.name -> "Uploaded Photo"
                        else -> layer.text.ifBlank { "Text" }
                    }
                    FilterChip(
                        selected = layer.layerId == selectedLayer?.layerId,
                        onClick = { onSelectLayer(layer.layerId) },
                        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }
            }
        }

        if (selectedLayer == null) {
            Text(
                text = "Tap any graphic or text layer on the ${activeSide.label.lowercase()} canvas to scale, rotate, or reorder.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Scale ${(selectedLayer.scale * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = selectedLayer.scale.toFloat().coerceIn(0.35f, 2.4f),
                    onValueChange = onUpdateScale,
                    valueRange = 0.35f..2.4f,
                    colors = SliderDefaults.colors(thumbColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier.width(190.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Angle ${selectedLayer.rotation.toInt()}°", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = selectedLayer.rotation.toFloat().coerceIn(-180f, 180f),
                    onValueChange = onUpdateRotation,
                    valueRange = -180f..180f,
                    colors = SliderDefaults.colors(thumbColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier.width(190.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Opacity ${(selectedLayer.opacity * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = selectedLayer.opacity.toFloat().coerceIn(0.2f, 1.0f),
                    onValueChange = onUpdateOpacity,
                    valueRange = 0.2f..1.0f,
                    colors = SliderDefaults.colors(thumbColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier.width(190.dp)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(onClick = onCenterHorizontal, modifier = Modifier.height(44.dp)) {
                    Icon(Icons.Rounded.AlignHorizontalCenter, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Center")
                }
                OutlinedButton(onClick = onBringForward, modifier = Modifier.height(44.dp)) {
                    Icon(Icons.Rounded.ArrowUpward, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Forward")
                }
                OutlinedButton(onClick = onSendBackward, modifier = Modifier.height(44.dp)) {
                    Icon(Icons.Rounded.ArrowDownward, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Back")
                }
                OutlinedButton(onClick = onDuplicate, modifier = Modifier.height(44.dp)) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Clone")
                }
                OutlinedButton(onClick = onDelete, modifier = Modifier.height(44.dp)) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Remove", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}
