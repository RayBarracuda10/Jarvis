package com.jarvis.app
import android.content.Context
import android.service.voice.VoiceInteractionSession
import android.view.View
import android.widget.TextView

class JarvisVoiceInteractionSession(context: Context) : VoiceInteractionSession(context) {
    private val sessionContext = context

    override fun onCreateContentView(): View = TextView(sessionContext).apply {
        text = "Jarvis está listo. La activación por palabra personalizada requiere soporte de detección de voz del dispositivo."
        textSize = 18f
        setPadding(32, 32, 32, 32)
    }
}
