package com.pva.aiassistant.runtime

/** Safe loader: never calls unresolved native methods and never pretends inference is available. */
object NativeRuntimeLoader {
    @Volatile private var loaded = false
    @Synchronized fun load(): Boolean {
        if (loaded) return true
        loaded = try { System.loadLibrary(LlamaRuntimeContract.JNI_LIBRARY); true }
        catch (_: UnsatisfiedLinkError) { false }
        catch (_: SecurityException) { false }
        return loaded
    }
    fun isLoaded(): Boolean = loaded
}
