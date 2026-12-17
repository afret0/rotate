package com.afreto.rotate

import org.junit.Assert.assertEquals
import org.junit.Test

class ForceLockTest {
    @Test
    fun wmCommandContract() {
        assertEquals(
            listOf("wm", "set-ignore-orientation-request", "true"),
            ForceLock.wmCommand(true))
        assertEquals(
            listOf("wm", "set-ignore-orientation-request", "false"),
            ForceLock.wmCommand(false))
    }
}