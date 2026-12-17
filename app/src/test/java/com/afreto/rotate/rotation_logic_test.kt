package com.afreto.rotate

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RotationLogicTest {
    @Test
    fun cycleOrder() {
        assertEquals(RotationMode.LANDSCAPE, RotationLogic.nextMode(RotationMode.AUTO))
        assertEquals(RotationMode.PORTRAIT, RotationLogic.nextMode(RotationMode.LANDSCAPE))
        assertEquals(RotationMode.AUTO, RotationLogic.nextMode(RotationMode.PORTRAIT))
    }

    @Test
    fun tileCycleSkipsAuto() {
        assertEquals(RotationMode.PORTRAIT, RotationLogic.nextTileMode(RotationMode.LANDSCAPE))
        assertEquals(RotationMode.LANDSCAPE, RotationLogic.nextTileMode(RotationMode.PORTRAIT))
        assertEquals(RotationMode.LANDSCAPE, RotationLogic.nextTileMode(RotationMode.AUTO))
    }

    @Test
    fun flippedStaysInFamily() {
        assertEquals(8, RotationLogic.flipped(0))
        assertEquals(0, RotationLogic.flipped(8))
        assertEquals(9, RotationLogic.flipped(1))
        assertEquals(1, RotationLogic.flipped(9))
    }

    @Test
    fun autoWinsOverUserRotation() {
        for (rotation in 0..3) {
            assertEquals(RotationMode.AUTO, RotationLogic.modeFromSystem(true, rotation))
        }
    }

    @Test
    fun lockedRotationFamilies() {
        assertEquals(RotationMode.LANDSCAPE, RotationLogic.modeFromSystem(false, 0))
        assertEquals(RotationMode.LANDSCAPE, RotationLogic.modeFromSystem(false, 8))
        assertEquals(RotationMode.PORTRAIT, RotationLogic.modeFromSystem(false, 1))
        assertEquals(RotationMode.PORTRAIT, RotationLogic.modeFromSystem(false, 9))
    }

    @Test
    fun targetRotationUsesPrefs() {
        val prefs = DirectionPrefs(8, 9)
        assertNull(RotationLogic.targetRotation(RotationMode.AUTO, prefs))
        assertEquals(8, RotationLogic.targetRotation(RotationMode.LANDSCAPE, prefs))
        assertEquals(9, RotationLogic.targetRotation(RotationMode.PORTRAIT, prefs))
    }

    @Test
    fun effectiveLastFallsBackToConfigured() {
        assertNull(RotationLogic.effectiveLast(0, null, DirectionPrefs.LANDSCAPE_VALUES))
        assertNull(RotationLogic.effectiveLast(0, 0, DirectionPrefs.LANDSCAPE_VALUES))
        assertNull(RotationLogic.effectiveLast(0, 1, DirectionPrefs.LANDSCAPE_VALUES))
        assertEquals(8, RotationLogic.effectiveLast(0, 8, DirectionPrefs.LANDSCAPE_VALUES))
        assertEquals(0, RotationLogic.effectiveLast(8, 0, DirectionPrefs.LANDSCAPE_VALUES))
        assertEquals(9, RotationLogic.effectiveLast(1, 9, DirectionPrefs.PORTRAIT_VALUES))
        assertNull(RotationLogic.effectiveLast(1, 8, DirectionPrefs.PORTRAIT_VALUES))
    }

    @Test
    fun defaultDirections() {
        assertEquals(0, DirectionPrefs.DEFAULT.landscape)
        assertEquals(1, DirectionPrefs.DEFAULT.portrait)
        assertNull(RotationLogic.targetRotation(RotationMode.AUTO, DirectionPrefs.DEFAULT))
        assertEquals(0, RotationLogic.targetRotation(RotationMode.LANDSCAPE, DirectionPrefs.DEFAULT))
        assertEquals(1, RotationLogic.targetRotation(RotationMode.PORTRAIT, DirectionPrefs.DEFAULT))
    }
}