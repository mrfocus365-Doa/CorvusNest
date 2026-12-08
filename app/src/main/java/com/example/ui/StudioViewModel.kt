package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DesignRepository
import com.example.data.MarketplaceRepository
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
import com.example.model.LookbookPresets
import com.example.model.MarketplaceCategory
import com.example.model.MarketplaceTemplate
import com.example.model.SavedTemplate
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class EditorToolTab {
    GARMENT,
    GRAPHICS,
    TEXT,
    ADJUST
}

enum class MainNavTab {
    STUDIO,
    MARKETPLACE
}

data class EditorSessionState(
    val design: ApparelDesign,
    val activeSide: GarmentSide = GarmentSide.FRONT,
    val selectedLayerId: String? = null,
    val activeTab: EditorToolTab = EditorToolTab.GRAPHICS,
    val isSaving: Boolean = false,
    val isPublishing: Boolean = false,
    val hasUnsavedChanges: Boolean = false,
    val undoStack: List<ApparelDesign> = emptyList()
)

sealed interface StudioScreen {
    data object Home : StudioScreen
    data object Editor : StudioScreen
}

class StudioViewModel(
    private val repository: DesignRepository,
    private val marketplaceRepository: MarketplaceRepository,
    private val currentUserId: String
) : ViewModel() {

    val designsState: StateFlow<UiState<List<ApparelDesign>>> = repository.observeDesigns(currentUserId)
        .map<List<ApparelDesign>, UiState<List<ApparelDesign>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing designs", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to load saved designs"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val marketplaceTemplatesState: StateFlow<UiState<List<MarketplaceTemplate>>> =
        marketplaceRepository.observePublicTemplates()
            .map<List<MarketplaceTemplate>, UiState<List<MarketplaceTemplate>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing marketplace templates", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to load marketplace"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val savedTemplatesState: StateFlow<UiState<List<SavedTemplate>>> =
        marketplaceRepository.observeSavedTemplates(currentUserId)
            .map<List<SavedTemplate>, UiState<List<SavedTemplate>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing saved templates", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to load saved templates"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private val _currentScreen = MutableStateFlow<StudioScreen>(StudioScreen.Home)
    val currentScreen: StateFlow<StudioScreen> = _currentScreen.asStateFlow()

    private val _mainNavTab = MutableStateFlow(MainNavTab.STUDIO)
    val mainNavTab: StateFlow<MainNavTab> = _mainNavTab.asStateFlow()

    private val _selectedFilter = MutableStateFlow<GarmentType?>(null)
    val selectedFilter: StateFlow<GarmentType?> = _selectedFilter.asStateFlow()

    private val _editorState = MutableStateFlow<EditorSessionState?>(null)
    val editorState: StateFlow<EditorSessionState?> = _editorState.asStateFlow()

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarMessages = _snackbarMessages.asSharedFlow()

    fun selectMainTab(tab: MainNavTab) {
        _mainNavTab.value = tab
    }

    fun setHomeFilter(type: GarmentType?) {
        _selectedFilter.value = type
    }

    fun startNewDesign(garmentType: GarmentType) {
        val draft = LookbookPresets.createBlank(garmentType).copy(userId = currentUserId)
        _editorState.value = EditorSessionState(
            design = draft,
            activeSide = GarmentSide.FRONT,
            selectedLayerId = null,
            activeTab = EditorToolTab.GRAPHICS,
            hasUnsavedChanges = true
        )
        _currentScreen.value = StudioScreen.Editor
    }

    fun startFromPreset(preset: ApparelDesign) {
        val draft = preset.copy(
            id = "",
            userId = currentUserId,
            title = "${preset.title.take(52)} Remix",
            createdAt = null,
            updatedAt = null
        )
        val firstLayerId = draft.layers.firstOrNull { it.side == GarmentSide.FRONT.name }?.layerId
        _editorState.value = EditorSessionState(
            design = draft,
            activeSide = GarmentSide.FRONT,
            selectedLayerId = firstLayerId,
            activeTab = EditorToolTab.GRAPHICS,
            hasUnsavedChanges = true
        )
        _currentScreen.value = StudioScreen.Editor
    }

    fun openSavedDesign(design: ApparelDesign) {
        val firstLayerId = design.layers.firstOrNull { it.side == GarmentSide.FRONT.name }?.layerId
        _editorState.value = EditorSessionState(
            design = design,
            activeSide = GarmentSide.FRONT,
            selectedLayerId = firstLayerId,
            activeTab = EditorToolTab.GRAPHICS,
            hasUnsavedChanges = false
        )
        _currentScreen.value = StudioScreen.Editor
    }

    fun useMarketplaceTemplate(template: MarketplaceTemplate) {
        val draft = template.toApparelDesign(currentUserId).copy(
            title = "${template.title.take(52)} Remix"
        )
        val firstLayerId = draft.layers.firstOrNull { it.side == GarmentSide.FRONT.name }?.layerId
        _editorState.value = EditorSessionState(
            design = draft,
            activeSide = GarmentSide.FRONT,
            selectedLayerId = firstLayerId,
            activeTab = EditorToolTab.GRAPHICS,
            hasUnsavedChanges = true
        )
        _currentScreen.value = StudioScreen.Editor
        viewModelScope.launch {
            marketplaceRepository.recordTemplateUse(template.id)
        }
    }

    fun useSavedTemplate(savedTemplate: SavedTemplate) {
        val draft = savedTemplate.toApparelDesign(currentUserId).copy(
            title = "${savedTemplate.title.take(52)} Remix"
        )
        val firstLayerId = draft.layers.firstOrNull { it.side == GarmentSide.FRONT.name }?.layerId
        _editorState.value = EditorSessionState(
            design = draft,
            activeSide = GarmentSide.FRONT,
            selectedLayerId = firstLayerId,
            activeTab = EditorToolTab.GRAPHICS,
            hasUnsavedChanges = true
        )
        _currentScreen.value = StudioScreen.Editor
    }

    fun exitEditorToHome() {
        _editorState.value = null
        _currentScreen.value = StudioScreen.Home
    }

    fun selectTab(tab: EditorToolTab) {
        _editorState.update { it?.copy(activeTab = tab) }
    }

    fun switchGarmentSide(side: GarmentSide) {
        _editorState.update { session ->
            if (session == null) return@update null
            val firstOnSide = session.design.layers.lastOrNull { it.side == side.name }?.layerId
            session.copy(activeSide = side, selectedLayerId = firstOnSide)
        }
    }

    fun selectLayer(layerId: String?) {
        _editorState.update { session ->
            session?.copy(selectedLayerId = layerId)
        }
    }

    private fun pushSnapshotAndMutate(
        recordUndo: Boolean = true,
        transform: (EditorSessionState) -> EditorSessionState
    ) {
        _editorState.update { current ->
            if (current == null) return@update null
            val updated = transform(current)
            val newUndo = if (recordUndo && updated.design != current.design) {
                (current.undoStack + current.design).takeLast(20)
            } else {
                updated.undoStack
            }
            updated.copy(
                undoStack = newUndo,
                hasUnsavedChanges = true
            )
        }
    }

    fun undo() {
        _editorState.update { current ->
            if (current == null || current.undoStack.isEmpty()) return@update current
            val previousDesign = current.undoStack.last()
            val remainingUndo = current.undoStack.dropLast(1)
            val stillSelected = previousDesign.layers.any { it.layerId == current.selectedLayerId }
            current.copy(
                design = previousDesign,
                undoStack = remainingUndo,
                selectedLayerId = if (stillSelected) current.selectedLayerId else null,
                hasUnsavedChanges = true
            )
        }
    }

    fun updateTitle(newTitle: String) {
        val cleaned = newTitle.take(60)
        pushSnapshotAndMutate { session ->
            session.copy(design = session.design.copy(title = cleaned))
        }
    }

    fun setGarmentType(type: GarmentType) {
        pushSnapshotAndMutate { session ->
            session.copy(design = session.design.copy(garmentType = type.name))
        }
    }

    fun setGarmentFit(fit: GarmentFit) {
        pushSnapshotAndMutate { session ->
            session.copy(design = session.design.copy(fit = fit.name))
        }
    }

    fun setGarmentSize(sizeTag: GarmentSizeTag) {
        pushSnapshotAndMutate { session ->
            session.copy(design = session.design.copy(sizeTag = sizeTag.name))
        }
    }

    fun setFabricColorway(colorway: FabricColorway) {
        pushSnapshotAndMutate { session ->
            session.copy(
                design = session.design.copy(
                    garmentColorHex = colorway.hex,
                    garmentColorName = colorway.name
                )
            )
        }
    }

    fun addGraphicLayer(emblem: GraphicEmblemId, inkHex: String = "#E2B74B") {
        val session = _editorState.value ?: return
        if (session.design.layers.size >= MAX_LAYERS) {
            _snackbarMessages.tryEmit("Maximum of $MAX_LAYERS layers reached per garment")
            return
        }
        val offsetIndex = session.design.layers.count { it.side == session.activeSide.name } % 4
        val newLayer = DesignLayerData(
            layerId = UUID.randomUUID().toString().take(12),
            side = session.activeSide.name,
            kind = LayerKind.GRAPHIC.name,
            graphicId = emblem.name,
            colorHex = inkHex,
            x = 0.5,
            y = (0.34 + offsetIndex * 0.06).coerceAtMost(0.66),
            scale = 1.0,
            rotation = 0.0,
            opacity = 1.0
        )
        pushSnapshotAndMutate { cur ->
            cur.copy(
                design = cur.design.copy(layers = cur.design.layers + newLayer),
                selectedLayerId = newLayer.layerId
            )
        }
    }

    fun addUploadedImageLayer(imageBase64: String) {
        val session = _editorState.value ?: return
        if (session.design.layers.size >= MAX_LAYERS) {
            _snackbarMessages.tryEmit("Maximum of $MAX_LAYERS layers reached per garment")
            return
        }
        val offsetIndex = session.design.layers.count { it.side == session.activeSide.name } % 4
        val newLayer = DesignLayerData(
            layerId = UUID.randomUUID().toString().take(12),
            side = session.activeSide.name,
            kind = LayerKind.IMAGE.name,
            imageBase64 = imageBase64,
            x = 0.5,
            y = (0.36 + offsetIndex * 0.05).coerceAtMost(0.66),
            scale = 1.0,
            rotation = 0.0,
            opacity = 1.0
        )
        pushSnapshotAndMutate { cur ->
            cur.copy(
                design = cur.design.copy(layers = cur.design.layers + newLayer),
                selectedLayerId = newLayer.layerId
            )
        }
    }

    fun addTextLayer(
        text: String,
        fontStyle: DecalFontStyle = DecalFontStyle.DISPLAY,
        badgeStyle: DecalBadgeStyle = DecalBadgeStyle.NONE,
        inkHex: String = "#F6F3EC"
    ) {
        val session = _editorState.value ?: return
        if (session.design.layers.size >= MAX_LAYERS) {
            _snackbarMessages.tryEmit("Maximum of $MAX_LAYERS layers reached per garment")
            return
        }
        val cleanText = text.trim().ifBlank { "CROWN CULTURE" }.take(40)
        val newLayer = DesignLayerData(
            layerId = UUID.randomUUID().toString().take(12),
            side = session.activeSide.name,
            kind = LayerKind.TEXT.name,
            text = cleanText,
            fontStyle = fontStyle.name,
            badgeStyle = badgeStyle.name,
            colorHex = inkHex,
            x = 0.5,
            y = 0.48,
            scale = 1.0,
            rotation = 0.0,
            opacity = 1.0
        )
        pushSnapshotAndMutate { cur ->
            cur.copy(
                design = cur.design.copy(layers = cur.design.layers + newLayer),
                selectedLayerId = newLayer.layerId
            )
        }
    }

    fun recordGestureSnapshot() {
        _editorState.update { current ->
            if (current == null) return@update null
            current.copy(undoStack = (current.undoStack + current.design).takeLast(20))
        }
    }

    fun moveSelectedLayer(deltaXNorm: Float, deltaYNorm: Float) {
        _editorState.update { session ->
            val targetId = session?.selectedLayerId ?: return@update session
            val updatedLayers = session.design.layers.map { layer ->
                if (layer.layerId == targetId) {
                    layer.copy(
                        x = (layer.x + deltaXNorm).coerceIn(0.10, 0.90),
                        y = (layer.y + deltaYNorm).coerceIn(0.10, 0.90)
                    )
                } else {
                    layer
                }
            }
            session.copy(
                design = session.design.copy(layers = updatedLayers),
                hasUnsavedChanges = true
            )
        }
    }

    fun transformSelectedLayer(scaleFactor: Float, rotationDelta: Float) {
        _editorState.update { session ->
            val targetId = session?.selectedLayerId ?: return@update session
            val updatedLayers = session.design.layers.map { layer ->
                if (layer.layerId == targetId) {
                    layer.copy(
                        scale = (layer.scale * scaleFactor).coerceIn(0.35, 2.4),
                        rotation = ((layer.rotation + rotationDelta + 180.0) % 360.0 + 360.0) % 360.0 - 180.0
                    )
                } else {
                    layer
                }
            }
            session.copy(
                design = session.design.copy(layers = updatedLayers),
                hasUnsavedChanges = true
            )
        }
    }

    fun updateSelectedLayer(
        recordUndo: Boolean = true,
        mutate: (DesignLayerData) -> DesignLayerData
    ) {
        val targetId = _editorState.value?.selectedLayerId ?: return
        pushSnapshotAndMutate(recordUndo = recordUndo) { session ->
            val updatedLayers = session.design.layers.map { layer ->
                if (layer.layerId == targetId) mutate(layer) else layer
            }
            session.copy(design = session.design.copy(layers = updatedLayers))
        }
    }

    fun bringSelectedForward() {
        val session = _editorState.value ?: return
        val targetId = session.selectedLayerId ?: return
        val list = session.design.layers.toMutableList()
        val idx = list.indexOfFirst { it.layerId == targetId }
        if (idx >= 0 && idx < list.lastIndex) {
            val item = list.removeAt(idx)
            list.add(idx + 1, item)
            pushSnapshotAndMutate { it.copy(design = it.design.copy(layers = list)) }
        }
    }

    fun sendSelectedBackward() {
        val session = _editorState.value ?: return
        val targetId = session.selectedLayerId ?: return
        val list = session.design.layers.toMutableList()
        val idx = list.indexOfFirst { it.layerId == targetId }
        if (idx > 0) {
            val item = list.removeAt(idx)
            list.add(idx - 1, item)
            pushSnapshotAndMutate { it.copy(design = it.design.copy(layers = list)) }
        }
    }

    fun centerSelectedHorizontally() {
        updateSelectedLayer { it.copy(x = 0.5) }
    }

    fun duplicateSelectedLayer() {
        val session = _editorState.value ?: return
        if (session.design.layers.size >= MAX_LAYERS) {
            _snackbarMessages.tryEmit("Maximum of $MAX_LAYERS layers reached")
            return
        }
        val selected = session.design.layers.firstOrNull { it.layerId == session.selectedLayerId } ?: return
        val copy = selected.copy(
            layerId = UUID.randomUUID().toString().take(12),
            x = (selected.x + 0.05).coerceIn(0.10, 0.90),
            y = (selected.y + 0.05).coerceIn(0.10, 0.90)
        )
        pushSnapshotAndMutate { cur ->
            cur.copy(
                design = cur.design.copy(layers = cur.design.layers + copy),
                selectedLayerId = copy.layerId
            )
        }
    }

    fun deleteSelectedLayer() {
        val targetId = _editorState.value?.selectedLayerId ?: return
        pushSnapshotAndMutate { cur ->
            val remaining = cur.design.layers.filterNot { it.layerId == targetId }
            val nextSelected = remaining.lastOrNull { it.side == cur.activeSide.name }?.layerId
            cur.copy(
                design = cur.design.copy(layers = remaining),
                selectedLayerId = nextSelected
            )
        }
    }

    fun saveCurrentDesign(exitAfterSave: Boolean = false) {
        val session = _editorState.value ?: return
        if (session.isSaving) return
        val normalizedTitle = session.design.title.trim().ifBlank { "Untitled Drop" }.take(60)
        val designToSave = session.design.copy(title = normalizedTitle, userId = currentUserId)

        _editorState.update { it?.copy(isSaving = true, design = designToSave) }

        viewModelScope.launch {
            if (designToSave.id.isBlank()) {
                repository.createDesign(designToSave)
                    .onSuccess { newId ->
                        _editorState.update { cur ->
                            cur?.copy(
                                design = cur.design.copy(id = newId),
                                isSaving = false,
                                hasUnsavedChanges = false
                            )
                        }
                        _snackbarMessages.emit("Saved \"$normalizedTitle\" to studio locker")
                        if (exitAfterSave) exitEditorToHome()
                    }
                    .onFailure { err ->
                        _editorState.update { it?.copy(isSaving = false) }
                        _snackbarMessages.emit(err.localizedMessage ?: "Failed to save design")
                    }
            } else {
                repository.updateDesign(designToSave)
                    .onSuccess {
                        _editorState.update { cur ->
                            cur?.copy(isSaving = false, hasUnsavedChanges = false)
                        }
                        _snackbarMessages.emit("Updated \"$normalizedTitle\"")
                        if (exitAfterSave) exitEditorToHome()
                    }
                    .onFailure { err ->
                        _editorState.update { it?.copy(isSaving = false) }
                        _snackbarMessages.emit(err.localizedMessage ?: "Failed to update design")
                    }
            }
        }
    }

    fun publishToMarketplace(
        design: ApparelDesign,
        creatorName: String,
        description: String,
        category: MarketplaceCategory
    ) {
        _editorState.update { it?.copy(isPublishing = true) }
        viewModelScope.launch {
            marketplaceRepository.publishTemplate(
                design = design,
                creatorName = creatorName,
                description = description,
                category = category
            ).onSuccess {
                _editorState.update { it?.copy(isPublishing = false) }
                _snackbarMessages.emit("Published \"${design.title}\" to Marketplace")
            }.onFailure { err ->
                _editorState.update { it?.copy(isPublishing = false) }
                _snackbarMessages.emit(err.localizedMessage ?: "Failed to publish template")
            }
        }
    }

    fun saveMarketplaceTemplate(template: MarketplaceTemplate) {
        viewModelScope.launch {
            marketplaceRepository.saveTemplate(template)
                .onSuccess { _snackbarMessages.emit("Saved \"${template.title}\" to your templates") }
                .onFailure { err ->
                    _snackbarMessages.emit(err.localizedMessage ?: "Failed to save template")
                }
        }
    }

    fun unsaveMarketplaceTemplate(templateId: String) {
        viewModelScope.launch {
            marketplaceRepository.unsaveTemplate(templateId)
                .onSuccess { _snackbarMessages.emit("Removed from saved templates") }
                .onFailure { err ->
                    _snackbarMessages.emit(err.localizedMessage ?: "Failed to unsave template")
                }
        }
    }

    fun deletePublishedTemplate(templateId: String) {
        viewModelScope.launch {
            marketplaceRepository.deletePublishedTemplate(templateId)
                .onSuccess { _snackbarMessages.emit("Template unpublished from Marketplace") }
                .onFailure { err ->
                    _snackbarMessages.emit(err.localizedMessage ?: "Failed to remove template")
                }
        }
    }

    fun duplicateSavedDesign(design: ApparelDesign) {
        viewModelScope.launch {
            val copyTitle = "${design.title.take(52)} Copy"
            val copyDesign = design.copy(
                id = "",
                userId = currentUserId,
                title = copyTitle,
                createdAt = null,
                updatedAt = null
            )
            repository.createDesign(copyDesign)
                .onSuccess { _snackbarMessages.emit("Duplicated \"$copyTitle\"") }
                .onFailure { err ->
                    _snackbarMessages.emit(err.localizedMessage ?: "Failed to duplicate design")
                }
        }
    }

    fun deleteSavedDesign(designId: String) {
        viewModelScope.launch {
            repository.deleteDesign(designId)
                .onSuccess { _snackbarMessages.emit("Design deleted") }
                .onFailure { err ->
                    _snackbarMessages.emit(err.localizedMessage ?: "Failed to delete design")
                }
        }
    }

    fun notifyMessage(message: String) {
        _snackbarMessages.tryEmit(message)
    }

    private companion object {
        const val TAG = "StudioVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
        const val MAX_LAYERS = 24
    }
}
