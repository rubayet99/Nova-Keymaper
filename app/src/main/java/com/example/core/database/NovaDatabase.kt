package com.example.core.database

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

class NovaDatabase private constructor(context: Context) {

    private val openHelper = NovaSqliteHelper(context.applicationContext)
    private val dbLock = Any()

    private val profilesRevision = MutableStateFlow(0L)
    private val gamesRevision = MutableStateFlow(0L)
    private val snapshotsRevision = MutableStateFlow(0L)
    private val sessionsRevision = MutableStateFlow(0L)

    private val profileDaoImpl = SqliteProfileDao()
    private val gameDaoImpl = SqliteGameDao()
    private val deviceSnapshotDaoImpl = SqliteDeviceSnapshotDao()
    private val sessionDaoImpl = SqliteSessionDao()

    fun profileDao(): ProfileDao = profileDaoImpl
    fun gameDao(): GameDao = gameDaoImpl
    fun deviceSnapshotDao(): DeviceSnapshotDao = deviceSnapshotDaoImpl
    fun sessionDao(): SessionDao = sessionDaoImpl

    fun close() {
        synchronized(dbLock) {
            openHelper.close()
        }
    }

    private inner class SqliteProfileDao : ProfileDao {
        override fun observeAllProfiles(): Flow<List<ProfileWithDetails>> =
            profilesRevision.map {
                withContext(Dispatchers.IO) {
                    synchronized(dbLock) {
                        queryProfilesWithDetails(
                            db = openHelper.readableDatabase,
                            selection = null,
                            selectionArgs = null,
                        )
                    }
                }
            }

        override fun observeProfilesForGame(packageName: String): Flow<List<ProfileWithDetails>> =
            profilesRevision.map {
                withContext(Dispatchers.IO) {
                    synchronized(dbLock) {
                        queryProfilesWithDetails(
                            db = openHelper.readableDatabase,
                            selection = "gamePackageName = ?",
                            selectionArgs = arrayOf(packageName),
                        )
                    }
                }
            }

        override suspend fun getProfileById(profileId: String): ProfileWithDetails? =
            withContext(Dispatchers.IO) {
                synchronized(dbLock) {
                    queryProfilesWithDetails(
                        db = openHelper.readableDatabase,
                        selection = "id = ?",
                        selectionArgs = arrayOf(profileId),
                        limit = "1",
                    ).firstOrNull()
                }
            }

        override suspend fun countProfileById(profileId: String): Int =
            withContext(Dispatchers.IO) {
                synchronized(dbLock) {
                    openHelper.readableDatabase.rawQuery(
                        "SELECT COUNT(*) FROM profiles WHERE id = ?",
                        arrayOf(profileId),
                    ).use { cursor ->
                        if (cursor.moveToFirst()) cursor.getInt(0) else 0
                    }
                }
            }

        override suspend fun upsertProfile(profile: ProfileEntity) {
            withContext(Dispatchers.IO) {
                synchronized(dbLock) {
                    upsertProfileInternal(openHelper.writableDatabase, profile)
                }
                profilesRevision.update { it + 1L }
            }
        }

        override suspend fun upsertSensitivity(sensitivity: SensitivityEntity) {
            withContext(Dispatchers.IO) {
                synchronized(dbLock) {
                    upsertSensitivityInternal(openHelper.writableDatabase, sensitivity)
                }
                profilesRevision.update { it + 1L }
            }
        }

        override suspend fun deleteControlsForProfile(profileId: String) {
            withContext(Dispatchers.IO) {
                synchronized(dbLock) {
                    openHelper.writableDatabase.delete(
                        "controls",
                        "profileId = ?",
                        arrayOf(profileId),
                    )
                }
                profilesRevision.update { it + 1L }
            }
        }

        override suspend fun insertControls(controls: List<ControlEntity>) {
            if (controls.isEmpty()) return
            withContext(Dispatchers.IO) {
                synchronized(dbLock) {
                    val db = openHelper.writableDatabase
                    db.beginTransaction()
                    try {
                        controls.forEach { insertControlInternal(db, it) }
                        db.setTransactionSuccessful()
                    } finally {
                        db.endTransaction()
                    }
                }
                profilesRevision.update { it + 1L }
            }
        }

        override suspend fun deleteProfileById(profileId: String) {
            withContext(Dispatchers.IO) {
                synchronized(dbLock) {
                    val db = openHelper.writableDatabase
                    db.beginTransaction()
                    try {
                        db.delete("controls", "profileId = ?", arrayOf(profileId))
                        db.delete("sensitivity", "profileId = ?", arrayOf(profileId))
                        db.delete("profiles", "id = ?", arrayOf(profileId))
                        db.setTransactionSuccessful()
                    } finally {
                        db.endTransaction()
                    }
                }
                profilesRevision.update { it + 1L }
            }
        }

        override suspend fun saveFullProfile(
            profile: ProfileEntity,
            sensitivity: SensitivityEntity,
            controls: List<ControlEntity>,
        ) {
            withContext(Dispatchers.IO) {
                synchronized(dbLock) {
                    val db = openHelper.writableDatabase
                    db.beginTransaction()
                    try {
                        upsertProfileInternal(db, profile)
                        upsertSensitivityInternal(db, sensitivity)
                        db.delete("controls", "profileId = ?", arrayOf(profile.id))
                        controls.forEach { insertControlInternal(db, it) }
                        db.setTransactionSuccessful()
                    } finally {
                        db.endTransaction()
                    }
                }
                profilesRevision.update { it + 1L }
            }
        }

        private fun upsertProfileInternal(db: SQLiteDatabase, profile: ProfileEntity) {
            val values = ContentValues().apply {
                put("id", profile.id)
                put("gamePackageName", profile.gamePackageName)
                put("gameName", profile.gameName)
                put("profileName", profile.profileName)
                put("schemaVersion", profile.schemaVersion)
                put("createdAt", profile.createdAt)
                put("updatedAt", profile.updatedAt)
                put("isDefault", if (profile.isDefault) 1 else 0)
                put("orientation", profile.orientation)
                put("refWidth", profile.refWidth)
                put("refHeight", profile.refHeight)
                put("preferredBackend", profile.preferredBackend)
                put("appVersion", profile.appVersion)
                put("notes", profile.notes)
                if (profile.referenceImageUri != null) {
                    put("referenceImageUri", profile.referenceImageUri)
                } else {
                    putNull("referenceImageUri")
                }
            }
            db.insertWithOnConflict("profiles", null, values, SQLiteDatabase.CONFLICT_REPLACE)
        }

        private fun upsertSensitivityInternal(db: SQLiteDatabase, sensitivity: SensitivityEntity) {
            val values = ContentValues().apply {
                put("profileId", sensitivity.profileId)
                put("x", sensitivity.x)
                put("y", sensitivity.y)
                put("invertX", if (sensitivity.invertX) 1 else 0)
                put("invertY", if (sensitivity.invertY) 1 else 0)
                put("smoothing", sensitivity.smoothing)
            }
            db.insertWithOnConflict("sensitivity", null, values, SQLiteDatabase.CONFLICT_REPLACE)
        }

        private fun insertControlInternal(db: SQLiteDatabase, ctrl: ControlEntity) {
            val values = ContentValues().apply {
                put("uid", ctrl.uid)
                put("controlId", ctrl.controlId)
                put("profileId", ctrl.profileId)
                put("name", ctrl.name)
                put("controlType", ctrl.controlType)
                put("inputDevice", ctrl.inputDevice)
                put("inputCode", ctrl.inputCode)
                put("actionType", ctrl.actionType)
                put("x", ctrl.x)
                put("y", ctrl.y)
                put("width", ctrl.width)
                put("height", ctrl.height)
                put("enabled", if (ctrl.enabled) 1 else 0)
                put("holdBehavior", ctrl.holdBehavior)
                put("sensitivityMultiplier", ctrl.sensitivityMultiplier)
                if (ctrl.groupId != null) {
                    put("groupId", ctrl.groupId)
                } else {
                    putNull("groupId")
                }
                put("runtimeRequirement", ctrl.runtimeRequirement)
            }
            db.insertWithOnConflict("controls", null, values, SQLiteDatabase.CONFLICT_REPLACE)
        }

        private fun queryProfilesWithDetails(
            db: SQLiteDatabase,
            selection: String?,
            selectionArgs: Array<String>?,
            limit: String? = null,
        ): List<ProfileWithDetails> {
            val profiles = mutableListOf<ProfileEntity>()
            db.query(
                "profiles",
                null,
                selection,
                selectionArgs,
                null,
                null,
                "updatedAt DESC",
                limit,
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    profiles += cursor.toProfileEntity()
                }
            }
            if (profiles.isEmpty()) return emptyList()

            return profiles.map { profile ->
                val controls = mutableListOf<ControlEntity>()
                db.query(
                    "controls",
                    null,
                    "profileId = ?",
                    arrayOf(profile.id),
                    null,
                    null,
                    null,
                ).use { cursor ->
                    while (cursor.moveToNext()) {
                        controls += cursor.toControlEntity()
                    }
                }
                val sensitivity = db.query(
                    "sensitivity",
                    null,
                    "profileId = ?",
                    arrayOf(profile.id),
                    null,
                    null,
                    null,
                    "1",
                ).use { cursor ->
                    if (cursor.moveToFirst()) cursor.toSensitivityEntity() else null
                }
                ProfileWithDetails(
                    profile = profile,
                    controls = controls,
                    sensitivity = sensitivity,
                )
            }
        }
    }

    private inner class SqliteGameDao : GameDao {
        override fun observeGames(): Flow<List<GameEntity>> =
            gamesRevision.map {
                withContext(Dispatchers.IO) {
                    synchronized(dbLock) {
                        val result = mutableListOf<GameEntity>()
                        openHelper.readableDatabase.query(
                            "games",
                            null,
                            null,
                            null,
                            null,
                            null,
                            "gameName ASC",
                        ).use { cursor ->
                            while (cursor.moveToNext()) {
                                result += GameEntity(
                                    packageName = cursor.getString(cursor.getColumnIndexOrThrow("packageName")),
                                    gameName = cursor.getString(cursor.getColumnIndexOrThrow("gameName")),
                                    iconReference = cursor.getString(cursor.getColumnIndexOrThrow("iconReference")),
                                    lastSeenAt = cursor.getLong(cursor.getColumnIndexOrThrow("lastSeenAt")),
                                )
                            }
                        }
                        result
                    }
                }
            }

        override suspend fun upsertGames(games: List<GameEntity>) {
            if (games.isEmpty()) return
            withContext(Dispatchers.IO) {
                synchronized(dbLock) {
                    val db = openHelper.writableDatabase
                    db.beginTransaction()
                    try {
                        games.forEach { upsertGameInternal(db, it) }
                        db.setTransactionSuccessful()
                    } finally {
                        db.endTransaction()
                    }
                }
                gamesRevision.update { it + 1L }
            }
        }

        override suspend fun upsertGame(game: GameEntity) {
            withContext(Dispatchers.IO) {
                synchronized(dbLock) {
                    upsertGameInternal(openHelper.writableDatabase, game)
                }
                gamesRevision.update { it + 1L }
            }
        }

        private fun upsertGameInternal(db: SQLiteDatabase, game: GameEntity) {
            val values = ContentValues().apply {
                put("packageName", game.packageName)
                put("gameName", game.gameName)
                put("iconReference", game.iconReference)
                put("lastSeenAt", game.lastSeenAt)
            }
            db.insertWithOnConflict("games", null, values, SQLiteDatabase.CONFLICT_REPLACE)
        }
    }

    private inner class SqliteDeviceSnapshotDao : DeviceSnapshotDao {
        override fun observeSnapshots(): Flow<List<DeviceSnapshotEntity>> =
            snapshotsRevision.map {
                withContext(Dispatchers.IO) {
                    synchronized(dbLock) {
                        val result = mutableListOf<DeviceSnapshotEntity>()
                        openHelper.readableDatabase.query(
                            "device_snapshots",
                            null,
                            null,
                            null,
                            null,
                            null,
                            "lastDetectedAt DESC",
                            "50",
                        ).use { cursor ->
                            while (cursor.moveToNext()) {
                                result += DeviceSnapshotEntity(
                                    descriptorHash = cursor.getString(cursor.getColumnIndexOrThrow("descriptorHash")),
                                    displayName = cursor.getString(cursor.getColumnIndexOrThrow("displayName")),
                                    sources = cursor.getString(cursor.getColumnIndexOrThrow("sources")),
                                    capabilities = cursor.getString(cursor.getColumnIndexOrThrow("capabilities")),
                                    lastDetectedAt = cursor.getLong(cursor.getColumnIndexOrThrow("lastDetectedAt")),
                                )
                            }
                        }
                        result
                    }
                }
            }

        override suspend fun upsertSnapshot(snapshot: DeviceSnapshotEntity) {
            withContext(Dispatchers.IO) {
                synchronized(dbLock) {
                    val values = ContentValues().apply {
                        put("descriptorHash", snapshot.descriptorHash)
                        put("displayName", snapshot.displayName)
                        put("sources", snapshot.sources)
                        put("capabilities", snapshot.capabilities)
                        put("lastDetectedAt", snapshot.lastDetectedAt)
                    }
                    openHelper.writableDatabase.insertWithOnConflict(
                        "device_snapshots",
                        null,
                        values,
                        SQLiteDatabase.CONFLICT_REPLACE,
                    )
                }
                snapshotsRevision.update { it + 1L }
            }
        }
    }

    private inner class SqliteSessionDao : SessionDao {
        override fun observeRecentSessions(): Flow<List<SessionEntity>> =
            sessionsRevision.map {
                withContext(Dispatchers.IO) {
                    synchronized(dbLock) {
                        val result = mutableListOf<SessionEntity>()
                        openHelper.readableDatabase.query(
                            "sessions",
                            null,
                            null,
                            null,
                            null,
                            null,
                            "startedAt DESC",
                            "30",
                        ).use { cursor ->
                            while (cursor.moveToNext()) {
                                val endedIdx = cursor.getColumnIndexOrThrow("endedAt")
                                result += SessionEntity(
                                    id = cursor.getLong(cursor.getColumnIndexOrThrow("id")),
                                    gamePackage = cursor.getString(cursor.getColumnIndexOrThrow("gamePackage")),
                                    profileId = cursor.getString(cursor.getColumnIndexOrThrow("profileId")),
                                    startedAt = cursor.getLong(cursor.getColumnIndexOrThrow("startedAt")),
                                    endedAt = if (cursor.isNull(endedIdx)) null else cursor.getLong(endedIdx),
                                    status = cursor.getString(cursor.getColumnIndexOrThrow("status")),
                                )
                            }
                        }
                        result
                    }
                }
            }

        override suspend fun insertSession(session: SessionEntity): Long =
            withContext(Dispatchers.IO) {
                val insertedId = synchronized(dbLock) {
                    val values = ContentValues().apply {
                        if (session.id != 0L) {
                            put("id", session.id)
                        }
                        put("gamePackage", session.gamePackage)
                        put("profileId", session.profileId)
                        put("startedAt", session.startedAt)
                        if (session.endedAt != null) {
                            put("endedAt", session.endedAt)
                        } else {
                            putNull("endedAt")
                        }
                        put("status", session.status)
                    }
                    openHelper.writableDatabase.insertWithOnConflict(
                        "sessions",
                        null,
                        values,
                        SQLiteDatabase.CONFLICT_REPLACE,
                    )
                }
                sessionsRevision.update { it + 1L }
                insertedId
            }

        override suspend fun endSession(sessionId: Long, endedAt: Long, status: String) {
            withContext(Dispatchers.IO) {
                synchronized(dbLock) {
                    val values = ContentValues().apply {
                        put("endedAt", endedAt)
                        put("status", status)
                    }
                    openHelper.writableDatabase.update(
                        "sessions",
                        values,
                        "id = ?",
                        arrayOf(sessionId.toString()),
                    )
                }
                sessionsRevision.update { it + 1L }
            }
        }
    }

    private class NovaSqliteHelper(context: Context) :
        SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

        override fun onConfigure(db: SQLiteDatabase) {
            super.onConfigure(db)
            db.setForeignKeyConstraintsEnabled(true)
        }

        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS games (
                    packageName TEXT NOT NULL PRIMARY KEY,
                    gameName TEXT NOT NULL,
                    iconReference TEXT NOT NULL,
                    lastSeenAt INTEGER NOT NULL
                )
                """.trimIndent(),
            )
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_games_packageName ON games (packageName)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS profiles (
                    id TEXT NOT NULL PRIMARY KEY,
                    gamePackageName TEXT NOT NULL,
                    gameName TEXT NOT NULL,
                    profileName TEXT NOT NULL,
                    schemaVersion INTEGER NOT NULL,
                    createdAt TEXT NOT NULL,
                    updatedAt TEXT NOT NULL,
                    isDefault INTEGER NOT NULL,
                    orientation TEXT NOT NULL,
                    refWidth INTEGER NOT NULL,
                    refHeight INTEGER NOT NULL,
                    preferredBackend TEXT NOT NULL,
                    appVersion TEXT NOT NULL,
                    notes TEXT NOT NULL,
                    referenceImageUri TEXT
                )
                """.trimIndent(),
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS index_profiles_gamePackageName ON profiles (gamePackageName)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_profiles_updatedAt ON profiles (updatedAt)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS controls (
                    uid TEXT NOT NULL PRIMARY KEY,
                    controlId TEXT NOT NULL,
                    profileId TEXT NOT NULL,
                    name TEXT NOT NULL,
                    controlType TEXT NOT NULL,
                    inputDevice TEXT NOT NULL,
                    inputCode TEXT NOT NULL,
                    actionType TEXT NOT NULL,
                    x REAL NOT NULL,
                    y REAL NOT NULL,
                    width REAL NOT NULL,
                    height REAL NOT NULL,
                    enabled INTEGER NOT NULL,
                    holdBehavior TEXT NOT NULL,
                    sensitivityMultiplier REAL NOT NULL,
                    groupId TEXT,
                    runtimeRequirement TEXT NOT NULL,
                    FOREIGN KEY(profileId) REFERENCES profiles(id) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent(),
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS index_controls_profileId ON controls (profileId)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS sensitivity (
                    profileId TEXT NOT NULL PRIMARY KEY,
                    x REAL NOT NULL,
                    y REAL NOT NULL,
                    invertX INTEGER NOT NULL,
                    invertY INTEGER NOT NULL,
                    smoothing REAL NOT NULL,
                    FOREIGN KEY(profileId) REFERENCES profiles(id) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent(),
            )
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_sensitivity_profileId ON sensitivity (profileId)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS device_snapshots (
                    descriptorHash TEXT NOT NULL PRIMARY KEY,
                    displayName TEXT NOT NULL,
                    sources TEXT NOT NULL,
                    capabilities TEXT NOT NULL,
                    lastDetectedAt INTEGER NOT NULL
                )
                """.trimIndent(),
            )

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS sessions (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    gamePackage TEXT NOT NULL,
                    profileId TEXT NOT NULL,
                    startedAt INTEGER NOT NULL,
                    endedAt INTEGER,
                    status TEXT NOT NULL
                )
                """.trimIndent(),
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS index_sessions_profileId ON sessions (profileId)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_sessions_startedAt ON sessions (startedAt)")
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
            onCreate(db)
        }
    }

    companion object {
        private const val DATABASE_NAME = "nova_keymapper.db"
        private const val DATABASE_VERSION = 1

        @Volatile
        private var instance: NovaDatabase? = null

        fun getInstance(context: Context): NovaDatabase =
            instance ?: synchronized(this) {
                instance ?: NovaDatabase(context.applicationContext).also { instance = it }
            }
    }
}

