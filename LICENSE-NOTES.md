# Third-party licence notes

The app itself is proprietary (paid app by Ko Kannadian); see the repository owner for terms.
Track every third-party component that ships in the APK or is downloaded by it here.

| Component | Use | Licence | Obligations |
|---|---|---|---|
| AndroidX / Jetpack Compose / Kotlin / kotlinx.coroutines | App framework | Apache-2.0 | Include licence notices in the app's "Open-source licences" screen |
| llama.cpp / ggml (planned, M2) | On-device LLM inference | MIT | Keep copyright + MIT notice in the app's licences screen |
| **Qwen2.5-1.5B-Instruct** (planned default model, GGUF quantized) | Chat model, downloaded at runtime | Apache-2.0 | Attribution + licence text; record exact model repo, revision and SHA-256 |
| Qwen2.5-3B-Instruct (candidate) | Chat model | **Check before use:** the 3B size is published under the *Qwen Research License* (not Apache-2.0) per its model card, which restricts commercial use. Do not ship it in the paid app without written permission; verify on the model card | n/a until cleared |
| Llama 3.2 1B/3B Instruct (optional alternative) | Chat model | Llama 3.2 Community License | Must display **"Built with Llama"**; include licence; comply with the Acceptable Use Policy |

Rules:
- Model weights (`*.gguf`) are never committed or bundled in the repo; they are downloaded on device with checksum verification.
- Adding a dependency or model means adding a row here in the same PR.
