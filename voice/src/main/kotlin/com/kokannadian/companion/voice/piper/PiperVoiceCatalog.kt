package com.kokannadian.companion.voice.piper

/** Whether a voice may ship in the paid, closed-source app. Only [COMMERCIAL_OK] voices are ever offered. */
enum class LicenseStatus {
    /** Model licence and source dataset both allow commercial use (verified from primary sources). */
    COMMERCIAL_OK,

    /** NC/research-only terms somewhere in the chain. */
    NON_COMMERCIAL,

    /** Missing, conflicting or inherited (fine-tuned from an unclear voice) terms. Treated as "no". */
    UNCLEAR,
}

/** One downloadable data file, pinned by size and SHA-256. Never code: only model weights and text data. */
data class VoiceFile(
    /** File name on the phone. */
    val name: String,
    /** HTTPS URL pinned to an immutable revision. */
    val url: String,
    val sizeBytes: Long,
    /** Lower-case hex SHA-256. */
    val sha256: String,
) {
    val isPinned: Boolean
        get() = url.startsWith("https://") && sizeBytes > 0 && SHA256_HEX.matches(sha256)

    private companion object {
        val SHA256_HEX = Regex("[0-9a-f]{64}")
    }
}

/** A Piper voice we reviewed. [files] are what is downloaded (besides the shared [PiperVoiceCatalog.DICTIONARY]). */
data class PiperVoice(
    val id: String,
    val displayName: String,
    val description: String,
    val languageTag: String,
    /** Licence shown to the user before download. */
    val license: String,
    /** Where the licence was checked (model card, dataset page). */
    val licenseSources: List<String>,
    val licenseStatus: LicenseStatus,
    /** Page the user can open to see where the files come from. */
    val sourceUrl: String,
    val files: List<VoiceFile> = emptyList(),
) {
    val sizeBytes: Long get() = files.sumOf { it.sizeBytes }

    val model: VoiceFile? get() = files.firstOrNull { it.name == MODEL_FILE }

    companion object {
        const val MODEL_FILE = "model.onnx"
        const val TOKENS_FILE = "tokens.txt"
    }
}

/**
 * Every Piper voice we reviewed, including the ones we must not offer (kept so the reasons stay next to the code).
 * See LICENSE-NOTES.md for the sources. [offered] is what the UI may show.
 */
object PiperVoiceCatalog {
    private const val TOKENS_SHA256 = "ef3a7e4a8d1af0c9d4dc45aaae1a6242ebe24a7ed6f3d025a49eb29682784c6d"
    private const val TOKENS_BYTES = 940L
    private const val PD_LICENSE =
        "Public domain (model card: \"License: public domain\"; trained from scratch on public-domain recordings)"
    private const val PD_LICENSE_FINETUNED_KRISTIN =
        "Public domain (model card: \"License: public domain\"; public-domain LibriVox recordings, fine-tuned from the " +
            "public-domain Kristin voice)"

    /**
     * CMU Pronouncing Dictionary at a pinned commit (BSD-2-Clause-style CMU licence). It is turned into the
     * sherpa-onnx lexicon on the phone, so no GPL (espeak-ng derived) phoneme data is ever used.
     */
    val DICTIONARY =
        VoiceFile(
            name = "cmudict.dict",
            url = "https://raw.githubusercontent.com/cmusphinx/cmudict/74790861f652b15e4ac49015a90074ad62a27690/cmudict.dict",
            sizeBytes = 3_618_488,
            sha256 = "81917843c7f44ce2b094ac63873c2c7a4cf802040792c455ba3ca406891c3d22",
        )
    const val DICTIONARY_LICENSE = "CMU Pronouncing Dictionary, BSD-2-Clause-style licence (Carnegie Mellon University)"
    const val DICTIONARY_SOURCE = "https://github.com/cmusphinx/cmudict"

    private fun hf(
        voice: String,
        revision: String,
        modelBytes: Long,
        modelSha: String,
    ): List<VoiceFile> {
        val base = "https://huggingface.co/csukuangfj/vits-piper-$voice/resolve/$revision"
        return listOf(
            VoiceFile(PiperVoice.MODEL_FILE, "$base/$voice.onnx", modelBytes, modelSha),
            VoiceFile(PiperVoice.TOKENS_FILE, "$base/tokens.txt", TOKENS_BYTES, TOKENS_SHA256),
        )
    }

