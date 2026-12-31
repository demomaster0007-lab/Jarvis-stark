package com.example.service

import android.os.Bundle
import android.service.voice.VoiceInteractionService
import android.service.voice.VoiceInteractionSession
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val VIS_TAG = "UltronVoiceInteraction"

/**
 * Official Android VoiceInteractionService making ULTRON selectable in
 * Settings → Default Apps → Digital Assistant App (Android 10–15 / Realme UI).
 *
 * NOTE: Hardware DSP always-on screen-off hotword detection is restricted by Android
 * to privileged system-signed apps. Non-system apps receive invocation via power-button
 * long-press, corner-swipe gesture, home-button long-press, or foreground "Hey ULTRON" standby.
 */
class UltronVoiceInteractionService : VoiceInteractionService() {

    override fun onCreate() {
        super.onCreate()
        activeInstance = this
        _isBound.value = true
    }

    override fun onReady() {
        super.onReady()
        activeInstance = this
        _isBound.value = true
        _isReady.value = true
        Log.i(VIS_TAG, "ULTRON VoiceInteractionService ready as system assistant.")
    }

    override fun onLaunchVoiceAssistFromKeyguard() {
        super.onLaunchVoiceAssistFromKeyguard()
        Log.i(VIS_TAG, "Launched voice assist from keyguard.")
        triggerSessionInternal(
            args = Bundle().apply { putBoolean(ARG_FROM_KEYGUARD, true) },
            flags = VoiceInteractionSession.SHOW_WITH_ASSIST or VoiceInteractionSession.SHOW_SOURCE_ASSIST_GESTURE
        )
    }

    override fun onShutdown() {
        _isReady.value = false
        _isBound.value = false
        if (activeInstance === this) activeInstance = null
        super.onShutdown()
    }

    override fun onDestroy() {
        _isReady.value = false
        _isBound.value = false
        if (activeInstance === this) activeInstance = null
        super.onDestroy()
    }

    private fun triggerSessionInternal(args: Bundle?, flags: Int): Boolean {
        return runCatching {
            _lastInvokedAt.value = System.currentTimeMillis()
            showSession(args ?: Bundle(), flags)
            true
        }.getOrElse { err ->
            Log.w(VIS_TAG, "showSession failed: ${err.message}")
            false
        }
    }

    companion object {
        const val ARG_FROM_KEYGUARD = "from_keyguard"
        const val ARG_INITIAL_PROMPT = "initial_prompt"

        @Volatile
        private var activeInstance: UltronVoiceInteractionService? = null

        private val _isBound = MutableStateFlow(false)
        val isBound: StateFlow<Boolean> = _isBound.asStateFlow()

        private val _isReady = MutableStateFlow(false)
        val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

        private val _lastInvokedAt = MutableStateFlow(0L)
        val lastInvokedAt: StateFlow<Long> = _lastInvokedAt.asStateFlow()

        fun showAssistantSession(args: Bundle? = null): Boolean {
            val svc = activeInstance ?: return false
            val flags = VoiceInteractionSession.SHOW_WITH_ASSIST or VoiceInteractionSession.SHOW_SOURCE_APPLICATION
            return svc.triggerSessionInternal(args, flags)
        }
    }
}
