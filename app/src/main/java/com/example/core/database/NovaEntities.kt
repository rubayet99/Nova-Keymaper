package com.example.core.database

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(
    tableName = "games",
    indices = [Index(value = ["packageName"], unique = true)],
)
data class GameEntity(
    @PrimaryKey val packageName: String,
    val gameName: String,
    val iconReference: String = "",
    val lastSeenAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "profiles",
    indices = [Index(value = ["gamePackageName"]), Index(value = ["updatedAt"])],
)
data class ProfileEntity(
    @PrimaryKey val id: String,
    val gamePackageName: String,
    val gameName: String,
    val profileName: String,
    val schemaVersion: Int = 1,
    val createdAt: String,
    val updatedAt: String,
    val isDefault: Boolean = false,
    val orientation: String = "landscape",
    val refWidth: Int = 2400,
    val refHeight: Int = 1080,
    val preferredBackend: String = "auto",
    val appVersion: String = "1.0.0",
    val notes: String = "",
    val referenceImageUri: String? = null,
)

@Entity(
    tableName = "controls",
    foreignKeys = [
        ForeignKey(
            entity = ProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["profileId"])],
)
data class ControlEntity(
    @PrimaryKey val uid: String, // "$profileId::$controlId"
    val controlId: String,
    val profileId: String,
    val name: String,
    val controlType: String,
    val inputDevice: String,
    val inputCode: String,
    val actionType: String,
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val enabled: Boolean,
    val holdBehavior: String,
    val sensitivityMultiplier: Float,
    val groupId: String?,
    val runtimeRequirement: String,
)

@Entity(
    tableName = "sensitivity",
    foreignKeys = [
        ForeignKey(
            entity = ProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["profileId"], unique = true)],
)
data class SensitivityEntity(
    @PrimaryKey val profileId: String,
    val x: Float = 1.0f,
    val y: Float = 1.0f,
    val invertX: Boolean = false,
    val invertY: Boolean = false,
    val smoothing: Float = 0.0f,
)

@Entity(tableName = "device_snapshots")
data class DeviceSnapshotEntity(
    @PrimaryKey val descriptorHash: String,
    val displayName: String,
    val sources: String,
    val capabilities: String,
    val lastDetectedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "sessions",
    indices = [Index(value = ["profileId"]), Index(value = ["startedAt"])],
)
data class SessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val gamePackage: String,
    val profileId: String,
    val startedAt: Long,
    val endedAt: Long?,
    val status: String,
)

data class ProfileWithDetails(
    @Embedded val profile: ProfileEntity,
    @Relation(parentColumn = "id", entityColumn = "profileId")
    val controls: List<ControlEntity>,
    @Relation(parentColumn = "id", entityColumn = "profileId")
    val sensitivity: SensitivityEntity?,
)
