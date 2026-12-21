package com.pva.aiassistant.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** Contract for a real local runtime. The unavailable implementation never fabricates model output. */
interface InferenceEngine {
    data class Request(val prompt: String, val maxTokens: Int = 512, val temperature: Float = 0.7f) {
        init {
            require(prompt.isNotBlank())
            require(maxTokens in 1..4096)
            require(temperature in 0.0f..2.0f)
        }
    }
    sealed interface State {
        data object NotInstalled : State
        data object Loading : State
        data object Ready : State
        data class Failed(val reason: String) : State
    }
    fun state(): State
    fun generate(request: Request): Flow<String>
}

class UnavailableInferenceEngine : InferenceEngine {
    override fun state(): InferenceEngine.State = InferenceEngine.State.NotInstalled
    override fun generate(request: InferenceEngine.Request): Flow<String> = flow {
        require(request.prompt.isNotBlank())
        throw IllegalStateException("Локальный движок llama.cpp ещё не подключён. Ответ модели не может быть сгенерирован.")
    }
}
