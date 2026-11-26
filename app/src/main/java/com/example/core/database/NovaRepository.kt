package com.example.core.database

import android.content.Context
import com.example.core.model.ActionType
import com.example.core.model.ControlMapping
import com.example.core.model.ControlType
import com.example.core.model.DisplayReference
import com.example.core.model.InputDeviceInfo
import com.example.core.model.InputSourceType
import com.example.core.model.KeymapProfile
import com.example.core.model.SensitivitySettings
import com.example.core.serialization.ProfileJsonCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

enum class ImportConflictStrategy {
    KEEP_BOTH,
    REPLACE,
}

class NovaRepository(
    private val context: Context,
    private val database: NovaDatabase,
) {
    private val profileDao = database.profileDao()
    private val gameDao = database.gameDao()
    private val deviceSnapshotDao = database.deviceSnapshotDao()
    private val sessionDao = database.sessionDao()

    val allProfiles: Flow<List<KeymapProfile>> =
        profileDao.observeAllProfiles().map { list -> list.map { it.toDomain() } }

    val deviceSnapshots: Flow<List<DeviceSnapshotEntity>> =
        deviceSnapshotDao.observeSnapshots()

    val recentSessions: Flow<List<SessionEntity>> =
        sessionDao.observeRecentSessions()

    fun observeProfilesForGame(packageName: String): Flow<List<KeymapProfile>> =
        profileDao.observeProfilesForGame(packageName).map { list -> list.map { it.toDomain() } }

    suspend fun getProfileById(profileId: String): KeymapProfile? =
        profileDao.getProfileById(profileId)?.toDomain()

    suspend fun profileExists(profileId: String): Boolean =
        profileDao.countProfileById(profileId) > 0

    suspend fun saveProfile(profile: KeymapProfile) {
        val updated = profile.copy(
            updatedAt = ProfileJsonCodec.nowIsoUtc(),
            createdAt = profile.createdAt.ifBlank { ProfileJsonCodec.nowIsoUtc() },
        )
        val entity = ProfileEntity(
            id = updated.profileId,
            gamePackageName = updated.gamePackageName,
            gameName = updated.gameName,
            profileName = updated.profileName,
            schemaVersion = updated.schemaVersion,
            createdAt = updated.createdAt,
            updatedAt = updated.updatedAt,
            isDefault = updated.isDefault,
            orientation = updated.displayReference.orientation,
            refWidth = updated.displayReference.width,
            refHeight = updated.displayReference.height,
            preferredBackend = updated.preferredBackend,
            appVersion = updated.appVersion,
            notes = updated.notes,
            referenceImageUri = updated.referenceImageUri,
        )
        val sensitivity = SensitivityEntity(
            profileId = updated.profileId,
            x = updated.sensitivity.x,
            y = updated.sensitivity.y,
            invertX = updated.sensitivity.invertX,
            invertY = updated.sensitivity.invertY,
            smoothing = updated.sensitivity.smoothing,
        )
        val controls = updated.controls.map { ctrl ->
            ControlEntity(
                uid = "${updated.profileId}::${ctrl.id}",
                controlId = ctrl.id,
                profileId = updated.profileId,
                name = ctrl.name,
                controlType = ctrl.type.wireValue,
                inputDevice = ctrl.inputDevice.wireValue,
                inputCode = ctrl.inputCode,
                actionType = ctrl.actionType.wireValue,
                x = ctrl.x,
                y = ctrl.y,
                width = ctrl.width,
                height = ctrl.height,
                enabled = ctrl.enabled,
                holdBehavior = ctrl.holdBehavior,
                sensitivityMultiplier = ctrl.sensitivityMultiplier,
                groupId = ctrl.groupId,
                runtimeRequirement = ctrl.runtimeRequirement,
            )
        }
        profileDao.saveFullProfile(entity, sensitivity, controls)
        writeLastBackup(updated)
    }

    suspend fun createStarterProfile(
        profileName: String,
        gameName: String = "Generic Layout",
        gamePackageName: String = "",
    ): KeymapProfile {
        val now = ProfileJsonCodec.nowIsoUtc()
        val id = "profile_${UUID.randomUUID().toString().take(8)}"
        val starter = KeymapProfile(
            profileId = id,
            profileName = profileName.trim().ifBlank { "Custom Layout" },
            createdAt = now,
            updatedAt = now,
            gameName = gameName.ifBlank { "Generic Layout" },
            gamePackageName = gamePackageName,
            displayReference = DisplayReference("landscape", 2400, 1080, "normalized"),
            preferredBackend = "auto",
            sensitivity = SensitivitySettings(),
            controls = listOf(
                ControlMapping(
                    id = "wasd_move",
                    name = "WASD Move",
                    type = ControlType.WASD_MOVEMENT,
                    inputDevice = InputSourceType.KEYBOARD,
                    inputCode = "KEY_W/A/S/D",
                    actionType = ActionType.JOYSTICK,
                    x = 0.18f,
                    y = 0.72f,
                    width = 0.18f,
                    height = 0.18f,
                ),
                ControlMapping(
                    id = "fire_primary",
                    name = "Fire",
                    type = ControlType.MOUSE_BUTTON,
                    inputDevice = InputSourceType.MOUSE,
                    inputCode = "MOUSE_LEFT",
                    actionType = ActionType.MOUSE_CLICK,
                    x = 0.84f,
                    y = 0.68f,
                    width = 0.08f,
                    height = 0.08f,
                ),
                ControlMapping(
                    id = "jump_space",
                    name = "Jump",
                    type = ControlType.TAP_POINT,
                    inputDevice = InputSourceType.KEYBOARD,
                    inputCode = "KEY_SPACE",
                    actionType = ActionType.TAP,
                    x = 0.88f,
                    y = 0.44f,
                    width = 0.075f,
                    height = 0.075f,
                ),
                ControlMapping(
                    id = "reload_r",
                    name = "Reload",
                    type = ControlType.ACTION_BUTTON,
                    inputDevice = InputSourceType.KEYBOARD,
                    inputCode = "KEY_R",
                    actionType = ActionType.TAP,
                    x = 0.74f,
                    y = 0.80f,
                    width = 0.075f,
                    height = 0.075f,
                ),
            ),
            notes = "Layout configuration. Runtime execution depends on verified device backend capabilities.",
        )
        saveProfile(starter)
        return starter
    }

    suspend fun duplicateProfile(source: KeymapProfile): KeymapProfile {
        val now = ProfileJsonCodec.nowIsoUtc()
        val copy = source.copy(
            profileId = "profile_${UUID.randomUUID().toString().take(8)}",
            profileName = "${source.profileName} (Copy)".take(ProfileJsonCodec.MAX_NAME_LENGTH),
            createdAt = now,
            updatedAt = now,
            isDefault = false,
        )
        saveProfile(copy)
        return copy
    }

    suspend fun renameProfile(profileId: String, newName: String) {
        val existing = getProfileById(profileId) ?: return
        val cleaned = newName.trim().take(ProfileJsonCodec.MAX_NAME_LENGTH)
        if (cleaned.isNotEmpty()) {
            saveProfile(existing.copy(profileName = cleaned))
        }
    }

    suspend fun deleteProfile(profileId: String) {
        getProfileById(profileId)?.let { writeLastBackup(it) }
        profileDao.deleteProfileById(profileId)
    }

    suspend fun importProfile(
        profile: KeymapProfile,
        strategy: ImportConflictStrategy,
    ): KeymapProfile {
        val exists = profileExists(profile.profileId)
        val resolved = if (exists && strategy == ImportConflictStrategy.KEEP_BOTH) {
            profile.copy(
                profileId = "profile_${UUID.randomUUID().toString().take(8)}",
                profileName = "${profile.profileName} (Imported)".take(ProfileJsonCodec.MAX_NAME_LENGTH),
                updatedAt = ProfileJsonCodec.nowIsoUtc(),
            )
        } else {
            profile.copy(updatedAt = ProfileJsonCodec.nowIsoUtc())
        }
        saveProfile(resolved)
        return resolved
    }

    suspend fun recordDeviceSnapshot(device: InputDeviceInfo) {
        val caps = buildList {
            if (device.hasKeyboard) add("keyboard")
            if (device.hasMouse) add("mouse")
            if (device.hasRelativeMouse) add("relative_mouse")
            if (device.hasTouchpad) add("touchpad")
            if (device.hasGamepad) add("gamepad")
            if (device.hasScrollAxes) add("scroll")
        }.joinToString(",")
        deviceSnapshotDao.upsertSnapshot(
            DeviceSnapshotEntity(
                descriptorHash = device.descriptorHash,
                displayName = device.name,
                sources = device.sourceFlags.joinToString(","),
                capabilities = caps,
                lastDetectedAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun upsertGameCache(packageName: String, gameName: String) {
        gameDao.upsertGame(GameEntity(packageName = packageName, gameName = gameName))
    }

    suspend fun startSession(gamePackage: String, profileId: String, status: String): Long =
        sessionDao.insertSession(
            SessionEntity(
                gamePackage = gamePackage,
                profileId = profileId,
                startedAt = System.currentTimeMillis(),
                endedAt = null,
                status = status,
            ),
        )

    suspend fun endSession(sessionId: Long, status: String) {
        sessionDao.endSession(sessionId, System.currentTimeMillis(), status)
    }

    suspend fun restoreLastBackup(): KeymapProfile? = withContext(Dispatchers.IO) {
        val file = backupFile()
        if (!file.exists()) return@withContext null
        val json = runCatching { file.readText(Charsets.UTF_8) }.getOrNull() ?: return@withContext null
        when (val result = ProfileJsonCodec.decode(json)) {
            is ProfileJsonCodec.ParseResult.Success -> {
                importProfile(result.profile, ImportConflictStrategy.KEEP_BOTH)
            }
            is ProfileJsonCodec.ParseResult.Failure -> null
        }
    }

    fun hasLastBackup(): Boolean = backupFile().exists()

    private suspend fun writeLastBackup(profile: KeymapProfile) = withContext(Dispatchers.IO) {
        runCatching {
            val file = backupFile()
            file.parentFile?.mkdirs()
            file.writeText(ProfileJsonCodec.encode(profile), Charsets.UTF_8)
        }
    }

    private fun backupFile(): File = File(context.filesDir, "backups/last_profile_backup.json")
}

private fun ProfileWithDetails.toDomain(): KeymapProfile = KeymapProfile(
    schemaVersion = profile.schemaVersion,
    profileId = profile.id,
    profileName = profile.profileName,
    createdAt = profile.createdAt,
    updatedAt = profile.updatedAt,
    gameName = profile.gameName,
    gamePackageName = profile.gamePackageName,
    displayReference = DisplayReference(
        orientation = profile.orientation,
        width = profile.refWidth,
        height = profile.refHeight,
        coordinateSpace = "normalized",
    ),
    preferredBackend = profile.preferredBackend,
    sensitivity = sensitivity?.let {
        SensitivitySettings(
            x = it.x,
            y = it.y,
            invertX = it.invertX,
            invertY = it.invertY,
            smoothing = it.smoothing,
        )
    } ?: SensitivitySettings(),
    controls = controls.map { ctrl ->
        ControlMapping(
            id = ctrl.controlId,
            name = ctrl.name,
            type = ControlType.fromWire(ctrl.controlType) ?: ControlType.TAP_POINT,
            inputDevice = InputSourceType.fromWire(ctrl.inputDevice),
            inputCode = ctrl.inputCode,
            actionType = ActionType.fromWire(ctrl.actionType) ?: ActionType.TAP,
            x = ctrl.x,
            y = ctrl.y,
            width = ctrl.width,
            height = ctrl.height,
            enabled = ctrl.enabled,
            holdBehavior = ctrl.holdBehavior,
            sensitivityMultiplier = ctrl.sensitivityMultiplier,
            groupId = ctrl.groupId,
            runtimeRequirement = ctrl.runtimeRequirement,
        )
    },
    isDefault = profile.isDefault,
    appVersion = profile.appVersion,
    notes = profile.notes,
    referenceImageUri = profile.referenceImageUri,
)
