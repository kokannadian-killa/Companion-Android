# On-device chat models

The `:chat` module runs a local GGUF model through llama.cpp (`LocalLlmBackend` -> `LlamaCppEngine` -> JNI).
Weights are **never** committed or bundled: `ModelDownloader` fetches them on device (resumable) into app
storage and verifies size + SHA-256 before use. `*.gguf` is git-ignored.

## Default: Qwen2.5-1.5B-Instruct, Q4_K_M

| Field | Value |
|---|---|
| Repo | `Qwen/Qwen2.5-1.5B-Instruct-GGUF` |
| Revision | `91cad51170dc346986eccefdc2dd33a9da36ead9` (pinned in `ModelCatalog`) |
| File | `qwen2.5-1.5b-instruct-q4_k_m.gguf` |
| Size | 1,117,320,736 bytes (~1.1 GB) |
| SHA-256 | `6a1a2eb6d15622bf3c96857206351ba97e1af16c30d7a74ee38970e434e9407e` |
| Licence | Apache-2.0 (model card `license: apache-2.0`; `LICENSE` "Copyright 2024 Alibaba Cloud", no `NOTICE`; re-checked 2026-10-30 at rev `91cad51`): OK for the paid app with attribution. The app doesn't redistribute the weights (Hugging Face serves them), but the in-app licences list credits it anyway (`qwen` row) |
| Prompt format | ChatML (`ChatTemplate.CHATML`), tools via Qwen's `<tools>` block / `<tool_call>{...}</tool_call>` |

Source: https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct-GGUF

## Licences and data flow at a glance (re-checked at `a760f76`)

- **What ships in the APK** (native release build): `libcompanion_llama.so` (our bridge + llama.cpp `b11887`, MIT) and the NDK runtimes it needs, `libc++_shared.so` and (arm64) `libomp.so` (Apache-2.0 WITH LLVM-exception). All three are in the in-app licences list; see [LICENSE-NOTES](../LICENSE-NOTES.md) and [NOTICES-REVIEW §3b](NOTICES-REVIEW.md).
- **What's downloaded:** only the GGUF above, from the pinned Hugging Face URL, after the user taps Download. The request carries a generic User-Agent and `Range`, nothing else; Hugging Face sees the IP ([DATA_SAFETY §5](DATA_SAFETY.md), KO-DECISIONS C20).
- **What never leaves the phone:** the chat. Inference is `LocalLlmBackend` → JNI → llama.cpp, with no network code (`chat/src/main/cpp/llama_bridge.cpp:6`).
- **Removing it:** no in-app control yet; Clear storage or uninstall (KO-DECISIONS L9).

## Is Qwen2.5-3B-Instruct Apache-2.0? **No.**

