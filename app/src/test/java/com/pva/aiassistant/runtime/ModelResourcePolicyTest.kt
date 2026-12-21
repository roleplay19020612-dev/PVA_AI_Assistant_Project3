package com.pva.aiassistant.runtime

import org.junit.Assert.*
import org.junit.Test

class ModelResourcePolicyTest {
    @Test fun blocksLowMemoryAndHeat() {
        assertFalse(ModelResourcePolicy.evaluate(ModelResourcePolicy.DeviceSnapshot(700, 5000, 0), 8).allowLoad)
        assertFalse(ModelResourcePolicy.evaluate(ModelResourcePolicy.DeviceSnapshot(4000, 5000, 4), 8).allowLoad)
    }
    @Test fun allowsConservativeProfile() {
        val result = ModelResourcePolicy.evaluate(ModelResourcePolicy.DeviceSnapshot(2200, 4000, 1), 8)
        assertTrue(result.allowLoad)
        assertEquals(1024, result.maxContextTokens)
        assertTrue(result.recommendedThreads in 2..4)
    }
}
