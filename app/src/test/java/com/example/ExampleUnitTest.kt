package com.example

import com.example.core.datastore.PointerCurveMode
import com.example.core.model.CoordinateNormalizer
import com.example.feature.mapper.ControlBehaviorSpec
import com.example.feature.mapper.ControlTriggerType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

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
    fun `pointer curve modes enforce deadzone and monotonic output`() {
        assertEquals(0f, PointerCurveMode.LINEAR.evaluate(0.03f, deadzone = 0.05f), 0.0001f)
        assertEquals(1f, PointerCurveMode.PRECISION.evaluate(1.0f, deadzone = 0.05f), 0.0001f)
        assertEquals(-1f, PointerCurveMode.FAST_FLICK.evaluate(-1.0f, deadzone = 0.05f), 0.0001f)
        val midPrecision = PointerCurveMode.PRECISION.evaluate(0.5f, deadzone = 0.0f)
        val midLinear = PointerCurveMode.LINEAR.evaluate(0.5f, deadzone = 0.0f)
        val midFast = PointerCurveMode.FAST_FLICK.evaluate(0.5f, deadzone = 0.0f)
        assertTrue(midPrecision < midLinear)
        assertTrue(midLinear < midFast)
    }

    @Test
    fun `control behavior spec encodes flags and enforces ergonomic timing floor`() {
        val spec = ControlBehaviorSpec(
            triggerType = ControlTriggerType.RAPID_TAP,
            tapDurationMs = 5,
            tapIntervalMs = 80,
            resetViewFinger = true,
            resetJoystick = false,
            switchMouseDisplay = true,
        )
        val wire = spec.encode()
        val parsed = ControlBehaviorSpec.decode(wire)
        assertEquals(ControlTriggerType.RAPID_TAP, parsed.triggerType)
        assertEquals(ControlBehaviorSpec.MIN_SAFE_MS, parsed.tapDurationMs)
        assertEquals(80, parsed.tapIntervalMs)
        assertTrue(parsed.resetViewFinger)
        assertFalse(parsed.resetJoystick)
        assertTrue(parsed.switchMouseDisplay)
    }
}
