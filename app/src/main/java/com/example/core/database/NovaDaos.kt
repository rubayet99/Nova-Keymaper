package com.example.core.database

import kotlinx.coroutines.flow.Flow

interface ProfileDao {
    fun observeAllProfiles(): Flow<List<ProfileWithDetails>>

    fun observeProfilesForGame(packageName: String): Flow<List<ProfileWithDetails>>

    suspend fun getProfileById(profileId: String): ProfileWithDetails?

    suspend fun countProfileById(profileId: String): Int

    suspend fun upsertProfile(profile: ProfileEntity)

    suspend fun upsertSensitivity(sensitivity: SensitivityEntity)

    suspend fun deleteControlsForProfile(profileId: String)

    suspend fun insertControls(controls: List<ControlEntity>)

    suspend fun deleteProfileById(profileId: String)

    suspend fun saveFullProfile(
        profile: ProfileEntity,
        sensitivity: SensitivityEntity,
        controls: List<ControlEntity>,
    )
}

interface GameDao {
    fun observeGames(): Flow<List<GameEntity>>

    suspend fun upsertGames(games: List<GameEntity>)

    suspend fun upsertGame(game: GameEntity)
}

interface DeviceSnapshotDao {
    fun observeSnapshots(): Flow<List<DeviceSnapshotEntity>>

    suspend fun upsertSnapshot(snapshot: DeviceSnapshotEntity)
}

interface SessionDao {
    fun observeRecentSessions(): Flow<List<SessionEntity>>

    suspend fun insertSession(session: SessionEntity): Long

    suspend fun endSession(sessionId: Long, endedAt: Long, status: String)
}