    val reviewed: List<PiperVoice> =
        listOf(
            PiperVoice(
                id = "en_US-kristin-medium",
                displayName = "Kristin (US English)",
                description = "Warm US English female voice, medium quality",
                languageTag = "en-US",
                license = PD_LICENSE,
                licenseSources =
                    listOf(
                        "https://huggingface.co/csukuangfj/vits-piper-en_US-kristin-medium/blob/6fdc68249ba2b1b41c1c42ec74341d1599e2c96e/MODEL_CARD",
                        "https://brycebeattie.com/files/tts/",
                        "https://librivox.org/pages/public-domain/",
                    ),
                licenseStatus = LicenseStatus.COMMERCIAL_OK,
                sourceUrl = "https://huggingface.co/csukuangfj/vits-piper-en_US-kristin-medium",
                files =
                    hf(
                        "en_US-kristin-medium",
                        "6fdc68249ba2b1b41c1c42ec74341d1599e2c96e",
                        63_531_507,
                        "f9a5c375c70ddc33ccdb3969c76a4d7cc5255ac08119a312b0034a1d07041be6",
                    ),
            ),
            PiperVoice(
                id = "en_US-ljspeech-high",
                displayName = "LJ (US English)",
                description = "Clear US English female voice, high quality",
                languageTag = "en-US",
                license = PD_LICENSE,
                licenseSources =
                    listOf(
                        "https://huggingface.co/csukuangfj/vits-piper-en_US-ljspeech-high/blob/6356d891ee71f4bed94a2b44ec29c010c39c0733/MODEL_CARD",
                        "https://keithito.com/LJ-Speech-Dataset/",
                        "https://brycebeattie.com/files/tts/",
                    ),
                licenseStatus = LicenseStatus.COMMERCIAL_OK,
                sourceUrl = "https://huggingface.co/csukuangfj/vits-piper-en_US-ljspeech-high",
                files =
                    hf(
                        "en_US-ljspeech-high",
                        "6356d891ee71f4bed94a2b44ec29c010c39c0733",
                        114_199_139,
                        "fea8faae21240174e972568a004f1d7afb01a93dbc7b3a58c36ecdc1bae82e33",
                    ),
            ),
            PiperVoice(
                id = "en_GB-cori-high",
                displayName = "Cori (UK English)",
                description = "UK English female voice, high quality",
                languageTag = "en-GB",
                license = PD_LICENSE,
                licenseSources =
                    listOf(
                        "https://huggingface.co/csukuangfj/vits-piper-en_GB-cori-high/blob/37f6efb503f5dc22de01bad04c9a118a99111096/MODEL_CARD",
                        "https://brycebeattie.com/files/tts/",
                        "https://librivox.org/pages/public-domain/",
                    ),
                licenseStatus = LicenseStatus.COMMERCIAL_OK,
                sourceUrl = "https://huggingface.co/csukuangfj/vits-piper-en_GB-cori-high",
                files =
                    hf(
                        "en_GB-cori-high",
                        "37f6efb503f5dc22de01bad04c9a118a99111096",
                        114_219_480,
                        "006bb4db48e066f7f1be91d218db3b76617a707196271694ca6455d7bbd13842",
                    ),
            ),
            // Male voices for the roster (young_man / adult_man): same trainer, same LibriVox public-domain terms.
            PiperVoice(
                id = "en_US-john-medium",
                displayName = "John (US English)",
                description = "Friendly US English male voice, medium quality",
                languageTag = "en-US",
                license = PD_LICENSE_FINETUNED_KRISTIN,
                licenseSources =
                    listOf(
                        "https://huggingface.co/csukuangfj/vits-piper-en_US-john-medium/blob/adfff0e2951b85fafe20b582a8961a956ba926bd/MODEL_CARD",
                        "https://huggingface.co/rhasspy/piper-voices/blob/main/en/en_US/john/medium/MODEL_CARD",
                        "https://brycebeattie.com/files/tts/",
                        "https://librivox.org/pages/public-domain/",
                    ),
                licenseStatus = LicenseStatus.COMMERCIAL_OK,
                sourceUrl = "https://huggingface.co/csukuangfj/vits-piper-en_US-john-medium",
                files =
                    hf(
                        "en_US-john-medium",
                        "adfff0e2951b85fafe20b582a8961a956ba926bd",
                        63_531_507,
                        "7ab60237f77e06c8f32b811080b7ad82d23bc5bacc4bba2c35e58aeae6833364",
                    ),
            ),
            PiperVoice(
                id = "en_US-norman-medium",
                displayName = "Norman (US English)",
                description = "Deep, calm US English male voice, medium quality",
                languageTag = "en-US",
                license = PD_LICENSE,
                licenseSources =
                    listOf(
                        "https://huggingface.co/csukuangfj/vits-piper-en_US-norman-medium/blob/96632d35050997005e69857cbdf5352ed329bb45/MODEL_CARD",
                        "https://huggingface.co/rhasspy/piper-voices/blob/main/en/en_US/norman/medium/MODEL_CARD",
                        "https://brycebeattie.com/files/tts/",
                        "https://librivox.org/pages/public-domain/",
                    ),
                licenseStatus = LicenseStatus.COMMERCIAL_OK,
                sourceUrl = "https://huggingface.co/csukuangfj/vits-piper-en_US-norman-medium",
                files =
                    hf(
                        "en_US-norman-medium",
                        "96632d35050997005e69857cbdf5352ed329bb45",
                        63_531_507,
                        "fa06b6b8b280e176b17f8424e05ca12d0223eeac9a31c87230937fe7120fbe2a",
                    ),
            ),
            // ---- Reviewed and NOT offered ----
            skipped("en_US-hfc_female-medium", "CC BY-NC-SA dataset (non-commercial)", LicenseStatus.NON_COMMERCIAL),
            skipped("en_US-hfc_male-medium", "CC BY-NC-SA dataset (non-commercial)", LicenseStatus.NON_COMMERCIAL),
            skipped("en_US-lessac-medium", "Blizzard 2013 Lessac data: licence terms unclear for commercial use", LicenseStatus.UNCLEAR),
            skipped("en_US-amy-medium", "Fine-tuned from lessac (unclear)", LicenseStatus.UNCLEAR),
            skipped("en_GB-jenny_dioco-medium", "Fine-tuned from lessac (unclear)", LicenseStatus.UNCLEAR),
            skipped("en_GB-alba-medium", "Fine-tuned from lessac (unclear)", LicenseStatus.UNCLEAR),
            skipped("en_US-libritts_r-medium", "Fine-tuned from lessac (unclear)", LicenseStatus.UNCLEAR),
            skipped("en_GB-southern_english_female-low", "CC BY-SA, fine-tuned from ryan (unclear)", LicenseStatus.UNCLEAR),
            skipped("en_US-kathleen-low", "CC0 data but fine-tuned from ryan (unclear)", LicenseStatus.UNCLEAR),
            // Male voices reviewed for the roster (2026-10-31) and NOT offered:
            skipped("en_US-ryan-medium", "CC BY-NC-SA 4.0 dataset (non-commercial)", LicenseStatus.NON_COMMERCIAL),
            skipped("en_US-l2arctic-medium", "CC BY-NC 4.0 dataset (non-commercial)", LicenseStatus.NON_COMMERCIAL),
            skipped(
                "en_US-bryce-medium",
                "Public domain recordings of the trainer's own voice, but fine-tuned from an unreleased base voice (unclear)",
                LicenseStatus.UNCLEAR,
            ),
            skipped("en_US-joe-medium", "CC0 data but fine-tuned from lessac (unclear)", LicenseStatus.UNCLEAR),
            skipped("en_US-danny-low", "Mimic 3 data (\"see URL\"), fine-tuned from ryan (unclear)", LicenseStatus.UNCLEAR),
            skipped("en_US-kusal-medium", "Mimic 2 data (\"see URL\"), fine-tuned from lessac (unclear)", LicenseStatus.UNCLEAR),
            skipped("en_US-arctic-medium", "CMU Arctic data, fine-tuned from lessac (unclear)", LicenseStatus.UNCLEAR),
            skipped("en_GB-alan-medium", "Mimic 3 data (\"see URL\"), fine-tuned from lessac (unclear)", LicenseStatus.UNCLEAR),
            skipped(
                "en_GB-northern_english_male-medium",
                "CC BY-SA 4.0 data, fine-tuned from lessac (unclear)",
                LicenseStatus.UNCLEAR,
            ),
        )

    private fun skipped(
        id: String,
        why: String,
        status: LicenseStatus,
    ) = PiperVoice(
        id = id,
        displayName = id,
        description = "Not offered: $why",
        languageTag = "",
        license = why,
        licenseSources = emptyList(),
        licenseStatus = status,
        sourceUrl = "",
    )

    /** Voices the UI may offer: commercial-OK licence, both model and tokens present and pinned. */
    fun offered(voices: List<PiperVoice> = reviewed): List<PiperVoice> =
        voices.filter { v ->
            v.licenseStatus == LicenseStatus.COMMERCIAL_OK &&
                v.files.map { it.name }.containsAll(listOf(PiperVoice.MODEL_FILE, PiperVoice.TOKENS_FILE)) &&
                v.files.all { it.isPinned }
        }
}
