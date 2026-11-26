package com.example.feature.mapper

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.core.database.ImportConflictStrategy
import com.example.core.database.NovaRepository
import com.example.core.datastore.AppPreferencesRepository
import com.example.core.model.ActionType
import com.example.core.model.ControlMapping
import com.example.core.model.ControlType
import com.example.core.model.CoordinateNormalizer
import com.example.core.model.InputSourceType
import com.example.core.model.KeymapProfile
import com.example.core.serialization.ProfileJsonCodec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class PendingImportConflict(
    val incomingProfile: KeymapProfile,
    val warnings: List<String>,
)

data class MappingEditorState(
    val draft: KeymapProfile? = null,
    val selectedControlId: String? = null,
    val activeScene: String = SCENE_ALL,
    val customScenes: List<String> = emptyList(),
    val snapToGrid: Boolean = true,
    val zoomScale: Float = 1.0f,
    val isLandscapePreview: Boolean = true,
    val hasUnsavedChanges: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val message: String? = null,
    val showSavedToast: Boolean = false,
    val importErrors: List<String> = emptyList(),
    val importWarnings: List<String> = emptyList(),
    val pendingConflict: PendingImportConflict? = null,
) {
    val availableScenes: List<String>
        get() {
            val fromControls = draft?.controls?.mapNotNull { it.groupId?.takeIf { g -> g.isNotBlank() } }.orEmpty()
            return (listOf(SCENE_ALL) + BUILTIN_SCENES + customScenes + fromControls).distinct()
        }

    companion object {
        const val SCENE_ALL = "All"
        val BUILTIN_SCENES = listOf("Combat", "Vehicle", "Bag / Loot", "Scope")
    }
}

