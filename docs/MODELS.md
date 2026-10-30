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
| Licence | Apache-2.0: OK for the paid app with attribution |
| Prompt format | ChatML (`ChatTemplate.CHATML`), tools via Qwen's `<tools>` block / `<tool_call>{...}</tool_call>` |

Source: https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct-GGUF

## Is Qwen2.5-3B-Instruct Apache-2.0? **No.**

The 3B size is the exception in the Qwen2.5 family: its model card is `license: other`,
`license_name: qwen-research`, and the *Qwen Research License Agreement* limits use to
non-commercial purposes ("If you are commercially using the Materials, you shall request a license
from us"). It is therefore **not** in `ModelCatalog.all` and must not ship in the paid app unless Ko
gets a commercial licence in writing.
Source: https://huggingface.co/Qwen/Qwen2.5-3B-Instruct/blob/main/LICENSE

## Building the native engine

The native llama.cpp bridge is **off by default** so `./gradlew assembleDebug test` works without an
NDK/CMake. To build it (needs NDK + CMake 3.22+):

```
./gradlew :chat:assembleDebug -Pcompanion.chat.native=true [-Pcompanion.chat.abis=arm64-v8a,x86_64]
```

CMake uses `-DCMAKE_JOB_POOLS=compile=2;link=1` (native -j 2). Without the native library
`LlamaNative.isAvailable` is false and the app should keep using `EchoLlmBackend` (or show a
"model not available" state).
