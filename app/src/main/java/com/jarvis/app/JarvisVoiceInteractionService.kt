package com.jarvis.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.service.voice.VoiceInteractionService
import android.util.Log

/** Android mantiene enlazado este servicio cuando Jarvis es el asistente predeterminado. */
class JarvisVoiceInteractionService : VoiceInteractionService() {
    override fun onReady() {
        super.onReady()
        getSharedPreferences("jarvis_config", MODE_PRIVATE).edit()
            .putBoolean("assistant_service_ready", true).apply()
        // VoiceInteractionService puede iniciar el servicio de micrófono desde segundo plano.
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            try {
                startForegroundService(Intent(this, VoiceService::class.java))
            } catch (e: Exception) {
                Log.e("Jarvis", "No se pudo iniciar la escucha al activar el asistente", e)
            }
        }
    }

    override fun onShutdown() {
        getSharedPreferences("jarvis_config", MODE_PRIVATE).edit()
            .putBoolean("assistant_service_ready", false).apply()
        stopService(Intent(this, VoiceService::class.java))
        super.onShutdown()
    }
}
