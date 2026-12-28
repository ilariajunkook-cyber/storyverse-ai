package com.storyverse.ai.data.voice

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class VoiceException(message: String) : Exception(message)

object VoiceStudio {
    private const val UTTERANCE_ID = "storyverse_line"

    private fun localeFor(language: String): Locale =
        if (language.startsWith("en")) Locale.US else Locale("ar")

    suspend fun synthesize(context: Context, text: String, language: String, outFile: File): File {
        if (text.isBlank()) throw VoiceException("empty_text")
        outFile.parentFile?.mkdirs()
        if (outFile.exists()) outFile.delete()

        return suspendCancellableCoroutine { cont ->
            var handled = false
            var ttsRef: TextToSpeech? = null

            fun finish(result: Result<File>) {
                if (handled) return
                handled = true
                val t = ttsRef
                ttsRef = null
                runCatching { t?.shutdown() }
                result.fold(
                    onSuccess = { cont.resume(it) },
                    onFailure = { cont.resumeWithException(it) }
                )
            }

            val listener = TextToSpeech.OnInitListener { status ->
                if (status != TextToSpeech.SUCCESS) {
                    finish(Result.failure(VoiceException("tts_init_failed")))
                    return@OnInitListener
                }
                val tts = ttsRef ?: return@OnInitListener
                var res = tts.setLanguage(localeFor(language))
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    if (language.startsWith("ar")) {
                        val eg = runCatching { tts.setLanguage(Locale("ar", "EG")) }.getOrDefault(res)
                        if (eg != TextToSpeech.LANG_MISSING_DATA && eg != TextToSpeech.LANG_NOT_SUPPORTED) res = eg
                    }
                }
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    val code = if (language.startsWith("en")) "missing_english" else "missing_arabic"
                    finish(Result.failure(VoiceException(code)))
                    return@OnInitListener
                }
                tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}

                    override fun onDone(utteranceId: String?) {
                        if (outFile.exists() && outFile.length() > 0) {
                            finish(Result.success(outFile))
                        } else {
                            finish(Result.failure(VoiceException("empty_audio")))
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        finish(Result.failure(VoiceException("synth_failed")))
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        finish(Result.failure(VoiceException("synth_failed")))
                    }
                })
                val params = Bundle().apply {
                    putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, UTTERANCE_ID)
                }
                val started = try {
                    tts.synthesizeToFile(text, params, outFile, UTTERANCE_ID)
                } catch (e: Exception) {
                    finish(Result.failure(VoiceException("synth_start_failed")))
                    return@OnInitListener
                }
                if (started != TextToSpeech.SUCCESS) {
                    finish(Result.failure(VoiceException("synth_start_failed")))
                }
            }

            val tts = TextToSpeech(context.applicationContext, listener)
            ttsRef = tts
            cont.invokeOnCancellation {
                val t = ttsRef
                ttsRef = null
                runCatching { t?.shutdown() }
            }
        }
    }
}
