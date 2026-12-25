package com.mananpatel.voicebridge

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume

/**
 * The phone's own text-to-speech engine: free, no API key, a standard voice (not the
 * speaker's). Which languages it can speak depends on the voices installed on the phone.
 */
class AndroidTts(context: Context) : TtsProvider {

    private val ready = CompletableDeferred<Boolean>()
    private val tts = TextToSpeech(context.applicationContext) { status ->
        ready.complete(status == TextToSpeech.SUCCESS)
    }

    override suspend fun speak(text: String, language: Language): SpeechResult {
        if (withTimeoutOrNull(ENGINE_START_MS) { ready.await() } != true) return SpeechResult.FAILED
        // LANG_MISSING_DATA and LANG_NOT_SUPPORTED are both below LANG_AVAILABLE.
        if (tts.setLanguage(Locale.forLanguageTag(language.tag)) < TextToSpeech.LANG_AVAILABLE) {
            return SpeechResult.VOICE_MISSING
        }
        return suspendCancellableCoroutine { cont ->
            val id = UUID.randomUUID().toString()
            fun finish(utteranceId: String?, result: SpeechResult) {
                if (utteranceId == id && cont.isActive) cont.resume(result)
            }
            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) = Unit
                override fun onDone(utteranceId: String?) = finish(utteranceId, SpeechResult.SPOKEN)

                @Deprecated("Replaced by onError(String, Int)")
                override fun onError(utteranceId: String?) = finish(utteranceId, SpeechResult.FAILED)

                override fun onError(utteranceId: String?, errorCode: Int) = finish(
                    utteranceId,
                    if (errorCode == TextToSpeech.ERROR_NOT_INSTALLED_YET) SpeechResult.VOICE_MISSING
                    else SpeechResult.FAILED,
                )

                override fun onStop(utteranceId: String?, interrupted: Boolean) =
                    finish(utteranceId, SpeechResult.FAILED)
            })
            cont.invokeOnCancellation { tts.stop() }
            if (tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, id) != TextToSpeech.SUCCESS) {
                finish(id, SpeechResult.FAILED)
            }
        }
    }

    override fun shutdown() = tts.shutdown()

    private companion object {
        const val ENGINE_START_MS = 5_000L
    }
}
