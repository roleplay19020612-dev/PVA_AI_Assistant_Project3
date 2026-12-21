package com.pva.aiassistant.data

import com.pva.aiassistant.runtime.NativeLlamaBridge
import com.pva.aiassistant.runtime.NativeRuntimeLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext

/** Real ARM64 llama.cpp inference adapter. It reports unavailable states instead of fabricating output. */
class NativeInferenceEngine : InferenceEngine {
    @Volatile private var currentState: InferenceEngine.State = InferenceEngine.State.NotInstalled

    override fun state(): InferenceEngine.State = currentState

    suspend fun loadModel(path: String, contextTokens: Int = 2048, threads: Int = 2): Result<Unit> = withContext(Dispatchers.IO) {
        currentState = InferenceEngine.State.Loading
        runCatching {
            require(contextTokens in 512..2048 && threads in 1..8) { "Недопустимые параметры ресурсов модели." }
            check(NativeRuntimeLoader.load()) { "Не удалось загрузить pva_llama_jni для ARM64." }
            check(NativeLlamaBridge.nativeLoad(path, contextTokens, threads)) { "llama.cpp не смог открыть GGUF. Проверьте совместимость модели и свободную память." }
            currentState = InferenceEngine.State.Ready
        }.onFailure {
            currentState = InferenceEngine.State.Failed(it.message ?: "Неизвестная ошибка загрузки")
        }
    }

    override fun generate(request: InferenceEngine.Request): Flow<String> = flow {
        check(currentState == InferenceEngine.State.Ready) { "Локальная модель не загружена." }
        val result = withContext(Dispatchers.IO) {
            NativeLlamaBridge.nativeGenerate(
                "Ты — PVA, локальный ИИ-помощник. Отвечай на языке пользователя, ясно и по существу. Если не знаешь ответа, честно скажи об этом.\n\n${MemoryPolicy.systemInstructions()}\n\nПользователь: ${request.prompt.takeLast(2600)}\nАссистент:",
                request.maxTokens,
                request.temperature
            )
        }
        check(!result.startsWith("ОШИБКА:")) { result.removePrefix("ОШИБКА:").trim() }
        emit(result)
    }

    fun unload() {
        if (NativeRuntimeLoader.isLoaded()) NativeLlamaBridge.nativeUnload()
        currentState = InferenceEngine.State.NotInstalled
    }
}
