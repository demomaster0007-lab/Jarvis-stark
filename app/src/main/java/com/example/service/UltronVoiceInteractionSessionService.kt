package com.example.service

import android.os.Bundle
import android.service.voice.VoiceInteractionSession
import android.service.voice.VoiceInteractionSessionService

/**
 * Factory service instantiating ULTRON's floating VoiceInteractionSession overlay
 * whenever the user triggers the system digital assistant gesture.
 */
class UltronVoiceInteractionSessionService : VoiceInteractionSessionService() {
    override fun onNewSession(args: Bundle?): VoiceInteractionSession {
        return UltronVoiceInteractionSession(this)
    }
}
