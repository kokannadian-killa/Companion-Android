// Thin JNI bridge between com.kokannadian.companion.chat.llm.LlamaNative and llama.cpp.
// - One handle = one model + one context + one sampler chain (single sequence, seq_id 0).
// - Prompt prefix caching: tokens already in the KV cache are reused across turns.
// - Generated text is delivered as complete UTF-8 byte chunks (never split mid-codepoint),
//   as byte[] (not jstring) so emoji survive JNI's modified-UTF-8.
// - No network I/O anywhere.
#include <jni.h>

#include <atomic>
#include <string>
#include <vector>
#include <algorithm>

#include "llama.h"

// R14 (STORE.md §6.3): the app writes no logs, so these are no-ops. They stay as markers for the failure paths and
// still "use" their arguments, so call sites compile without unused warnings. Nothing links liblog.
namespace {
template <typename... Args>
inline void discard(Args &&...args) { ((void) args, ...); }
} // namespace
#define LOGI(...) do { discard(__VA_ARGS__); } while (0)
#define LOGE(...) do { discard(__VA_ARGS__); } while (0)

namespace {

struct Session {
    llama_model *model = nullptr;
    llama_context *ctx = nullptr;
    const llama_vocab *vocab = nullptr;
    std::vector<llama_token> cached;  // tokens currently in KV cache (seq 0)
    std::atomic<bool> cancel{false};
    int n_batch = 512;
};

std::atomic<bool> g_backend_ready{false};

// Installed with llama_log_set so llama.cpp/ggml never fall back to their default logger (stderr); discards everything.
void log_cb(ggml_log_level level, const char *text, void *user) {
    (void) level;
    (void) text;
    (void) user;
}

// Installed with ggml_set_abort_callback so a fatal ggml error doesn't print its message and a backtrace to stderr.
// ggml still calls abort() right after, so the behaviour is otherwise unchanged; writes nothing.
void abort_cb(const char *message) { (void) message; }

// Length of the longest prefix of `s` that ends on a complete UTF-8 code point.
size_t complete_utf8_prefix(const std::string &s) {
    size_t n = s.size();
    if (n == 0) return 0;
    // Walk back at most 3 bytes looking for a lead byte.
    for (size_t back = 1; back <= 4 && back <= n; ++back) {
        unsigned char c = static_cast<unsigned char>(s[n - back]);
        if ((c & 0xC0) == 0x80) continue;          // continuation byte
        size_t need = (c & 0x80) == 0 ? 1 : (c & 0xE0) == 0xC0 ? 2 : (c & 0xF0) == 0xE0 ? 3 : (c & 0xF8) == 0xF0 ? 4 : 1;
        return back >= need ? n : n - back;          // incomplete trailing sequence -> hold it back
    }
    return n;
}

std::vector<llama_token> tokenize(const llama_vocab *vocab, const std::string &text, bool add_special) {
    int n = -llama_tokenize(vocab, text.data(), (int32_t) text.size(), nullptr, 0, add_special, true);
    std::vector<llama_token> out(std::max(n, 0));
    if (n > 0) llama_tokenize(vocab, text.data(), (int32_t) text.size(), out.data(), n, add_special, true);
    return out;
}

std::string piece(const llama_vocab *vocab, llama_token t) {
    char buf[256];
    int n = llama_token_to_piece(vocab, t, buf, sizeof(buf), 0, false);
    if (n < 0) {
        std::string big(-n, '\0');
        llama_token_to_piece(vocab, t, big.data(), (int32_t) big.size(), 0, false);
        return big;
    }
    return std::string(buf, n);
}

std::string jstr(JNIEnv *env, jstring s) {
    const char *c = env->GetStringUTFChars(s, nullptr);
    std::string out(c);
    env->ReleaseStringUTFChars(s, c);
    return out;
}

std::string jbytes(JNIEnv *env, jbyteArray a) {
    jsize n = env->GetArrayLength(a);
    std::string out(n, '\0');
    env->GetByteArrayRegion(a, 0, n, reinterpret_cast<jbyte *>(out.data()));
    return out;
}

} // namespace

