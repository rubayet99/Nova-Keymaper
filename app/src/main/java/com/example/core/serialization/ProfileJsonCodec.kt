package com.example.core.serialization

import com.example.core.model.ActionType
import com.example.core.model.ControlMapping
import com.example.core.model.ControlType
import com.example.core.model.DisplayReference
import com.example.core.model.InputSourceType
import com.example.core.model.KeymapProfile
import com.example.core.model.SensitivitySettings
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Strict Shared JSON Profile Contract v1 encoder & validator (Master Spec Section 11).
 * Shared by both NOVA KEYMAPPER Android and NOVA KEYMAPPER PC.
 */
object ProfileJsonCodec {
    const val SUPPORTED_SCHEMA_VERSION = 1
    const val MAX_FILE_BYTES = 2 * 1024 * 1024 // 2 MB
    const val MAX_CONTROLS = 500
    const val MAX_NAME_LENGTH = 120
    const val MAX_NOTES_LENGTH = 1000
    const val MIN_SENSITIVITY = 0.1f
    const val MAX_SENSITIVITY = 10.0f

    private val ALLOWED_BACKENDS = setOf("auto", "native", "accessibility", "shizuku", "root")
    private val ALLOWED_ORIENTATIONS = setOf("landscape", "portrait")
    private val FORBIDDEN_EXECUTABLE_KEYS = setOf(
        "script", "shell", "command", "cmd", "exec", "macroscript",
        "shellcommand", "dex", "binary", "payload", "eval",
    )

    sealed interface ParseResult {
        data class Success(
            val profile: KeymapProfile,
            val warnings: List<String>,
        ) : ParseResult

        data class Failure(
            val errors: List<String>,
        ) : ParseResult
    }

    fun nowIsoUtc(): String {
        val formatter = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        formatter.timeZone = TimeZone.getTimeZone("UTC")
        return formatter.format(Date())
    }

    fun encode(profile: KeymapProfile): String {
        val root = JSONObject()
        root.put("schemaVersion", SUPPORTED_SCHEMA_VERSION)
        root.put("profileId", profile.profileId)
        root.put("profileName", profile.profileName.take(MAX_NAME_LENGTH))
        root.put("createdAt", profile.createdAt.ifBlank { nowIsoUtc() })
        root.put("updatedAt", profile.updatedAt.ifBlank { nowIsoUtc() })

        val game = JSONObject().apply {
            put("name", profile.gameName.take(MAX_NAME_LENGTH))
            put("packageName", profile.gamePackageName.take(200))
        }
        root.put("game", game)

        val displayRef = JSONObject().apply {
            put("orientation", profile.displayReference.orientation)
            put("width", profile.displayReference.width)
            put("height", profile.displayReference.height)
            put("coordinateSpace", "normalized")
        }
        root.put("displayReference", displayRef)

        root.put("preferredBackend", profile.preferredBackend.ifBlank { "auto" })

        val sensitivity = JSONObject().apply {
            put("x", profile.sensitivity.x.coerceIn(MIN_SENSITIVITY, MAX_SENSITIVITY).toDouble())
            put("y", profile.sensitivity.y.coerceIn(MIN_SENSITIVITY, MAX_SENSITIVITY).toDouble())
            put("invertX", profile.sensitivity.invertX)
            put("invertY", profile.sensitivity.invertY)
            put("smoothing", profile.sensitivity.smoothing.coerceIn(0f, 1f).toDouble())
        }
        root.put("sensitivity", sensitivity)

        val controlsArray = JSONArray()
        profile.controls.take(MAX_CONTROLS).forEach { ctrl ->
            val ctrlObj = JSONObject().apply {
                put("id", ctrl.id)
                put("name", ctrl.name.take(MAX_NAME_LENGTH))
                put("type", ctrl.type.wireValue)
                put(
                    "input",
                    JSONObject().apply {
                        put("device", ctrl.inputDevice.wireValue)
                        put("code", ctrl.inputCode)
                    },
                )
                put(
                    "action",
                    JSONObject().apply {
                        put("type", ctrl.actionType.wireValue)
                        put("target", ctrl.actionType.targetWire)
                    },
                )
                put(
                    "position",
                    JSONObject().apply {
                        put("x", ctrl.x.coerceIn(0f, 1f).toDouble())
                        put("y", ctrl.y.coerceIn(0f, 1f).toDouble())
                    },
                )
                put(
                    "size",
                    JSONObject().apply {
                        put("width", ctrl.width.coerceIn(0.01f, 1f).toDouble())
                        put("height", ctrl.height.coerceIn(0.01f, 1f).toDouble())
                    },
                )
                put("enabled", ctrl.enabled)
                put("holdBehavior", ctrl.holdBehavior)
                put("sensitivityMultiplier", ctrl.sensitivityMultiplier.coerceIn(0.1f, 5.0f).toDouble())
                if (!ctrl.groupId.isNullOrBlank()) {
                    put("groupId", ctrl.groupId)
                }
                put("runtimeRequirement", ctrl.runtimeRequirement)
            }
            controlsArray.put(ctrlObj)
        }
        root.put("controls", controlsArray)

        val metadata = JSONObject().apply {
            put("appVersion", profile.appVersion.ifBlank { "1.0.0" })
            put("notes", profile.notes.take(MAX_NOTES_LENGTH))
        }
        root.put("metadata", metadata)

        return root.toString(2)
    }

