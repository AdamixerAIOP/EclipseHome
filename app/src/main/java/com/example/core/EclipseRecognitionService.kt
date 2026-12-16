package com.example.core

import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionService
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log

/**
 * Required RecognitionService companion declared in `voice_interaction_service.xml` so Android
 * OEM ROMs (Pixel, Samsung One UI, AOSP) treat [EclipseVoiceInteractionService] as a complete,
 * eligible Default Digital Assistant for Home button long-press / corner-swipe invocation.
 */
class EclipseRecognitionService : RecognitionService() {

    private var delegatedRecognizer: SpeechRecognizer? = null

    override fun onStartListening(recognizerIntent: Intent?, listener: Callback?) {
        val ctx = applicationContext
        val externalComponent = SafeSpeechRecognizerFactory.resolveExternalRecognitionComponent(ctx)
        if (externalComponent == null) {
            Log.w(TAG, "No external RecognitionService found; avoiding self-recursion.")
            runCatching { listener?.error(SpeechRecognizer.ERROR_CLIENT) }
            return
        }
        runCatching {
            delegatedRecognizer?.destroy()
            val sr = SpeechRecognizer.createSpeechRecognizer(ctx, externalComponent)
            delegatedRecognizer = sr
            sr.setRecognitionListener(object : android.speech.RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    runCatching { listener?.readyForSpeech(params ?: Bundle.EMPTY) }
                }

                override fun onBeginningOfSpeech() {
                    runCatching { listener?.beginningOfSpeech() }
                }

                override fun onRmsChanged(rmsdB: Float) {
                    runCatching { listener?.rmsChanged(rmsdB) }
                }

                override fun onBufferReceived(buffer: ByteArray?) {
                    runCatching { listener?.bufferReceived(buffer ?: ByteArray(0)) }
                }

                override fun onEndOfSpeech() {
                    runCatching { listener?.endOfSpeech() }
                }

                override fun onError(error: Int) {
                    runCatching { listener?.error(error) }
                }

                override fun onResults(results: Bundle?) {
                    runCatching { listener?.results(results ?: Bundle.EMPTY) }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    runCatching { listener?.partialResults(partialResults ?: Bundle.EMPTY) }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })
            val safeIntent = recognizerIntent ?: Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            }
            sr.startListening(safeIntent)
        }.onFailure { err ->
            Log.w(TAG, "RecognitionService start failed", err)
            runCatching { listener?.error(SpeechRecognizer.ERROR_CLIENT) }
        }
    }

    override fun onCancel(listener: Callback?) {
        runCatching { delegatedRecognizer?.cancel() }
    }

    override fun onStopListening(listener: Callback?) {
        runCatching { delegatedRecognizer?.stopListening() }
    }

    override fun onDestroy() {
        runCatching { delegatedRecognizer?.destroy() }
        delegatedRecognizer = null
        super.onDestroy()
    }

    companion object {
        private const val TAG = "EclipseRecogService"
    }
}
