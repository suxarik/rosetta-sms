package com.rosetta.sms.core

import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.languageid.LanguageIdentificationOptions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

sealed interface TResult {
    data class Ok(val text: String, val from: String, val to: String) : TResult
    /** Message is already in the target language. */
    data class Same(val lang: String) : TResult
    /** Language could not be detected (too short / ambiguous / unsupported). */
    data object Undetermined : TResult
    data class Failed(val error: Throwable) : TResult
}

/** On-device language detection + translation (ML Kit). Nothing here touches a server except model downloads. */
class TranslationEngine {
    private val langId by lazy {
        LanguageIdentification.getClient(
            LanguageIdentificationOptions.Builder().setConfidenceThreshold(0.4f).build()
        )
    }
    private val translators = ConcurrentHashMap<String, Translator>()
    private val modelManager get() = RemoteModelManager.getInstance()

    /**
     * @return ML Kit translate-language code (with a "-Latn" suffix when the text is that language typed in
     * Latin letters, e.g. "ka-Latn"), or null if undetermined / unsupported.
     */
    suspend fun detect(text: String): String? {
        if (Translit.looksLikeRomanizedGeorgian(text)) return "ka-Latn"
        val tag = langId.identifyLanguage(text).await()
        if (tag == "und") return null
        if (Translit.isRomanized(tag)) {
            // Romanised text of a language we can't convert back (Arabic, Hindi…) would be mistranslated.
            return Translit.base(tag).takeIf { it in Translit.supported }?.let { it + Translit.SUFFIX }
        }
        return TranslateLanguage.fromLanguageTag(tag)
            ?: TranslateLanguage.fromLanguageTag(tag.substringBefore('-'))
    }

    suspend fun translate(text: String, to: String, from: String? = null, wifiOnly: Boolean = false): TResult {
        return try {
            val detected = from ?: detect(text) ?: return TResult.Undetermined
            val src = Translit.base(detected)
            // Latin-letter text in a language with its own script: convert to that script first.
            val romanized = Translit.isRomanized(detected) || (src in Translit.supported && Translit.isMostlyLatin(text))
            val input = if (romanized) Translit.toNative(text, src) else text
            val shown = if (romanized) src + Translit.SUFFIX else src
            if (src == to) return if (romanized) TResult.Ok(input, shown, to) else TResult.Same(src)
            val translator = translators.getOrPut("$src>$to") {
                Translation.getClient(
                    TranslatorOptions.Builder().setSourceLanguage(src).setTargetLanguage(to).build()
                )
            }
            translator.downloadModelIfNeeded(conditions(wifiOnly)).await()
            TResult.Ok(translator.translate(input).await(), shown, to)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            TResult.Failed(e)
        }
    }

    suspend fun downloadedLanguages(): Set<String> =
        modelManager.getDownloadedModels(TranslateRemoteModel::class.java).await().map { it.language }.toSet()

    suspend fun downloadLanguage(code: String, wifiOnly: Boolean) {
        modelManager.download(TranslateRemoteModel.Builder(code).build(), conditions(wifiOnly)).await()
    }

    suspend fun deleteLanguage(code: String) {
        modelManager.deleteDownloadedModel(TranslateRemoteModel.Builder(code).build()).await()
    }

    private fun conditions(wifiOnly: Boolean) =
        DownloadConditions.Builder().apply { if (wifiOnly) requireWifi() }.build()
}

object Langs {
    fun name(code: String): String {
        val base = Locale.forLanguageTag(Translit.base(code)).getDisplayLanguage(Locale.getDefault()).ifBlank { code }
            .replaceFirstChar { it.uppercase() }
        return if (Translit.isRomanized(code)) "$base (Latin letters)" else base
    }

    /** All languages ML Kit can translate, sorted by localized name. */
    val all: List<String> by lazy { TranslateLanguage.getAllLanguages().sortedBy { name(it) } }
}
