package com.example.service

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognitionService
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.core.content.ContextCompat

private const val RECOG_TAG = "UltronRecognitionSvc"

/**
 * RecognitionService referenced by res/xml/voice_interaction_service.xml so Android 10–15
 * and Realme UI recognize ULTRON as a complete Digital Assistant implementation.
 * Safely delegates recognition to the device's on-device or non-self system speech engine
 * to prevent infinite self-binding recursion.
 */
class UltronRecognitionService : RecognitionService() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var delegate: SpeechRecognizer? = null

    override fun onStartListening(recognizerIntent: Intent?, listener: Callback?) {
        if (listener == null) return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            runCatching { listener.error(SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) }
            return
        }
        mainHandler.post {
            stopDelegate()
            val sr = createNonSelfRecognizer()
            if (sr == null) {
                runCatching { listener.error(SpeechRecognizer.ERROR_CLIENT) }
                return@post
            }
            delegate = sr
            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    runCatching { listener.readyForSpeech(params) }
                }

                override fun onBeginningOfSpeech() {
                    runCatching { listener.beginningOfSpeech() }
                }

                override fun onRmsChanged(rmsdB: Float) {
                    runCatching { listener.rmsChanged(rmsdB) }
                }

                override fun onBufferReceived(buffer: ByteArray?) {
                    runCatching { listener.bufferReceived(buffer) }
                }

                override fun onEndOfSpeech() {
                    runCatching { listener.endOfSpeech() }
                }

                override fun onError(error: Int) {
                    runCatching { listener.error(error) }
                }

                override fun onResults(results: Bundle?) {
                    runCatching { listener.results(results) }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    runCatching { listener.partialResults(partialResults) }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })
            runCatching {
                sr.startListening(recognizerIntent ?: Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH))
            }.onFailure { err ->
                Log.w(RECOG_TAG, "Delegate startListening failed: ${err.message}")
                runCatching { listener.error(SpeechRecognizer.ERROR_CLIENT) }
            }
        }
    }

    override fun onCancel(listener: Callback?) {
        mainHandler.post {
            runCatching { delegate?.cancel() }
            stopDelegate()
        }
    }

    override fun onStopListening(listener: Callback?) {
        mainHandler.post {
            runCatching { delegate?.stopListening() }
        }
    }

    override fun onDestroy() {
        stopDelegate()
        super.onDestroy()
    }

    private fun stopDelegate() {
        runCatching { delegate?.destroy() }
        delegate = null
    }

    private fun createNonSelfRecognizer(): SpeechRecognizer? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            SpeechRecognizer.isOnDeviceRecognitionAvailable(this)
        ) {
            return runCatching { SpeechRecognizer.createOnDeviceSpeechRecognizer(this) }.getOrNull()
        }
        val query = Intent(RecognitionService.SERVICE_INTERFACE)
        val candidates = runCatching {
            packageManager.queryIntentServices(query, PackageManager.GET_META_DATA)
        }.getOrDefault(emptyList())
        val externalService = candidates.firstOrNull { it.serviceInfo.packageName != packageName }
            ?: return null
        val component = ComponentName(externalService.serviceInfo.packageName, externalService.serviceInfo.name)
        return runCatching { SpeechRecognizer.createSpeechRecognizer(this, component) }.getOrNull()
    }
}
