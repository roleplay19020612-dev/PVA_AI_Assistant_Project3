package com.pva.aiassistant.runtime

/** Pinned integration contract. Native inference is unavailable until the matching JNI library is packaged. */
object LlamaRuntimeContract {
    const val LLAMA_CPP_TAG = "b4510"
    const val TARGET_ABI = "arm64-v8a"
    const val NDK_VERSION = "27.1.12297006"
    const val CMAKE_VERSION = "3.22.1"
    const val JNI_LIBRARY = "pva_llama_jni"

    data class RuntimeCheck(val libraryLoaded: Boolean, val abi: String, val supported: Boolean, val detail: String)

    fun evaluate(libraryLoaded: Boolean, abi: String): RuntimeCheck {
        val validAbi = abi == TARGET_ABI
        return RuntimeCheck(libraryLoaded, abi, libraryLoaded && validAbi,
            when {
                !validAbi -> "Для этого пакета предусмотрена ARM64-сборка; текущая ABI: $abi"
                !libraryLoaded -> "JNI-библиотека не включена. Генерация локальной модели недоступна."
                else -> "JNI-библиотека обнаружена; требуется runtime smoke-test модели."
            })
    }
}
