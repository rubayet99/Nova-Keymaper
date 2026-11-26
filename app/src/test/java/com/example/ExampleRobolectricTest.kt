package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.core.model.ActionType
import com.example.core.model.CapabilityState
import com.example.core.model.ControlMapping
import com.example.core.model.ControlType
import com.example.core.model.CoordinateNormalizer
import com.example.core.model.DisplayReference
import com.example.core.model.InputSourceType
import com.example.core.model.KeymapProfile
import com.example.core.model.SensitivitySettings
import com.example.core.serialization.ProfileJsonCodec
import com.example.input.InputEngineCoordinator
import com.example.input.backends.AccessibilityGestureBackend
import com.example.input.backends.NativeInputMonitor
import com.example.input.backends.RootBackend
import com.example.input.backends.ShizukuBackend
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name matches Nova Keymapper`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Nova Keymapper", appName)
    }

    @Test
    fun `coordinate normalization and denormalization clamp safely`() {
        assertEquals(0.5f, CoordinateNormalizer.toNormalized(540f, 1080f), 0.0001f)
        assertEquals(0f, CoordinateNormalizer.toNormalized(-20f, 1080f), 0.0001f)
        assertEquals(1f, CoordinateNormalizer.toNormalized(5000f, 1080f), 0.0001f)
        assertEquals(0f, CoordinateNormalizer.toNormalized(100f, 0f), 0.0001f)
        assertEquals(1200f, CoordinateNormalizer.toPixel(0.5f, 2400f), 0.0001f)
        assertEquals(0.25f, CoordinateNormalizer.snapNormalized(0.26f, 20), 0.0001f)
    }

    @Test
    fun `profile JSON v1 round trip preserves controls and sensitivity`() {
        val original = KeymapProfile(
            schemaVersion = 1,
            profileId = "profile_001",
            profileName = "Arena Tactical",
            createdAt = "2026-11-23T12:00:00Z",
            updatedAt = "2026-11-23T12:00:00Z",
            gameName = "Example Game",
            gamePackageName = "com.example.game",
            displayReference = DisplayReference("landscape", 2400, 1080, "normalized"),
            preferredBackend = "auto",
            sensitivity = SensitivitySettings(x = 1.5f, y = 1.25f, invertX = false, invertY = true, smoothing = 0.0f),
            controls = listOf(
                ControlMapping(
                    id = "move_forward",
                    name = "Move Forward",
                    type = ControlType.TAP_POINT,
                    inputDevice = InputSourceType.KEYBOARD,
                    inputCode = "KEY_W",
                    actionType = ActionType.HOLD,
                    x = 0.25f,
                    y = 0.75f,
                    width = 0.08f,
                    height = 0.08f,
                    enabled = true,
                ),
                ControlMapping(
                    id = "fire",
                    name = "Fire",
                    type = ControlType.MOUSE_BUTTON,
                    inputDevice = InputSourceType.MOUSE,
                    inputCode = "MOUSE_LEFT",
                    actionType = ActionType.TAP,
                    x = 0.85f,
                    y = 0.35f,
                    width = 0.07f,
                    height = 0.07f,
                    enabled = true,
                ),
            ),
            notes = "Round-trip test profile",
        )

        val encoded = ProfileJsonCodec.encode(original)
        val decoded = ProfileJsonCodec.decode(encoded)
        assertTrue("Expected decode success, got $decoded", decoded is ProfileJsonCodec.ParseResult.Success)
        val parsed = (decoded as ProfileJsonCodec.ParseResult.Success).profile
        assertEquals(original.profileId, parsed.profileId)
        assertEquals(original.profileName, parsed.profileName)
        assertEquals(original.gamePackageName, parsed.gamePackageName)
        assertEquals(2, parsed.controls.size)
        assertEquals(0.25f, parsed.controls[0].x, 0.001f)
        assertEquals(1.5f, parsed.sensitivity.x, 0.001f)
        assertEquals(true, parsed.sensitivity.invertY)
    }

    @Test
    fun `profile JSON decoder rejects duplicate IDs, bad schema, and forbidden script payloads`() {
        val duplicateIdsJson = """
            {
              "schemaVersion": 1,
              "profileId": "p_dup",
              "profileName": "Dup Test",
              "controls": [
                {"id": "c1", "name": "A", "type": "tap_or_hold", "position": {"x": 0.2, "y": 0.2}},
                {"id": "c1", "name": "B", "type": "tap_or_hold", "position": {"x": 0.4, "y": 0.4}}
              ]
            }
        """.trimIndent()
        assertTrue(ProfileJsonCodec.decode(duplicateIdsJson) is ProfileJsonCodec.ParseResult.Failure)

        val badSchemaJson = """{"schemaVersion": 99, "profileId": "p2", "profileName": "Future"}"""
        assertTrue(ProfileJsonCodec.decode(badSchemaJson) is ProfileJsonCodec.ParseResult.Failure)

        val forbiddenScriptJson = """
            {
              "schemaVersion": 1,
              "profileId": "p_sec",
              "profileName": "Bad",
              "shellCommand": "rm -rf /"
            }
        """.trimIndent()
        assertTrue(ProfileJsonCodec.decode(forbiddenScriptJson) is ProfileJsonCodec.ParseResult.Failure)

        val outOfBoundsPosJson = """
            {
              "schemaVersion": 1,
              "profileId": "p_oob",
              "profileName": "OOB",
              "controls": [
                {"id": "c1", "name": "A", "type": "tap_or_hold", "position": {"x": 1.8, "y": 0.2}}
              ]
            }
        """.trimIndent()
        assertTrue(ProfileJsonCodec.decode(outOfBoundsPosJson) is ProfileJsonCodec.ParseResult.Failure)
    }

    @Test
    fun `input engine truthfully reports capabilities without faking privileged injection`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val coordinator = InputEngineCoordinator(
            context = context,
            nativeMonitor = NativeInputMonitor(context),
            accessibilityBackend = AccessibilityGestureBackend(context),
            shizukuBackend = ShizukuBackend(context),
            rootBackend = RootBackend(),
        )
        val snapshot = coordinator.refreshAll()
        assertEquals(4, snapshot.backends.size)
        assertTrue(snapshot.backends.none { it.canPerformPrivilegedInputInjection })

        val experimentalControl = ControlMapping(
            id = "aim",
            name = "Aim",
            type = ControlType.CAMERA_LOOK_EXPERIMENTAL,
            inputDevice = InputSourceType.MOUSE,
            inputCode = "MOUSE_MOVE",
            actionType = ActionType.CAMERA_LOOK_EXPERIMENTAL,
            x = 0.5f,
            y = 0.5f,
        )
        val assessment = coordinator.assessControl(experimentalControl, snapshot)
        assertEquals(CapabilityState.UNAVAILABLE, assessment.state)
    }

    @Test
    fun `official keymap templates pass strict v1 JSON contract round trip`() {
        val templates = com.example.core.model.OfficialKeymapTemplates.allTemplates()
        assertEquals(4, templates.size)
        templates.forEach { template ->
            val json = ProfileJsonCodec.encode(template)
            val parsed = ProfileJsonCodec.decode(json)
            assertTrue("Template ${template.profileName} failed decode: $parsed", parsed is ProfileJsonCodec.ParseResult.Success)
        }
    }

    @Test
    fun `pointer curve modes enforce deadzone and monotonic output`() {
        val linear = com.example.core.datastore.PointerCurveMode.LINEAR
        val precision = com.example.core.datastore.PointerCurveMode.PRECISION
        val fast = com.example.core.datastore.PointerCurveMode.FAST_FLICK

        // Inside deadzone -> 0
        assertEquals(0f, linear.evaluate(0.03f, deadzone = 0.05f), 0.0001f)
        // Full deflection -> +/- 1
        assertEquals(1f, precision.evaluate(1.0f, deadzone = 0.05f), 0.0001f)
        assertEquals(-1f, fast.evaluate(-1.0f, deadzone = 0.05f), 0.0001f)
        // Mid-range ordering: precision < linear < fast_flick
        val midPrecision = precision.evaluate(0.5f, deadzone = 0.0f)
        val midLinear = linear.evaluate(0.5f, deadzone = 0.0f)
        val midFast = fast.evaluate(0.5f, deadzone = 0.0f)
        assertTrue(midPrecision < midLinear)
        assertTrue(midLinear < midFast)
    }

    @Test
    fun `dynamic keymap scene groupId and trigger mode round trip cleanly in JSON v1`() {
        val profile = KeymapProfile(
            schemaVersion = 1,
            profileId = "profile_scenes",
            profileName = "Multi Scene HUD",
            createdAt = "2026-11-25T10:00:00Z",
            updatedAt = "2026-11-25T10:00:00Z",
            gameName = "Arena Pro",
            gamePackageName = "com.example.arena",
            controls = listOf(
                ControlMapping(
                    id = "drive_boost",
                    name = "Boost",
                    type = ControlType.HOLD_POINT,
                    inputDevice = InputSourceType.KEYBOARD,
                    inputCode = "SHIFT_LEFT",
                    actionType = ActionType.HOLD,
                    x = 0.80f,
                    y = 0.70f,
                    holdBehavior = "toggle",
                    groupId = "Vehicle",
                ),
            ),
        )
        val encoded = ProfileJsonCodec.encode(profile)
        val decoded = ProfileJsonCodec.decode(encoded) as ProfileJsonCodec.ParseResult.Success
        val ctrl = decoded.profile.controls.single()
        assertEquals("Vehicle", ctrl.groupId)
        assertEquals("toggle", ctrl.holdBehavior)
    }

    @Test
    fun `control behavior spec encodes flags and enforces ergonomic timing floor`() {
        val spec = com.example.feature.mapper.ControlBehaviorSpec(
            triggerType = com.example.feature.mapper.ControlTriggerType.RAPID_TAP,
            tapDurationMs = 5, // Below floor -> should clamp to MIN_SAFE_MS
            tapIntervalMs = 80,
            resetViewFinger = true,
            resetJoystick = false,
            switchMouseDisplay = true,
        )
        val wire = spec.encode()
        val parsed = com.example.feature.mapper.ControlBehaviorSpec.decode(wire)
        assertEquals(com.example.feature.mapper.ControlTriggerType.RAPID_TAP, parsed.triggerType)
        assertEquals(com.example.feature.mapper.ControlBehaviorSpec.MIN_SAFE_MS, parsed.tapDurationMs)
        assertEquals(80, parsed.tapIntervalMs)
        assertTrue(parsed.resetViewFinger)
        assertTrue(!parsed.resetJoystick)
        assertTrue(parsed.switchMouseDisplay)
    }
}