class MappingEditorViewModel(
    private val repository: NovaRepository,
    private val preferencesRepo: AppPreferencesRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(MappingEditorState())
    val state: StateFlow<MappingEditorState> = _state.asStateFlow()

    private val undoStack = ArrayDeque<KeymapProfile>()
    private val redoStack = ArrayDeque<KeymapProfile>()
    private var loadedProfileId: String? = null

    fun loadProfile(profile: KeymapProfile?) {
        if (profile == null) {
            loadedProfileId = null
            undoStack.clear()
            redoStack.clear()
            _state.update {
                it.copy(
                    draft = null,
                    selectedControlId = null,
                    hasUnsavedChanges = false,
                    canUndo = false,
                    canRedo = false,
                )
            }
            return
        }
        if (loadedProfileId == profile.profileId && _state.value.hasUnsavedChanges) return
        loadedProfileId = profile.profileId
        undoStack.clear()
        redoStack.clear()
        _state.update {
            it.copy(
                draft = profile,
                selectedControlId = profile.controls.firstOrNull()?.id,
                isLandscapePreview = profile.displayReference.orientation != "portrait",
                hasUnsavedChanges = false,
                canUndo = false,
                canRedo = false,
            )
        }
    }

    private fun pushUndoSnapshot(current: KeymapProfile) {
        undoStack.addLast(current)
        if (undoStack.size > 50) undoStack.removeFirst()
        redoStack.clear()
    }

    private fun updateDraft(recordUndo: Boolean = true, transform: (KeymapProfile) -> KeymapProfile) {
        val current = _state.value.draft ?: return
        if (recordUndo) {
            pushUndoSnapshot(current)
        }
        val next = transform(current)
        _state.update {
            it.copy(
                draft = next,
                hasUnsavedChanges = true,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
            )
        }
    }

    fun selectControl(controlId: String?) {
        _state.update { it.copy(selectedControlId = controlId) }
    }

    fun setActiveScene(scene: String) {
        _state.update {
            it.copy(
                activeScene = scene,
                message = if (scene == MappingEditorState.SCENE_ALL) {
                    "Showing all keymap scenes."
                } else {
                    "Dynamic Keymap Scene: $scene"
                },
            )
        }
    }

    fun addCustomScene(sceneName: String) {
        val cleaned = sceneName.trim().take(20)
        if (cleaned.isBlank() || cleaned.equals(MappingEditorState.SCENE_ALL, ignoreCase = true)) return
        _state.update {
            it.copy(
                customScenes = (it.customScenes + cleaned).distinct(),
                activeScene = cleaned,
                message = "Created & switched to scene '$cleaned'.",
            )
        }
    }

    fun nudgeControl(controlId: String, dx: Float, dy: Float) {
        updateDraft { profile ->
            profile.copy(
                controls = profile.controls.map { ctrl ->
                    if (ctrl.id == controlId) {
                        ctrl.copy(
                            x = (ctrl.x + dx).coerceIn(0f, 1f),
                            y = (ctrl.y + dy).coerceIn(0f, 1f),
                        )
                    } else {
                        ctrl
                    }
                },
            )
        }
    }

    fun toggleSnapToGrid() {
        _state.update { it.copy(snapToGrid = !it.snapToGrid) }
    }

    fun toggleOrientationMode() {
        updateDraft { profile ->
            val nextOrientation = if (profile.displayReference.orientation == "portrait") "landscape" else "portrait"
            profile.copy(
                displayReference = profile.displayReference.copy(orientation = nextOrientation),
            )
        }
        _state.update { it.copy(isLandscapePreview = !it.isLandscapePreview) }
    }

    fun setZoom(scale: Float) {
        _state.update { it.copy(zoomScale = scale.coerceIn(0.75f, 2.2f)) }
    }

    fun addControl(type: ControlType, customName: String? = null): ControlMapping? {
        val current = _state.value.draft ?: return null
        val idx = current.controls.size + 1
        // Place FPS View on the empty right side of the screen by default
        val defaultX = if (type == ControlType.CAMERA_LOOK_EXPERIMENTAL) {
            0.72f
        } else {
            (0.30f + ((idx * 7) % 45) / 100f).coerceIn(0.1f, 0.9f)
        }
        val defaultY = if (type == ControlType.CAMERA_LOOK_EXPERIMENTAL) {
            0.46f
        } else {
            (0.30f + ((idx * 11) % 45) / 100f).coerceIn(0.1f, 0.9f)
        }
        return addControlAt(type, defaultX, defaultY, customName)
    }

    fun addControlAt(
        type: ControlType,
        normalizedX: Float,
        normalizedY: Float,
        customName: String? = null,
        initialInputCode: String? = null,
    ): ControlMapping? {
        val current = _state.value.draft ?: return null
        if (current.controls.size >= ProfileJsonCodec.MAX_CONTROLS) {
            _state.update { it.copy(message = "Maximum control limit (${ProfileJsonCodec.MAX_CONTROLS}) reached.") }
            return null
        }
        val idx = current.controls.size + 1
        val newId = "${type.wireValue}_${UUID.randomUUID().toString().take(4)}"
        val defaultInput = when (type) {
            ControlType.MOUSE_BUTTON -> InputSourceType.MOUSE to "MOUSE_LEFT"
            ControlType.SCROLL_BINDING -> InputSourceType.MOUSE to "SCROLL_UP"
            ControlType.CAMERA_LOOK_EXPERIMENTAL -> InputSourceType.MOUSE to "MOUSE_MOVE"
            ControlType.WASD_MOVEMENT -> InputSourceType.KEYBOARD to "KEY_W/A/S/D"
            else -> InputSourceType.KEYBOARD to (initialInputCode ?: "UNBOUND")
        }
        val activeScene = _state.value.activeScene
        val assignedGroup = if (activeScene == MappingEditorState.SCENE_ALL) null else activeScene
        val clampedX = normalizedX.coerceIn(0.05f, 0.95f)
        val clampedY = normalizedY.coerceIn(0.08f, 0.92f)
        val control = ControlMapping(
            id = newId,
            name = customName?.takeIf { it.isNotBlank() } ?: "${type.displayName} $idx",
            type = type,
            inputDevice = defaultInput.first,
            inputCode = defaultInput.second,
            actionType = type.defaultAction,
            x = if (_state.value.snapToGrid && initialInputCode == null) CoordinateNormalizer.snapNormalized(clampedX) else clampedX,
            y = if (_state.value.snapToGrid && initialInputCode == null) CoordinateNormalizer.snapNormalized(clampedY) else clampedY,
            width = type.defaultSize,
            height = type.defaultSize,
            groupId = assignedGroup,
            runtimeRequirement = type.defaultRequirement,
        )
        updateDraft { it.copy(controls = it.controls + control) }
        _state.update { it.copy(selectedControlId = control.id) }
        return control
    }

    fun convertControlToJoystick(controlId: String) {
        updateDraft { profile ->
            profile.copy(
                controls = profile.controls.map { ctrl ->
                    if (ctrl.id == controlId) {
                        ctrl.copy(
                            name = "WASD Joystick",
                            type = ControlType.WASD_MOVEMENT,
                            inputDevice = InputSourceType.KEYBOARD,
                            inputCode = "KEY_W/A/S/D",
                            actionType = ActionType.JOYSTICK,
                            width = ControlType.WASD_MOVEMENT.defaultSize,
                            height = ControlType.WASD_MOVEMENT.defaultSize,
                            runtimeRequirement = ControlType.WASD_MOVEMENT.defaultRequirement,
                        )
                    } else {
                        ctrl
                    }
                },
            )
        }
        _state.update { it.copy(message = "Converted to 360° WASD Joystick Component.") }
    }

    fun beginDragSnapshot() {
        val current = _state.value.draft ?: return
        pushUndoSnapshot(current)
        _state.update { it.copy(canUndo = undoStack.isNotEmpty(), canRedo = false) }
    }

    fun moveControlNormalized(controlId: String, normalizedX: Float, normalizedY: Float) {
        val snap = _state.value.snapToGrid
        val targetX = if (snap) CoordinateNormalizer.snapNormalized(normalizedX) else normalizedX.coerceIn(0f, 1f)
        val targetY = if (snap) CoordinateNormalizer.snapNormalized(normalizedY) else normalizedY.coerceIn(0f, 1f)
        updateDraft(recordUndo = false) { profile ->
            profile.copy(
                controls = profile.controls.map { ctrl ->
                    if (ctrl.id == controlId) ctrl.copy(x = targetX, y = targetY) else ctrl
                },
            )
        }
    }

    fun updateControl(updated: ControlMapping) {
        updateDraft { profile ->
            profile.copy(
                controls = profile.controls.map { ctrl ->
                    if (ctrl.id == updated.id) {
                        updated.copy(
                            x = updated.x.coerceIn(0f, 1f),
                            y = updated.y.coerceIn(0f, 1f),
                            width = CoordinateNormalizer.clampSize(updated.width),
                            height = CoordinateNormalizer.clampSize(updated.height),
                            sensitivityMultiplier = updated.sensitivityMultiplier.coerceIn(0.1f, 5.0f),
                        )
                    } else {
                        ctrl
                    }
                },
            )
        }
    }

    fun deleteControl(controlId: String) {
        updateDraft { profile ->
            profile.copy(controls = profile.controls.filterNot { it.id == controlId })
        }
        _state.update { st ->
            st.copy(selectedControlId = st.draft?.controls?.firstOrNull()?.id)
        }
    }

    fun setReferenceImageUri(uri: String?) {
        updateDraft { it.copy(referenceImageUri = uri) }
    }

    fun undo() {
        val current = _state.value.draft ?: return
        if (undoStack.isEmpty()) return
        val previous = undoStack.removeLast()
        redoStack.addLast(current)
        _state.update {
            it.copy(
                draft = previous,
                hasUnsavedChanges = true,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
            )
        }
    }

    fun redo() {
        val current = _state.value.draft ?: return
        if (redoStack.isEmpty()) return
        val next = redoStack.removeLast()
        undoStack.addLast(current)
        _state.update {
            it.copy(
                draft = next,
                hasUnsavedChanges = true,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
            )
        }
    }

    fun resetLayout() {
        updateDraft { profile ->
            profile.copy(controls = emptyList())
        }
        _state.update { it.copy(selectedControlId = null, message = "Layout cleared. Press Undo to revert or Save to apply.") }
    }

    fun saveDraft() {
        val draft = _state.value.draft ?: return
        viewModelScope.launch {
            repository.saveProfile(draft)
            preferencesRepo.setActiveProfileId(draft.profileId)
            _state.update {
                it.copy(
                    hasUnsavedChanges = false,
                    showSavedToast = true,
                    message = "Keymap is saved!",
                )
            }
        }
    }

    fun clearSavedToast() {
        _state.update { it.copy(showSavedToast = false) }
    }

    fun exportDraftAsJson(): String? {
        val draft = _state.value.draft ?: return null
        return ProfileJsonCodec.encode(draft)
    }

    fun processImportedJson(rawJson: String) {
        when (val parsed = ProfileJsonCodec.decode(rawJson)) {
            is ProfileJsonCodec.ParseResult.Failure -> {
                _state.update {
                    it.copy(
                        importErrors = parsed.errors,
                        importWarnings = emptyList(),
                        pendingConflict = null,
                    )
                }
            }
            is ProfileJsonCodec.ParseResult.Success -> {
                viewModelScope.launch {
                    val exists = repository.profileExists(parsed.profile.profileId)
                    if (exists) {
                        _state.update {
                            it.copy(
                                pendingConflict = PendingImportConflict(parsed.profile, parsed.warnings),
                                importErrors = emptyList(),
                            )
                        }
                    } else {
                        val saved = repository.importProfile(parsed.profile, ImportConflictStrategy.KEEP_BOTH)
                        preferencesRepo.setActiveProfileId(saved.profileId)
                        loadedProfileId = null
                        loadProfile(saved)
                        _state.update {
                            it.copy(
                                importErrors = emptyList(),
                                importWarnings = parsed.warnings,
                                message = "Imported '${saved.profileName}' (schema v${saved.schemaVersion}).",
                            )
                        }
                    }
                }
            }
        }
    }

    fun resolveImportConflict(strategy: ImportConflictStrategy?) {
        val conflict = _state.value.pendingConflict ?: return
        if (strategy == null) {
            _state.update { it.copy(pendingConflict = null, message = "Import cancelled.") }
            return
        }
        viewModelScope.launch {
            val saved = repository.importProfile(conflict.incomingProfile, strategy)
            preferencesRepo.setActiveProfileId(saved.profileId)
            loadedProfileId = null
            loadProfile(saved)
            _state.update {
                it.copy(
                    pendingConflict = null,
                    importWarnings = conflict.warnings,
                    message = "Imported '${saved.profileName}' (${strategy.name.lowercase().replace('_', ' ')}).",
                )
            }
        }
    }

    fun dismissMessages() {
        _state.update { it.copy(message = null, importErrors = emptyList(), importWarnings = emptyList()) }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            MappingEditorViewModel(
                repository = container.repository,
                preferencesRepo = container.preferences,
            ) as T
    }
}
