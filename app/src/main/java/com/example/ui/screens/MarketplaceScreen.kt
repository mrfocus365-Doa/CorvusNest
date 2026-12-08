package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DesignServices
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ApparelDesign
import com.example.model.GarmentSide
import com.example.model.GarmentType
import com.example.model.MarketplaceCategory
import com.example.model.MarketplaceTemplate
import com.example.model.SavedTemplate
import com.example.model.parseHexColor
import com.example.ui.UiState
import com.example.ui.canvas.GarmentThumbnailPreview
import com.example.ui.preview3d.Garment3DPreviewDialog

@Composable
fun MarketplaceScreen(
    currentUserId: String,
    marketplaceState: UiState<List<MarketplaceTemplate>>,
    savedTemplatesState: UiState<List<SavedTemplate>>,
    onSaveTemplate: (MarketplaceTemplate) -> Unit,
    onUnsaveTemplate: (String) -> Unit,
    onUseMarketplaceTemplate: (MarketplaceTemplate) -> Unit,
    onUseSavedTemplate: (SavedTemplate) -> Unit,
    onDeletePublishedTemplate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeSegment by remember { mutableIntStateOf(0) } // 0=Discover, 1=Saved, 2=My Published
    var searchQuery by remember { mutableStateOf("") }
    var garmentFilter by remember { mutableStateOf<GarmentType?>(null) }
    var categoryFilter by remember { mutableStateOf<MarketplaceCategory?>(null) }
    var preview3DDesign by remember { mutableStateOf<ApparelDesign?>(null) }
    var pendingDeleteTemplate by remember { mutableStateOf<MarketplaceTemplate?>(null) }

    val savedIds = remember(savedTemplatesState) {
        (savedTemplatesState as? UiState.Success)?.data?.map { it.id }?.toSet() ?: emptySet()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Storefront,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Column {
                Text(
                    text = stringResource(R.string.marketplace_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = stringResource(R.string.marketplace_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        TabRow(
            selectedTabIndex = activeSegment,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary
        ) {
            Tab(
                selected = activeSegment == 0,
                onClick = { activeSegment = 0 },
                text = { Text("Discover") },
                modifier = Modifier.testTag("marketplace_tab_discover")
            )
            Tab(
                selected = activeSegment == 1,
                onClick = { activeSegment = 1 },
                text = { Text("Saved (${savedIds.size})") },
                modifier = Modifier.testTag("marketplace_tab_saved")
            )
            Tab(
                selected = activeSegment == 2,
                onClick = { activeSegment = 2 },
                text = { Text("Published") },
                modifier = Modifier.testTag("marketplace_tab_published")
            )
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val gridColumns = when {
                maxWidth >= 900.dp -> 3
                maxWidth >= 600.dp -> 2
                else -> 1
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 1080.dp)
                    .align(Alignment.TopCenter),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it.take(40) },
                        placeholder = { Text("Search templates, creators, colorways...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("marketplace_search_input")
                    )
                }

                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = garmentFilter == null && categoryFilter == null,
                            onClick = {
                                garmentFilter = null
                                categoryFilter = null
                            },
                            label = { Text("All") }
                        )
                        GarmentType.entries.forEach { gt ->
                            FilterChip(
                                selected = garmentFilter == gt,
                                onClick = { garmentFilter = if (garmentFilter == gt) null else gt },
                                label = {
                                    Text(
                                        when (gt) {
                                            GarmentType.TEE -> "T-Shirts"
                                            GarmentType.HOODIE -> "Hoodies"
                                            GarmentType.SWEATPANTS -> "Sweatpants"
                                        }
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.primary
                                )
                            )
                        }
                        MarketplaceCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = categoryFilter == cat,
                                onClick = { categoryFilter = if (categoryFilter == cat) null else cat },
                                label = { Text(cat.label) }
                            )
                        }
                    }
                }

                if (activeSegment == 1) {
                    when (savedTemplatesState) {
                        UiState.Loading -> {
                            item { CenteredSpinner() }
                        }

                        is UiState.Error -> {
                            item { MarketplaceErrorBanner(savedTemplatesState.message) }
                        }

                        is UiState.Success -> {
                            val filtered = savedTemplatesState.data.filter { tpl ->
                                (garmentFilter == null || tpl.resolvedGarmentType() == garmentFilter) &&
                                    (categoryFilter == null || tpl.resolvedCategory() == categoryFilter) &&
                                    (searchQuery.isBlank() ||
                                        tpl.title.contains(searchQuery, ignoreCase = true) ||
                                        tpl.creatorName.contains(searchQuery, ignoreCase = true) ||
                                        tpl.garmentColorName.contains(searchQuery, ignoreCase = true))
                            }
                            if (filtered.isEmpty()) {
                                item {
                                    MarketplaceEmptyCard(
                                        title = "No Saved Templates Yet",
                                        subtitle = "Bookmark community designs in Discover to keep them ready for remixing."
                                    )
                                }
                            } else {
                                val rows = filtered.chunked(gridColumns)
                                items(rows.size) { rowIdx ->
                                    val rowItems = rows[rowIdx]
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        rowItems.forEach { saved ->
                                            SavedTemplateCard(
                                                saved = saved,
                                                onPreview3D = { preview3DDesign = saved.toApparelDesign() },
                                                onUnsave = { onUnsaveTemplate(saved.id) },
                                                onUse = { onUseSavedTemplate(saved) },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        repeat(gridColumns - rowItems.size) {
                                            Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    when (marketplaceState) {
                        UiState.Loading -> {
                            item { CenteredSpinner() }
                        }

                        is UiState.Error -> {
                            item { MarketplaceErrorBanner(marketplaceState.message) }
                        }

                        is UiState.Success -> {
                            val baseList = if (activeSegment == 2) {
                                marketplaceState.data.filter { it.creatorId == currentUserId }
                            } else {
                                marketplaceState.data
                            }
                            val filtered = baseList.filter { tpl ->
                                (garmentFilter == null || tpl.resolvedGarmentType() == garmentFilter) &&
                                    (categoryFilter == null || tpl.resolvedCategory() == categoryFilter) &&
                                    (searchQuery.isBlank() ||
                                        tpl.title.contains(searchQuery, ignoreCase = true) ||
                                        tpl.creatorName.contains(searchQuery, ignoreCase = true) ||
                                        tpl.garmentColorName.contains(searchQuery, ignoreCase = true))
                            }
                            if (filtered.isEmpty()) {
                                item {
                                    MarketplaceEmptyCard(
                                        title = if (activeSegment == 2) "You Haven't Published Yet" else "No Matching Templates",
                                        subtitle = if (activeSegment == 2) {
                                            "Open any design in your Studio or Editor and tap Publish to share it here."
                                        } else {
                                            "Publish your own design from the Studio or adjust your search filters."
                                        }
                                    )
                                }
                            } else {
                                val rows = filtered.chunked(gridColumns)
                                items(rows.size) { rowIdx ->
                                    val rowItems = rows[rowIdx]
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        rowItems.forEach { tpl ->
                                            MarketplaceTemplateCard(
                                                template = tpl,
                                                isSaved = savedIds.contains(tpl.id),
                                                isOwner = tpl.creatorId == currentUserId,
                                                onPreview3D = { preview3DDesign = tpl.toApparelDesign() },
                                                onToggleSave = {
                                                    if (savedIds.contains(tpl.id)) {
                                                        onUnsaveTemplate(tpl.id)
                                                    } else {
                                                        onSaveTemplate(tpl)
                                                    }
                                                },
                                                onUse = { onUseMarketplaceTemplate(tpl) },
                                                onDelete = { pendingDeleteTemplate = tpl },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        repeat(gridColumns - rowItems.size) {
                                            Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    preview3DDesign?.let { design ->
        Garment3DPreviewDialog(
            design = design,
            onDismiss = { preview3DDesign = null }
        )
    }

    pendingDeleteTemplate?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteTemplate = null },
            title = { Text("Unpublish Template?") },
            text = { Text("Remove \"${target.title}\" from the public Marketplace? Users who saved it keep their bookmarks.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeletePublishedTemplate(target.id)
                        pendingDeleteTemplate = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteTemplate = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun MarketplaceTemplateCard(
    template: MarketplaceTemplate,
    isSaved: Boolean,
    isOwner: Boolean,
    onPreview3D: () -> Unit,
    onToggleSave: () -> Unit,
    onUse: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val design = remember(template) { template.toApparelDesign() }
    val swatchColor = parseHexColor(template.garmentColorHex)

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
            .testTag("marketplace_card_${template.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 92.dp, height = 104.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.background)
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                ) {
                    GarmentThumbnailPreview(
                        design = design,
                        side = GarmentSide.FRONT,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = template.resolvedCategory().label.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                    Text(
                        text = template.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "by ${template.creatorName}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Canvas(modifier = Modifier.size(11.dp)) {
                            drawCircle(color = swatchColor)
                            drawCircle(
                                color = Color.White.copy(alpha = 0.35f),
                                style = androidx.compose.ui.graphics.drawscope.Stroke(1.5f)
                            )
                        }
                        Text(
                            text = "${template.resolvedGarmentType().label} • ${template.garmentColorName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "${template.saveCount} saves • ${template.useCount} remixes",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (template.description.isNotBlank()) {
                Text(
                    text = template.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onPreview3D,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ViewInAr,
                        contentDescription = stringResource(R.string.action_preview_3d),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(
                    onClick = onToggleSave,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("save_template_button_${template.id}")
                ) {
                    Icon(
                        imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        contentDescription = if (isSaved) "Unsave template" else "Save template",
                        tint = if (isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                }
                if (isOwner) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Unpublish template",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = onUse,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(44.dp)
                        .testTag("use_template_button_${template.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DesignServices,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.use_in_editor), fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun SavedTemplateCard(
    saved: SavedTemplate,
    onPreview3D: () -> Unit,
    onUnsave: () -> Unit,
    onUse: () -> Unit,
    modifier: Modifier = Modifier
) {
    val design = remember(saved) { saved.toApparelDesign() }

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 86.dp, height = 98.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    GarmentThumbnailPreview(design = design, modifier = Modifier.fillMaxSize())
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = saved.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "by ${saved.creatorName}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${saved.resolvedGarmentType().label} • ${saved.garmentColorName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(onClick = onPreview3D, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.ViewInAr, contentDescription = stringResource(R.string.action_preview_3d))
                }
                IconButton(onClick = onUnsave, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Bookmark,
                        contentDescription = "Remove saved template",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = onUse,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(44.dp)
                ) {
                    Text(stringResource(R.string.use_in_editor))
                }
            }
        }
    }
}

@Composable
private fun CenteredSpinner() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(180.dp),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun MarketplaceErrorBanner(message: String) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(16.dp)
        )
    }
}

@Composable
private fun MarketplaceEmptyCard(title: String, subtitle: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Storefront,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
