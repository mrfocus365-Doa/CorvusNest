package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ApparelDesign
import com.example.model.DecalBadgeStyle
import com.example.model.DecalFontStyle
import com.example.model.FabricColorway
import com.example.model.GarmentFit
import com.example.model.GarmentSide
import com.example.model.GarmentSizeTag
import com.example.model.GarmentType
import com.example.model.GraphicEmblemId
import com.example.model.LayerImageCodec
import com.example.ui.EditorSessionState
import com.example.ui.EditorToolTab
import com.example.ui.StudioViewModel
import com.example.ui.canvas.GarmentThumbnailPreview
import com.example.ui.canvas.InteractiveGarmentStage
import com.example.ui.preview3d.Garment3DPreviewDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun EditorScreen(
    session: EditorSessionState,
    defaultCreatorName: String,
    viewModel: StudioViewModel,
    snackbarHostState: SnackbarHostState,
    onRequestExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showRenameDialog by remember { mutableStateOf(false) }
    var showExitPrompt by remember { mutableStateOf(false) }
    var showTechPack by remember { mutableStateOf(false) }
    var show3DPreview by remember { mutableStateOf(false) }
    var showPublishDialog by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val base64 = withContext(Dispatchers.IO) {
                    LayerImageCodec.encodeUriToBase64(context, uri)
                }
                if (base64 != null) {
                    viewModel.addUploadedImageLayer(base64)
                } else {
                    viewModel.notifyMessage("Unable to process selected image")
                }
            }
        }
    }

    val handleBack: () -> Unit = {
        if (session.hasUnsavedChanges) {
            showExitPrompt = true
        } else {
            onRequestExit()
        }
    }

    BackHandler(onBack = handleBack)

    val design = session.design
    val selectedLayer = remember(design.layers, session.selectedLayerId) {
        design.layers.firstOrNull { it.layerId == session.selectedLayerId }
    }
    val layersOnSide = remember(design.layers, session.activeSide) {
        design.layers.filter { it.side == session.activeSide.name }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            EditorTopBar(
                title = design.title,
                canUndo = session.undoStack.isNotEmpty(),
                isSaving = session.isSaving,
                onBack = handleBack,
                onRenameClick = { showRenameDialog = true },
                onUndo = viewModel::undo,
                onSave = { viewModel.saveCurrentDesign(exitAfterSave = false) }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Front / Back switcher, 3D Preview, Tech Pack & Publish bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                ) {
                    Row(modifier = Modifier.padding(3.dp)) {
                        GarmentSide.entries.forEach { side ->
                            val active = session.activeSide == side
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(
                                        if (active) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.surfaceVariant
                                    )
                                    .clickable { viewModel.switchGarmentSide(side) }
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                                    .testTag("side_${side.name.lowercase()}_tab")
                            ) {
                                Text(
                                    text = side.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { show3DPreview = true }
                            .testTag("open_3d_preview_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ViewInAr,
                                contentDescription = stringResource(R.string.action_preview_3d),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "3D",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showPublishDialog = true }
                            .testTag("editor_publish_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Public,
                                contentDescription = stringResource(R.string.action_publish),
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Publish",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    IconButton(
                        onClick = { showTechPack = true },
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("tech_pack_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = stringResource(R.string.action_tech_pack),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Interactive Garment Drag-and-Drop Stage
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                InteractiveGarmentStage(
                    design = design,
                    activeSide = session.activeSide,
                    selectedLayerId = session.selectedLayerId,
                    onSelectLayer = viewModel::selectLayer,
                    onGestureStart = viewModel::recordGestureSnapshot,
                    onMoveSelectedLayer = viewModel::moveSelectedLayer,
                    onTransformSelectedLayer = viewModel::transformSelectedLayer,
                    onDeleteSelectedLayer = viewModel::deleteSelectedLayer
                )

                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.84f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp)
                ) {
                    val hudText = if (selectedLayer != null) {
                        "X:${(selectedLayer.x * 100).toInt()}% Y:${(selectedLayer.y * 100).toInt()}% • ${(selectedLayer.scale * 100).toInt()}%"
                    } else {
                        "${design.resolvedGarmentType().label} • ${layersOnSide.size} ${session.activeSide.label.lowercase()} layers"
                    }
                    Text(
                        text = hudText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    )
                }
            }

            // Bottom Studio Tool Dock
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp,
                shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outline,
                        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.navigationBars)
                ) {
                    TabRow(
                        selectedTabIndex = session.activeTab.ordinal,
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.primary
                    ) {
                        EditorToolTab.entries.forEach { tab ->
                            val icon = when (tab) {
                                EditorToolTab.GARMENT -> Icons.Rounded.Checkroom
                                EditorToolTab.GRAPHICS -> Icons.Rounded.AutoAwesome
                                EditorToolTab.TEXT -> Icons.Rounded.TextFields
                                EditorToolTab.ADJUST -> Icons.Rounded.Layers
                            }
                            val title = when (tab) {
                                EditorToolTab.GARMENT -> stringResource(R.string.tab_garment)
                                EditorToolTab.GRAPHICS -> stringResource(R.string.tab_graphics)
                                EditorToolTab.TEXT -> stringResource(R.string.tab_text)
                                EditorToolTab.ADJUST -> stringResource(R.string.tab_adjust)
                            }
                            Tab(
                                selected = session.activeTab == tab,
                                onClick = { viewModel.selectTab(tab) },
                                text = {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1
                                    )
                                },
                                icon = {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = title,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                modifier = Modifier.testTag("editor_tab_${tab.name.lowercase()}")
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(215.dp)
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        when (session.activeTab) {
                            EditorToolTab.GARMENT -> GarmentToolPanel(
                                design = design,
                                onSelectGarmentType = { type: GarmentType -> viewModel.setGarmentType(type) },
                                onSelectFit = { fit: GarmentFit -> viewModel.setGarmentFit(fit) },
                                onSelectSize = { sz: GarmentSizeTag -> viewModel.setGarmentSize(sz) },
                                onSelectColorway = { cw: FabricColorway -> viewModel.setFabricColorway(cw) }
                            )

                            EditorToolTab.GRAPHICS -> GraphicsToolPanel(
                                selectedLayer = selectedLayer,
                                onAddGraphic = { emblem: GraphicEmblemId, ink: String ->
                                    viewModel.addGraphicLayer(emblem, ink)
                                },
                                onAddUploadedImage = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                onChangeInkColor = { inkHex ->
                                    viewModel.updateSelectedLayer { it.copy(colorHex = inkHex) }
                                }
                            )

                            EditorToolTab.TEXT -> TextToolPanel(
                                selectedLayer = selectedLayer,
                                onAddTextLayer = { txt: String, font: DecalFontStyle, badge: DecalBadgeStyle, ink: String ->
                                    viewModel.addTextLayer(txt, font, badge, ink)
                                },
                                onUpdateTextLayer = { txt: String, font: DecalFontStyle, badge: DecalBadgeStyle, ink: String ->
                                    viewModel.updateSelectedLayer(recordUndo = false) { layer ->
                                        layer.copy(
                                            text = txt,
                                            fontStyle = font.name,
                                            badgeStyle = badge.name,
                                            colorHex = ink
                                        )
                                    }
                                }
                            )

                            EditorToolTab.ADJUST -> AdjustToolPanel(
                                layersOnSide = layersOnSide,
                                selectedLayer = selectedLayer,
                                activeSide = session.activeSide,
                                onSelectLayer = viewModel::selectLayer,
                                onUpdateScale = { value ->
                                    viewModel.updateSelectedLayer(recordUndo = false) {
                                        it.copy(scale = value.toDouble())
                                    }
                                },
                                onUpdateRotation = { value ->
                                    viewModel.updateSelectedLayer(recordUndo = false) {
                                        it.copy(rotation = value.toDouble())
                                    }
                                },
                                onUpdateOpacity = { value ->
                                    viewModel.updateSelectedLayer(recordUndo = false) {
                                        it.copy(opacity = value.toDouble())
                                    }
                                },
                                onCenterHorizontal = viewModel::centerSelectedHorizontally,
                                onBringForward = viewModel::bringSelectedForward,
                                onSendBackward = viewModel::sendSelectedBackward,
                                onDuplicate = viewModel::duplicateSelectedLayer,
                                onDelete = viewModel::deleteSelectedLayer
                            )
                        }
                    }
                }
            }
        }
    }

    if (showRenameDialog) {
        var draftTitle by remember(design.title) { mutableStateOf(design.title) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Name This Piece") },
            text = {
                OutlinedTextField(
                    value = draftTitle,
                    onValueChange = { draftTitle = it.take(60) },
                    label = { Text("Design Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateTitle(draftTitle.ifBlank { "Untitled Drop" })
                        showRenameDialog = false
                    }
                ) {
                    Text(stringResource(R.string.action_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showExitPrompt) {
        AlertDialog(
            onDismissRequest = { showExitPrompt = false },
            title = { Text(stringResource(R.string.discard_changes_title)) },
            text = { Text(stringResource(R.string.discard_changes_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        showExitPrompt = false
                        viewModel.saveCurrentDesign(exitAfterSave = true)
                    }
                ) {
                    Text(stringResource(R.string.save_and_exit))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showExitPrompt = false
                        onRequestExit()
                    }
                ) {
                    Text(stringResource(R.string.discard_and_exit), color = MaterialTheme.colorScheme.error)
                }
            }
        )
    }

    if (showTechPack) {
        TechPackDialog(
            design = design,
            onDismiss = { showTechPack = false }
        )
    }

    if (show3DPreview) {
        Garment3DPreviewDialog(
            design = design,
            onDismiss = { show3DPreview = false }
        )
    }

    if (showPublishDialog) {
        PublishTemplateDialog(
            design = design,
            defaultCreatorName = defaultCreatorName,
            isPublishing = session.isPublishing,
            onDismiss = { showPublishDialog = false },
            onPublish = { creator, desc, cat ->
                viewModel.publishToMarketplace(design, creator, desc, cat)
                showPublishDialog = false
            }
        )
    }
}

@Composable
private fun EditorTopBar(
    title: String,
    canUndo: Boolean,
    isSaving: Boolean,
    onBack: () -> Unit,
    onRenameClick: () -> Unit,
    onUndo: () -> Unit,
    onSave: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .size(48.dp)
                .testTag("editor_back_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.action_back),
                tint = MaterialTheme.colorScheme.onBackground
            )
        }

        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onRenameClick)
                .testTag("rename_design_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "Rename design",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        IconButton(
            onClick = onUndo,
            enabled = canUndo,
            modifier = Modifier
                .size(48.dp)
                .testTag("editor_undo_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.Undo,
                contentDescription = stringResource(R.string.action_undo),
                tint = if (canUndo) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
            )
        }

        Button(
            onClick = onSave,
            enabled = !isSaving,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            modifier = Modifier
                .height(44.dp)
                .testTag("save_design_button")
        ) {
            if (isSaving) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.CloudUpload,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.action_save),
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun TechPackDialog(
    design: ApparelDesign,
    onDismiss: () -> Unit
) {
    val garmentType = design.resolvedGarmentType()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(design.title, style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "ATELIER TECH PACK SPEC",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    listOf(GarmentSide.FRONT, GarmentSide.BACK).forEach { side ->
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.background)
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                                .padding(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            GarmentThumbnailPreview(
                                design = design,
                                side = side,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(110.dp)
                            )
                            Text(
                                text = side.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                TechPackSpecRow("Silhouette", garmentType.label)
                TechPackSpecRow("Fabric", garmentType.fabricSpec)
                TechPackSpecRow("Cut & Size", "${design.resolvedFit().label} • Tag ${design.sizeTag}")
                TechPackSpecRow("Colorway", "${design.garmentColorName} (${design.garmentColorHex})")
                TechPackSpecRow("Artwork Layers", "${design.layers.size} placed")
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

@Composable
private fun TechPackSpecRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
