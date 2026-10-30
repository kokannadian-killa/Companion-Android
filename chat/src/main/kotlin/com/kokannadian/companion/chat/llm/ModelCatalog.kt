package com.kokannadian.companion.chat.llm

/**
 * Models the buyer can download on first run. Weights are NEVER bundled or committed (*.gguf is
 * git-ignored); they are fetched from the URL below and verified against [sha256].
 * Sizes and hashes come from the Hugging Face LFS metadata of the pinned repo revision.
 * Licences: see LICENSE-NOTES.md and docs/MODELS.md.
 */
data class ModelSpec(
    val id: String,
    val displayName: String,
    val url: String,
    val fileName: String,
    val sizeBytes: Long,
    val sha256: String,
    val license: String,
    val template: ChatTemplate,
    /** Commercial use in the paid app is cleared by the licence. */
    val commercialOk: Boolean,
)

object ModelCatalog {
    /** Default: Qwen2.5-1.5B-Instruct Q4_K_M, Apache-2.0. Repo revision 91cad51170dc346986eccefdc2dd33a9da36ead9. */
    val QWEN2_5_1_5B_Q4_K_M = ModelSpec(
        id = "qwen2.5-1.5b-instruct-q4_k_m",
        displayName = "Qwen2.5 1.5B Instruct (Q4_K_M)",
        url = "https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct-GGUF/resolve/91cad51170dc346986eccefdc2dd33a9da36ead9/qwen2.5-1.5b-instruct-q4_k_m.gguf",
        fileName = "qwen2.5-1.5b-instruct-q4_k_m.gguf",
        sizeBytes = 1_117_320_736L,
        sha256 = "6a1a2eb6d15622bf3c96857206351ba97e1af16c30d7a74ee38970e434e9407e",
        license = "Apache-2.0",
        template = ChatTemplate.CHATML,
        commercialOk = true,
    )

    val DEFAULT = QWEN2_5_1_5B_Q4_K_M

    /** Only commercially cleared models are offered. Qwen2.5-3B-Instruct is NOT (Qwen Research License). */
    val all: List<ModelSpec> = listOf(QWEN2_5_1_5B_Q4_K_M)
}
