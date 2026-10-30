# Third-party licence notes

The app itself is proprietary (paid app by Ko Kannadian); see the repository owner for terms.
Track every third-party component that ships in the APK or is downloaded by it here.

| Component | Use | Licence | Obligations |
|---|---|---|---|
| AndroidX (incl. DataStore Preferences for voice settings and trial/entitlement state) / Jetpack Compose / Kotlin / kotlinx.coroutines | App framework | Apache-2.0 | Include licence notices in the app's "Open-source licences" screen |
| llama.cpp / ggml (tag b11887, fetched by CMake; native build is opt-in with `-Pcompanion.chat.native=true`) | On-device LLM inference (`:chat` JNI bridge) | MIT | Keep copyright + MIT notice in the app's licences screen |
| **Qwen2.5-1.5B-Instruct-GGUF, `qwen2.5-1.5b-instruct-q4_k_m.gguf`** (default model) | Chat model, downloaded at runtime by `ModelDownloader` | Apache-2.0 (model card `license: apache-2.0`) | Attribution + licence text. Pinned: repo `Qwen/Qwen2.5-1.5B-Instruct-GGUF` rev `91cad51170dc346986eccefdc2dd33a9da36ead9`, 1,117,320,736 bytes, SHA-256 `6a1a2eb6d15622bf3c96857206351ba97e1af16c30d7a74ee38970e434e9407e` (see docs/MODELS.md) |
| Qwen2.5-3B-Instruct (not used) | Chat model | **Not Apache-2.0.** Published under the *Qwen Research License* (HF `license: other`, `license_name: qwen-research`): "for non-commercial purposes only"; commercial use requires requesting a licence from Alibaba Cloud. https://huggingface.co/Qwen/Qwen2.5-3B-Instruct/blob/main/LICENSE | Do not ship it in the paid app without a written commercial licence |
| Llama 3.2 1B/3B Instruct (optional alternative) | Chat model | Llama 3.2 Community License | Must display **"Built with Llama"**; include licence; comply with the Acceptable Use Policy |

Rules:
- Model weights (`*.gguf`) are never committed or bundled in the repo; they are downloaded on device with checksum verification.
- Adding a dependency or model means adding a row here in the same PR.