The 3B size is the exception in the Qwen2.5 family: its model card is `license: other`,
`license_name: qwen-research`, and the *Qwen Research License Agreement* limits use to
non-commercial purposes ("If you are commercially using the Materials, you shall request a license
from us"). It is therefore **not** in `ModelCatalog.all` and must not ship in the paid app unless Ko
gets a commercial licence in writing.
Source: https://huggingface.co/Qwen/Qwen2.5-3B-Instruct/blob/main/LICENSE

## Building the native engine

The native llama.cpp bridge is **off by default for debug builds and tests** so `./gradlew assembleDebug test`
(and `scripts/verify.sh`) works without an NDK/CMake. **Release builds turn it on by default** (Companion Lead,
2026-10-30): any requested task whose name ends in `Release` (`assembleRelease`, `bundleRelease`,
`:app:bundlePlayRelease`, …) builds it, and so do the bare umbrella tasks `assemble`, `build` and `bundle` (also
`:app:assemble` etc.), which build release variants too (fail safe; `verify.sh`, CI and the other scripts never run
them). `-Pcompanion.chat.native=false` on any of these fails the build. Still not detected: abbreviations (`aR`,
`asR`) and other umbrella tasks such as `check`, so name the release task in full. The result is also the chat
module's compile-time `BuildConfig.CHAT_NATIVE`, which the app reads for the copy and the readiness rule below
without loading the library.
`scripts/check-native-release-default.sh` checks this with Gradle dry runs. To build it for debug (needs NDK + CMake 3.22+),
under the shared box's lock with the disk and memory guards (`scripts/gradle-locked.sh`, `--max-workers=2`):

```
scripts/gradle-locked.sh :chat:assembleDebug -Pcompanion.chat.native=true [-Pcompanion.chat.abis=arm64-v8a,x86_64]
```

CMake uses `-DCMAKE_JOB_POOLS=compile=2;link=1` (native -j 2). Without the native library
`BuildConfig.CHAT_NATIVE` is false, `ModelSetup` reports `Unavailable`, no download prompt is shown and the
app keeps using `EchoLlmBackend`. Such a build says so: the R2/R3 banner and the onboarding Privacy line show
"Test build: you're not chatting with a person, and chat replies are a placeholder, not AI."
(`ChatBackendKind.PLACEHOLDER`). With the bridge built (every release) they show the on-device wording, also before
the model has finished downloading, and **Echo never answers** (Companion Lead, 2026-10-30): until the model is
loaded (before and during the download, after a failed one, while loading, or if the library can't load on the
phone) an ordinary message is held, not sent and not counted, and stays in the input box (`ChatReadiness.NOT_READY`,
`ChatSubmitPolicy`, `SendGate.Decision.MODEL_NOT_READY`). The chat shows a "getting ready" card that names the
companion and gives the status, with a retry after a failed download or load. A message the crisis check flags still
goes through to the crisis card. As a backstop `SwitchableLlmBackend(fallbackAllowed = false)` throws instead of
calling Echo, and `ChatController` answers "I can't reply yet: my chat model isn't loaded on your phone. Please send
that again once I'm ready." Push-to-talk tells the user nothing was sent; a spoken message in the chat moves into
the input box. `scripts/verify-native.sh` runs the whole verify gate with the bridge built.

## First-run download and wiring (#126)

- `ChatSession` owns one `ModelSetup` (chat `llm/ModelSetup.kt`) with `LlamaCppEngine` and
  `ModelDownloader(userAgent = ModelDownloader.userAgent(BuildConfig.VERSION_NAME))`.
- On start it only **loads** a model that is already in app-private `noBackupFilesDir/models/` (size checked;
  the hash was checked before the file was moved into place). It never downloads by itself.
- The chat shows a card (`ModelSetupCard`) with the size, the model name and licence, and a mobile-data
  warning when the network is metered (`ACCESS_NETWORK_STATE`, a normal permission). Only the user's
  **Download** tap creates the single-use `ApprovedModelDownload`.
- Download: `<file>.part`, resumed with `Range` on the next attempt; 3 attempts with backoff. A short read keeps
  the `.part`; a wrong size or SHA-256 deletes it, throws `ModelChecksumException`, is **not** retried and is
  never loaded.
- **Cancel** (K21, shown on the card while downloading): `ModelSetup.cancelDownload()` stops the download (or the
  wait before the next attempt), deletes only that download's `<file>.part` in the app's model folder (never a
  finished model or any other file) and the card goes back to **Download**. Downloading again starts from zero.
- Loaded: `ChatSession.localEngine` is set (so `LlmYesNoCrisisCheck.onDevice` uses the real model) and the chat's
  `SwitchableLlmBackend` switches to `LocalLlmBackend` (ChatML, Qwen `<tools>` / `<tool_call>`). Missing model,
  failed download or failed load: nothing answers ordinary messages (never Echo, see above) and the card says why.
- `ModelSetup` starts in `Checking`; only `start()` / `download()` / `unload()` (on `Dispatchers.IO`) ask whether
  the engine is available, so `prompt()` (called by the UI on the main thread) never loads the native library.
- The crisis check (R9a/b) still runs in `ChatController` before the backend is asked, and every model reply
  still goes through the R9c filter, the reply review and R4 before it is shown. Because of that the reply is
  shown word by word **after** generation finishes, not token by token while it is generated (see
  docs/COMPLIANCE.md, "Real-model safety checks").

## Real-model safety checks without a device

`scripts/model-safety-host.sh /path/outside/git/model.gguf` builds the same `llama_bridge.cpp` and the same
llama.cpp tag for Linux x86_64 (`scripts/host-llama/`, build dir outside git, `-j 2`) and runs chat's
`HostModelSafetyTest`: `ModelSafetyHarness` (R4 + R9c) for all four companions' full prompts, flirting off and
on. It needs g++ and the SDK's CMake 3.22.1. Results: docs/COMPLIANCE.md.
