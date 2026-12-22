package com.pva.aiassistant.runtime

/** JNI boundary for the pinned llama.cpp runtime. */
object NativeLlamaBridge {
    external fun nativeLoad(modelPath: String, contextTokens: Int, threads: Int): Boolean
    @JvmStatic external fun nativeGenerate(prompt: String, maxTokens: Int, temperature: Float): String
    @JvmStatic external fun nativeUnload()
}
