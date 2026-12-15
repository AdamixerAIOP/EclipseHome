package com.example.core

import android.service.voice.VoiceInteractionService

/**
 * Registers EclipseHome as an eligible Android Default Digital Assistant (`ROLE_ASSISTANT`)
 * so long-pressing the phone Home button triggers [EclipseVoiceInteractionSessionService].
 */
class EclipseVoiceInteractionService : VoiceInteractionService() {
    override fun onReady() {
        super.onReady()
    }
}
