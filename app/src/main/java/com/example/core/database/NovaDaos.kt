package com.example.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfileDao {
    @Transaction
    @Query("SELECT * FROM profiles ORDER BY updatedAt DESC")
    fun observeAllProfiles(): Flow<List<ProfileWithDetails>>

    @Transaction
    @Query("SELECT * FROM profiles WHERE gamePackageName = :packageName ORDER BY updatedAt DESC")
    fun observeProfilesForGame(packageName: String): Flow<List<ProfileWithDetails>>

    @Transaction
    @Query("SELECT * FROM profiles WHERE id = :profileId LIMIT 1")
    suspend fun getProfileById(profileId: String): ProfileWithDetails?

    @Query("SELECT COUNT(*) FROM profiles WHERE id = :profileId")
    suspend fun countProfileById(profileId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: ProfileEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSensitivity(sensitivity: SensitivityEntity)

    @Query("DELETE FROM controls WHERE profileId = :profileId")
    suspend fun deleteControlsForProfile(profileId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertControls(controls: List<ControlEntity>)

    @Query("DELETE FROM profiles WHERE id = :profileId")
    suspend fun deleteProfileById(profileId: String)

    @Transaction
    suspend fun saveFullProfile(
        profile: ProfileEntity,
        sensitivity: SensitivityEntity,
        controls: List<ControlEntity>,
    ) {
        upsertProfile(profile)
        upsertSensitivity(sensitivity)
        deleteControlsForProfile(profile.id)
        if (controls.isNotEmpty()) {
            insertControls(controls)
        }
    }
}

@Dao
interface GameDao {
    @Query("SELECT * FROM games ORDER BY gameName ASC")
    fun observeGames(): Flow<List<GameEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGames(games: List<GameEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGame(game: GameEntity)
}

@Dao
interface DeviceSnapshotDao {
    @Query("SELECT * FROM device_snapshots ORDER BY lastDetectedAt DESC LIMIT 50")
    fun observeSnapshots(): Flow<List<DeviceSnapshotEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSnapshot(snapshot: DeviceSnapshotEntity)
}

@Dao
interface SessionDao {
    @Query("SELECT * FROM sessions ORDER BY startedAt DESC LIMIT 30")
    fun observeRecentSessions(): Flow<List<SessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: SessionEntity): Long

    @Query("UPDATE sessions SET endedAt = :endedAt, status = :status WHERE id = :sessionId")
    suspend fun endSession(sessionId: Long, endedAt: Long, status: String)
}