extern "C" {

JNIEXPORT jlong JNICALL
Java_com_kokannadian_companion_chat_llm_LlamaNative_nativeLoad(JNIEnv *env, jobject, jstring jpath,
                                                              jint n_ctx, jint n_threads, jint n_batch,
                                                              jboolean use_mmap) {
    if (!g_backend_ready.exchange(true)) {
        llama_log_set(log_cb, nullptr);
        ggml_set_abort_callback(abort_cb);
        llama_backend_init();
    }
    std::string path = jstr(env, jpath);

    llama_model_params mp = llama_model_default_params();
    mp.n_gpu_layers = 0;  // CPU only for v1
    mp.load_mode = use_mmap ? LLAMA_LOAD_MODE_MMAP : LLAMA_LOAD_MODE_NONE;  // b11887: load_mode replaced use_mmap
    llama_model *model = llama_model_load_from_file(path.c_str(), mp);
    if (!model) { LOGE("failed to load model"); return 0; }

    llama_context_params cp = llama_context_default_params();
    cp.n_ctx = (uint32_t) n_ctx;
    cp.n_batch = (uint32_t) n_batch;
    cp.n_threads = n_threads;
    cp.n_threads_batch = n_threads;
    cp.no_perf = true;
    llama_context *ctx = llama_init_from_model(model, cp);
    if (!ctx) { LOGE("failed to create context"); llama_model_free(model); return 0; }

    auto *s = new Session();
    s->model = model;
    s->ctx = ctx;
    s->vocab = llama_model_get_vocab(model);
    s->n_batch = n_batch;
    LOGI("loaded model, n_ctx=%u", llama_n_ctx(ctx));
    return reinterpret_cast<jlong>(s);
}

JNIEXPORT jint JNICALL
Java_com_kokannadian_companion_chat_llm_LlamaNative_nativeCountTokens(JNIEnv *env, jobject, jlong h, jbyteArray text) {
    auto *s = reinterpret_cast<Session *>(h);
    if (!s) return -1;
    return (jint) tokenize(s->vocab, jbytes(env, text), false).size();
}

JNIEXPORT void JNICALL
Java_com_kokannadian_companion_chat_llm_LlamaNative_nativeCancel(JNIEnv *, jobject, jlong h) {
    auto *s = reinterpret_cast<Session *>(h);
    if (s) s->cancel.store(true);
}

// Returns number of generated tokens, or a negative error code.
//  -1 bad handle, -2 prompt too long for context, -3 decode failed.
JNIEXPORT jint JNICALL
Java_com_kokannadian_companion_chat_llm_LlamaNative_nativeGenerate(JNIEnv *env, jobject, jlong h,
                                                                  jbyteArray jprompt, jint max_tokens,
                                                                  jfloat temp, jfloat top_p, jfloat min_p,
                                                                  jfloat repeat_penalty, jint seed,
                                                                  jobject callback) {
    auto *s = reinterpret_cast<Session *>(h);
    if (!s) return -1;
    s->cancel.store(false);

    jclass cbClass = env->GetObjectClass(callback);
    jmethodID onToken = env->GetMethodID(cbClass, "onToken", "([B)Z");

    // The Kotlin side applies the chat template, including any BOS text, so add_special=false.
    std::vector<llama_token> prompt = tokenize(s->vocab, jbytes(env, jprompt), false);
    const int n_ctx = (int) llama_n_ctx(s->ctx);
    if ((int) prompt.size() + 8 >= n_ctx) return -2;

    // Reuse the common prefix already in the KV cache.
    size_t keep = 0;
    while (keep < s->cached.size() && keep < prompt.size() && s->cached[keep] == prompt[keep]) ++keep;
    if (keep == prompt.size() && keep > 0) --keep;  // must decode at least one token to get logits
    llama_memory_t mem = llama_get_memory(s->ctx);
    if (!llama_memory_seq_rm(mem, 0, (llama_pos) keep, -1)) {
        llama_memory_clear(mem, true);
        keep = 0;
    }
    s->cached.resize(keep);

    for (size_t i = keep; i < prompt.size(); i += s->n_batch) {
        if (s->cancel.load()) return 0;
        int32_t n = (int32_t) std::min<size_t>(s->n_batch, prompt.size() - i);
        if (llama_decode(s->ctx, llama_batch_get_one(prompt.data() + i, n)) != 0) {
            llama_memory_clear(mem, true);
            s->cached.clear();
            return -3;
        }
        s->cached.insert(s->cached.end(), prompt.begin() + i, prompt.begin() + i + n);
    }

    llama_sampler *smpl = llama_sampler_chain_init(llama_sampler_chain_default_params());
    // Truncate first (penalties are slow over the full vocab), then penalize repeats.
    llama_sampler_chain_add(smpl, llama_sampler_init_top_p(top_p, 1));
    llama_sampler_chain_add(smpl, llama_sampler_init_min_p(min_p, 1));
    llama_sampler_chain_add(smpl, llama_sampler_init_penalties(llama_vocab_n_tokens(s->vocab), 64, repeat_penalty, 0.0f, 0.0f));
    llama_sampler_chain_add(smpl, llama_sampler_init_temp(temp));
    llama_sampler_chain_add(smpl, llama_sampler_init_dist(seed < 0 ? LLAMA_DEFAULT_SEED : (uint32_t) seed));

    std::string pending;
    int generated = 0;
    jint rc = 0;
    while (generated < max_tokens && !s->cancel.load()) {
        if ((int) s->cached.size() + 1 >= n_ctx) break;  // context full
        llama_token tok = llama_sampler_sample(smpl, s->ctx, -1);
        if (llama_vocab_is_eog(s->vocab, tok)) break;
        llama_sampler_accept(smpl, tok);  // feeds the repetition-penalty history
        ++generated;

        pending += piece(s->vocab, tok);
        size_t ready = complete_utf8_prefix(pending);
        if (ready > 0) {
            jbyteArray arr = env->NewByteArray((jsize) ready);
            env->SetByteArrayRegion(arr, 0, (jsize) ready, reinterpret_cast<const jbyte *>(pending.data()));
            jboolean keepGoing = env->CallBooleanMethod(callback, onToken, arr);
            env->DeleteLocalRef(arr);
            pending.erase(0, ready);
            if (env->ExceptionCheck() || !keepGoing) break;
        }

        if (llama_decode(s->ctx, llama_batch_get_one(&tok, 1)) != 0) { rc = -3; break; }
        s->cached.push_back(tok);
    }
    llama_sampler_free(smpl);
    return rc < 0 ? rc : generated;
}

JNIEXPORT void JNICALL
Java_com_kokannadian_companion_chat_llm_LlamaNative_nativeUnload(JNIEnv *, jobject, jlong h) {
    auto *s = reinterpret_cast<Session *>(h);
    if (!s) return;
    llama_free(s->ctx);
    llama_model_free(s->model);
    delete s;
}

} // extern "C"
