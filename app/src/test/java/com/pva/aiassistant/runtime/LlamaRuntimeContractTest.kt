package com.pva.aiassistant.runtime

import org.junit.Assert.*
import org.junit.Test

class LlamaRuntimeContractTest {
    @Test fun refusesWrongAbiAndMissingLibrary() {
        assertFalse(LlamaRuntimeContract.evaluate(true, "armeabi-v7a").supported)
        assertFalse(LlamaRuntimeContract.evaluate(false, "arm64-v8a").supported)
        assertTrue(LlamaRuntimeContract.evaluate(true, "arm64-v8a").supported)
    }
}