private fun Cursor.toProfileEntity(): ProfileEntity {
    val refImgIdx = getColumnIndexOrThrow("referenceImageUri")
    return ProfileEntity(
        id = getString(getColumnIndexOrThrow("id")),
        gamePackageName = getString(getColumnIndexOrThrow("gamePackageName")),
        gameName = getString(getColumnIndexOrThrow("gameName")),
        profileName = getString(getColumnIndexOrThrow("profileName")),
        schemaVersion = getInt(getColumnIndexOrThrow("schemaVersion")),
        createdAt = getString(getColumnIndexOrThrow("createdAt")),
        updatedAt = getString(getColumnIndexOrThrow("updatedAt")),
        isDefault = getInt(getColumnIndexOrThrow("isDefault")) != 0,
        orientation = getString(getColumnIndexOrThrow("orientation")),
        refWidth = getInt(getColumnIndexOrThrow("refWidth")),
        refHeight = getInt(getColumnIndexOrThrow("refHeight")),
        preferredBackend = getString(getColumnIndexOrThrow("preferredBackend")),
        appVersion = getString(getColumnIndexOrThrow("appVersion")),
        notes = getString(getColumnIndexOrThrow("notes")),
        referenceImageUri = if (isNull(refImgIdx)) null else getString(refImgIdx),
    )
}

