package com.jarvis.app
import android.service.voice.VoiceInteractionService

/** Android enlaza este servicio cuando el usuario selecciona Jarvis como asistente. */
class JarvisVoiceInteractionService : VoiceInteractionService() {
    override fun onReady() {
        super.onReady()
        getSharedPreferences("jarvis_config", MODE_PRIVATE).edit().putBoolean("assistant_service_ready", true).apply()
    }
    override fun onShutdown() {
        getSharedPreferences("jarvis_config", MODE_PRIVATE).edit().putBoolean("assistant_service_ready", false).apply()
        super.onShutdown()
    }
}