    fun decode(rawJson: String): ParseResult {
        val byteSize = rawJson.toByteArray(Charsets.UTF_8).size
        if (byteSize == 0) {
            return ParseResult.Failure(listOf("Profile JSON file is empty."))
        }
        if (byteSize > MAX_FILE_BYTES) {
            return ParseResult.Failure(
                listOf("Profile file exceeds maximum allowed size of 2 MB ($byteSize bytes)."),
            )
        }

        val root = try {
            JSONObject(rawJson)
        } catch (e: Exception) {
            return ParseResult.Failure(listOf("Malformed JSON syntax: ${e.message ?: "parse error"}"))
        }

        val errors = mutableListOf<String>()
        val warnings = mutableListOf<String>()

        // Security check: reject any executable/script payload keys anywhere in tree
        scanForForbiddenKeys(root, "", errors)
        if (errors.isNotEmpty()) {
            return ParseResult.Failure(errors)
        }

        // Schema version validation
        if (!root.has("schemaVersion")) {
            errors += "Missing required field: schemaVersion."
        } else {
            val schemaVersion = root.optInt("schemaVersion", -1)
            if (schemaVersion != SUPPORTED_SCHEMA_VERSION) {
                errors += "Unsupported schemaVersion: $schemaVersion. This build supports schemaVersion $SUPPORTED_SCHEMA_VERSION."
            }
        }

        val profileId = root.optString("profileId", "").trim()
        if (profileId.isEmpty() || profileId.length > MAX_NAME_LENGTH) {
            errors += "profileId must be a non-empty string up to $MAX_NAME_LENGTH characters."
        }

        val profileName = root.optString("profileName", "").trim()
        if (profileName.isEmpty() || profileName.length > MAX_NAME_LENGTH) {
            errors += "profileName must be a non-empty string up to $MAX_NAME_LENGTH characters."
        }

        val createdAt = root.optString("createdAt", "").trim().ifEmpty {
            warnings += "createdAt was missing; defaulted to current UTC timestamp."
            nowIsoUtc()
        }
        val updatedAt = root.optString("updatedAt", "").trim().ifEmpty {
            warnings += "updatedAt was missing; defaulted to current UTC timestamp."
            nowIsoUtc()
        }

        // Game object
        val gameObj = root.optJSONObject("game")
        val gameName = gameObj?.optString("name", "")?.trim().orEmpty().ifEmpty { "Generic Profile" }
        val gamePackage = gameObj?.optString("packageName", "")?.trim().orEmpty()
        if (gameObj == null) {
            warnings += "Missing 'game' object; imported as a generic profile."
        } else if (gamePackage.isEmpty()) {
            warnings += "No game packageName specified; treated as a generic profile."
        }

        // Display reference
        val displayObj = root.optJSONObject("displayReference")
        val orientation = displayObj?.optString("orientation", "landscape")?.lowercase(Locale.US) ?: "landscape"
        if (orientation !in ALLOWED_ORIENTATIONS) {
            errors += "Invalid displayReference.orientation '$orientation'. Expected 'landscape' or 'portrait'."
        }
        val coordSpace = displayObj?.optString("coordinateSpace", "normalized")?.lowercase(Locale.US) ?: "normalized"
        if (coordSpace != "normalized") {
            errors += "Unsupported coordinateSpace '$coordSpace'. Only 'normalized' coordinates are supported in v1."
        }
        val refWidth = displayObj?.optInt("width", 2400)?.takeIf { it > 0 } ?: 2400
        val refHeight = displayObj?.optInt("height", 1080)?.takeIf { it > 0 } ?: 1080

        val preferredBackend = root.optString("preferredBackend", "auto").lowercase(Locale.US)
        if (preferredBackend !in ALLOWED_BACKENDS) {
            warnings += "Unknown preferredBackend '$preferredBackend'; falling back to 'auto'."
        }

        // Sensitivity validation
        val sensObj = root.optJSONObject("sensitivity")
        val sensX = sensObj?.optDouble("x", 1.0) ?: 1.0
        val sensY = sensObj?.optDouble("y", 1.0) ?: 1.0
        val smoothing = sensObj?.optDouble("smoothing", 0.0) ?: 0.0
        if (!sensX.isFinite() || sensX < MIN_SENSITIVITY || sensX > MAX_SENSITIVITY) {
            errors += "sensitivity.x ($sensX) out of valid range [$MIN_SENSITIVITY, $MAX_SENSITIVITY]."
        }
        if (!sensY.isFinite() || sensY < MIN_SENSITIVITY || sensY > MAX_SENSITIVITY) {
            errors += "sensitivity.y ($sensY) out of valid range [$MIN_SENSITIVITY, $MAX_SENSITIVITY]."
        }
        if (!smoothing.isFinite() || smoothing < 0.0 || smoothing > 1.0) {
            errors += "sensitivity.smoothing ($smoothing) must be within [0.0, 1.0]."
        }
        val sensitivity = SensitivitySettings(
            x = sensX.toFloat().coerceIn(MIN_SENSITIVITY, MAX_SENSITIVITY),
            y = sensY.toFloat().coerceIn(MIN_SENSITIVITY, MAX_SENSITIVITY),
            invertX = sensObj?.optBoolean("invertX", false) ?: false,
            invertY = sensObj?.optBoolean("invertY", false) ?: false,
            smoothing = smoothing.toFloat().coerceIn(0f, 1f),
        )

        // Controls validation
        val controlsArray = root.optJSONArray("controls") ?: JSONArray()
        if (controlsArray.length() > MAX_CONTROLS) {
            errors += "Profile has ${controlsArray.length()} controls, exceeding the v1 limit of $MAX_CONTROLS."
        }

        val seenIds = HashSet<String>()
        val parsedControls = mutableListOf<ControlMapping>()

        val count = minOf(controlsArray.length(), MAX_CONTROLS)
        for (i in 0 until count) {
            val item = controlsArray.optJSONObject(i)
            if (item == null) {
                errors += "controls[$i] must be a JSON object."
                continue
            }
            val id = item.optString("id", "").trim()
            if (id.isEmpty()) {
                errors += "controls[$i].id is required."
                continue
            }
            if (!seenIds.add(id)) {
                errors += "Duplicate control id '$id' detected."
                continue
            }

            val ctrlName = item.optString("name", id).trim().take(MAX_NAME_LENGTH)
            val typeWire = item.optString("type", "")
            val ctrlType = ControlType.fromWire(typeWire)
            if (ctrlType == null) {
                errors += "controls[$i] ('$id') has unsupported control type '$typeWire'."
                continue
            }

            val inputObj = item.optJSONObject("input")
            val deviceWire = inputObj?.optString("device", "keyboard") ?: "keyboard"
            val inputDevice = InputSourceType.fromWire(deviceWire)
            val inputCode = inputObj?.optString("code", "UNBOUND")?.trim().orEmpty().ifEmpty { "UNBOUND" }

            val actionObj = item.optJSONObject("action")
            val actionWire = actionObj?.optString("type", ctrlType.defaultAction.wireValue) ?: ctrlType.defaultAction.wireValue
            val actionType = ActionType.fromWire(actionWire)
            if (actionType == null) {
                errors += "controls[$i] ('$id') has unsupported action type '$actionWire'."
                continue
            }

            val posObj = item.optJSONObject("position")
            val posX = posObj?.optDouble("x", Double.NaN) ?: Double.NaN
            val posY = posObj?.optDouble("y", Double.NaN) ?: Double.NaN
            if (!posX.isFinite() || posX < 0.0 || posX > 1.0 || !posY.isFinite() || posY < 0.0 || posY > 1.0) {
                errors += "controls[$i] ('$id') position ($posX, $posY) must be finite numbers in [0.0, 1.0]."
                continue
            }

            val sizeObj = item.optJSONObject("size")
            val width = sizeObj?.optDouble("width", ctrlType.defaultSize.toDouble()) ?: ctrlType.defaultSize.toDouble()
            val height = sizeObj?.optDouble("height", ctrlType.defaultSize.toDouble()) ?: ctrlType.defaultSize.toDouble()
            if (!width.isFinite() || width <= 0.0 || width > 1.0 || !height.isFinite() || height <= 0.0 || height > 1.0) {
                errors += "controls[$i] ('$id') size ($width x $height) must be finite numbers in (0.0, 1.0]."
                continue
            }

            val mult = item.optDouble("sensitivityMultiplier", 1.0)
            if (!mult.isFinite() || mult < 0.1 || mult > 5.0) {
                errors += "controls[$i] ('$id') sensitivityMultiplier ($mult) out of range [0.1, 5.0]."
                continue
            }

            if (actionType == ActionType.CAMERA_LOOK_EXPERIMENTAL) {
                warnings += "Control '$ctrlName' uses experimental camera_look action and requires a verified privileged relative-pointer backend."
            }

            parsedControls += ControlMapping(
                id = id,
                name = ctrlName,
                type = ctrlType,
                inputDevice = inputDevice,
                inputCode = inputCode,
                actionType = actionType,
                x = posX.toFloat(),
                y = posY.toFloat(),
                width = width.toFloat(),
                height = height.toFloat(),
                enabled = item.optBoolean("enabled", true),
                holdBehavior = item.optString("holdBehavior", "while_pressed"),
                sensitivityMultiplier = mult.toFloat(),
                groupId = item.optString("groupId", "").ifBlank { null },
                runtimeRequirement = item.optString("runtimeRequirement", ctrlType.defaultRequirement),
            )
        }

        val metaObj = root.optJSONObject("metadata")
        val appVersion = metaObj?.optString("appVersion", "1.0.0") ?: "1.0.0"
        val notes = metaObj?.optString("notes", "")?.take(MAX_NOTES_LENGTH) ?: ""

        if (errors.isNotEmpty()) {
            return ParseResult.Failure(errors)
        }

        return ParseResult.Success(
            profile = KeymapProfile(
                schemaVersion = SUPPORTED_SCHEMA_VERSION,
                profileId = profileId,
                profileName = profileName,
                createdAt = createdAt,
                updatedAt = updatedAt,
                gameName = gameName,
                gamePackageName = gamePackage,
                displayReference = DisplayReference(
                    orientation = orientation,
                    width = refWidth,
                    height = refHeight,
                    coordinateSpace = "normalized",
                ),
                preferredBackend = if (preferredBackend in ALLOWED_BACKENDS) preferredBackend else "auto",
                sensitivity = sensitivity,
                controls = parsedControls,
                appVersion = appVersion,
                notes = notes,
            ),
            warnings = warnings,
        )
    }

    private fun scanForForbiddenKeys(node: Any?, path: String, errors: MutableList<String>) {
        when (node) {
            is JSONObject -> {
                val keys = node.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val normalizedKey = key.lowercase(Locale.US)
                    if (normalizedKey in FORBIDDEN_EXECUTABLE_KEYS) {
                        errors += "Security rejection: forbidden executable field '$path.$key' is not permitted in Nova profiles."
                    } else {
                        scanForForbiddenKeys(node.opt(key), "$path.$key", errors)
                    }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    scanForForbiddenKeys(node.opt(i), "$path[$i]", errors)
                }
            }
        }
    }
}
