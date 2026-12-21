package com.pva.aiassistant.runtime

/** JNI boundary for the pinned llama.cpp runtime. */
object NativeLlamaBridge {
    @JvmStatic external fun nativeLoad(modelPath: String): Boolean
    @JvmStatic external fun nativeGenerate(prompt: String, maxTokens: Int, temperature: Float): String
    @JvmStatic external fun nativeUnload()
}