private fun Cursor.toControlEntity(): ControlEntity {
    val groupIdx = getColumnIndexOrThrow("groupId")
    return ControlEntity(
        uid = getString(getColumnIndexOrThrow("uid")),
        controlId = getString(getColumnIndexOrThrow("controlId")),
        profileId = getString(getColumnIndexOrThrow("profileId")),
        name = getString(getColumnIndexOrThrow("name")),
        controlType = getString(getColumnIndexOrThrow("controlType")),
        inputDevice = getString(getColumnIndexOrThrow("inputDevice")),
        inputCode = getString(getColumnIndexOrThrow("inputCode")),
        actionType = getString(getColumnIndexOrThrow("actionType")),
        x = getFloat(getColumnIndexOrThrow("x")),
        y = getFloat(getColumnIndexOrThrow("y")),
        width = getFloat(getColumnIndexOrThrow("width")),
        height = getFloat(getColumnIndexOrThrow("height")),
        enabled = getInt(getColumnIndexOrThrow("enabled")) != 0,
        holdBehavior = getString(getColumnIndexOrThrow("holdBehavior")),
        sensitivityMultiplier = getFloat(getColumnIndexOrThrow("sensitivityMultiplier")),
        groupId = if (isNull(groupIdx)) null else getString(groupIdx),
        runtimeRequirement = getString(getColumnIndexOrThrow("runtimeRequirement")),
    )
}

private fun Cursor.toSensitivityEntity(): SensitivityEntity = SensitivityEntity(
    profileId = getString(getColumnIndexOrThrow("profileId")),
    x = getFloat(getColumnIndexOrThrow("x")),
    y = getFloat(getColumnIndexOrThrow("y")),
    invertX = getInt(getColumnIndexOrThrow("invertX")) != 0,
    invertY = getInt(getColumnIndexOrThrow("invertY")) != 0,
    smoothing = getFloat(getColumnIndexOrThrow("smoothing")),
)
