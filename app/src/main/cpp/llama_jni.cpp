#include <jni.h>
#include <android/log.h>
#include <llama.h>
#include <algorithm>
#include <mutex>
#include <string>
#include <thread>
#include <vector>

#define PVA_LOGE(...) __android_log_print(ANDROID_LOG_ERROR, "PVA_LLaMA", __VA_ARGS__)

namespace {
std::mutex g_mutex;
llama_model * g_model = nullptr;
llama_context * g_context = nullptr;
llama_sampler * g_sampler = nullptr;
const llama_vocab * g_vocab = nullptr;
int32_t g_context_size = 2048;

void release_runtime() {
    if (g_sampler) { llama_sampler_free(g_sampler); g_sampler = nullptr; }
    if (g_context) { llama_free(g_context); g_context = nullptr; }
    if (g_model) { llama_model_free(g_model); g_model = nullptr; }
    g_vocab = nullptr;
    g_context_size = 2048;
}
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_pva_aiassistant_runtime_NativeLlamaBridge_nativeLoad(JNIEnv * env, jobject, jstring model_path, jint context_tokens, jint threads) {
    std::lock_guard<std::mutex> lock(g_mutex);
    release_runtime();
    if (context_tokens < 512 || context_tokens > 2048 || threads < 1 || threads > 8) return JNI_FALSE;
    g_context_size = context_tokens;
    const char * path = env->GetStringUTFChars(model_path, nullptr);
    if (!path) return JNI_FALSE;

    llama_backend_init();
    llama_model_params model_params = llama_model_default_params();
    model_params.n_gpu_layers = 0;
    g_model = llama_model_load_from_file(path, model_params);
    env->ReleaseStringUTFChars(model_path, path);
    if (!g_model) {
        PVA_LOGE("Unable to load GGUF model");
        release_runtime();
        return JNI_FALSE;
    }

    g_vocab = llama_model_get_vocab(g_model);
    llama_context_params context_params = llama_context_default_params();
    context_params.n_ctx = g_context_size;
    context_params.n_batch = g_context_size;
    context_params.n_threads = std::clamp((int) threads, 1, 8);
    context_params.n_threads_batch = context_params.n_threads;
    g_context = llama_init_from_model(g_model, context_params);
    if (!g_context) {
        PVA_LOGE("Unable to create llama context");
        release_runtime();
        return JNI_FALSE;
    }
    return JNI_TRUE;
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_pva_aiassistant_runtime_NativeLlamaBridge_nativeGenerate(
    JNIEnv * env, jobject, jstring prompt_value, jint max_tokens, jfloat temperature) {
    std::lock_guard<std::mutex> lock(g_mutex);
    if (!g_model || !g_context || !g_vocab) {
        return env->NewStringUTF("ОШИБКА: локальная модель не загружена.");
    }
    const char * prompt_chars = env->GetStringUTFChars(prompt_value, nullptr);
    if (!prompt_chars) return nullptr;
    std::string prompt(prompt_chars);
    env->ReleaseStringUTFChars(prompt_value, prompt_chars);

    const int32_t token_count = -llama_tokenize(g_vocab, prompt.c_str(), (int32_t) prompt.size(), nullptr, 0, true, true);
    if (token_count <= 0 || token_count + max_tokens > g_context_size) {
        return env->NewStringUTF("ОШИБКА: запрос слишком длинный для текущего контекста модели.");
    }
    std::vector<llama_token> tokens(token_count);
    if (llama_tokenize(g_vocab, prompt.c_str(), (int32_t) prompt.size(), tokens.data(), token_count, true, true) < 0) {
        return env->NewStringUTF("ОШИБКА: не удалось токенизировать запрос.");
    }

    llama_sampler_chain_params sampler_params = llama_sampler_chain_default_params();
    g_sampler = llama_sampler_chain_init(sampler_params);
    if (temperature <= 0.001f) {
        llama_sampler_chain_add(g_sampler, llama_sampler_init_greedy());
    } else {
        llama_sampler_chain_add(g_sampler, llama_sampler_init_temp(std::clamp((float) temperature, 0.05f, 2.0f)));
        llama_sampler_chain_add(g_sampler, llama_sampler_init_dist(LLAMA_DEFAULT_SEED));
    }

    llama_kv_cache_clear(g_context);
    std::string output;
    llama_batch prompt_batch = llama_batch_get_one(tokens.data(), token_count);
    if (llama_decode(g_context, prompt_batch) != 0) {
        llama_sampler_free(g_sampler); g_sampler = nullptr;
        return env->NewStringUTF("ОШИБКА: llama.cpp не смог обработать входной текст.");
    }

    for (int i = 0; i < std::clamp((int) max_tokens, 1, 1024); ++i) {
        const llama_token token = llama_sampler_sample(g_sampler, g_context, -1);
        if (llama_vocab_is_eog(g_vocab, token)) break;
        char piece[1024];
        const int piece_size = llama_token_to_piece(g_vocab, token, piece, sizeof(piece), 0, true);
        if (piece_size < 0) break;
        output.append(piece, piece_size);
        llama_batch next = llama_batch_get_one(const_cast<llama_token *>(&token), 1);
        if (llama_decode(g_context, next) != 0) break;
    }
    llama_sampler_free(g_sampler);
    g_sampler = nullptr;
    return env->NewStringUTF(output.c_str());
}

extern "C" JNIEXPORT void JNICALL
Java_com_pva_aiassistant_runtime_NativeLlamaBridge_nativeUnload(JNIEnv *, jobject) {
    std::lock_guard<std::mutex> lock(g_mutex);
    release_runtime();
}
