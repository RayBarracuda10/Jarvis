package com.jarvis.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.text.Normalizer
import java.util.Locale

class VoiceService : Service(), TextToSpeech.OnInitListener {
    private val main = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsListo = false
    private var hablando = false
    private var activo = true
    private val apagarPorInactividad = Runnable { stopSelf() }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val canal = "jarvis_voz"
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(canal, "Jarvis escuchando", NotificationManager.IMPORTANCE_LOW))
        val notif = Notification.Builder(this, canal)
            .setContentTitle("Jarvis")
            .setContentText("Esperando la palabra de activación")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now).build()
        if (Build.VERSION.SDK_INT >= 29) startForeground(1, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        else startForeground(1, notif)
        programarApagado()
        tts = TextToSpeech(this, this)
        main.post { iniciarReconocedor() }
    }

    private fun minutosInactividad(): Int =
        getSharedPreferences("jarvis_config", MODE_PRIVATE).getInt("timeout_minutos", 5)

    private fun programarApagado() {
        main.removeCallbacks(apagarPorInactividad)
        val minutos = minutosInactividad()
        if (minutos > 0) main.postDelayed(apagarPorInactividad, minutos * 60_000L)
    }

    private fun registrarActividad() = programarApagado()

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale("es", "ES")
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String?) {}
                override fun onDone(id: String?) {
                    hablando = false
                    main.post { escuchar() }
                }
                @Deprecated("Deprecated in Java")
                override fun onError(id: String?) {
                    hablando = false
                    main.post { escuchar() }
                }
            })
            ttsListo = true
        }
    }

    private fun hablar(texto: String) {
        if (!ttsListo) return
        hablando = true
        main.post { recognizer?.cancel() }
        tts?.speak(texto, TextToSpeech.QUEUE_FLUSH, null, "jarvis")
    }

    private fun normalizar(texto: String): String =
        Normalizer.normalize(texto.lowercase(Locale("es")), Normalizer.Form.NFD)
            .replace("\\p{Mn}+".toRegex(), "").trim()

    private fun procesarSiActivado(texto: String) {
        val preferencia = getSharedPreferences("jarvis_config", MODE_PRIVATE)
        val palabra = preferencia.getString("wake_word", "Jarvis")?.trim().orEmpty().ifBlank { "Jarvis" }
        val normal = normalizar(texto)
        val activador = normalizar(palabra)
        val indice = normal.indexOf(activador)
        if (indice < 0) return
        registrarActividad()
        val orden = normal.substring(indice + activador.length).trim().trimStart(',', '.', ' ')
        if (orden.isBlank()) hablar("Te escucho")
        else Ejecutor.procesar(orden) { hablar(it) }
    }

    private fun iniciarReconocedor() {
        recognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onResults(results: Bundle?) {
                    val texto = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    if (!texto.isNullOrBlank()) procesarSiActivado(texto)
                    if (!hablando) escucharConRetardo(400)
                }
                override fun onError(error: Int) { if (!hablando) escucharConRetardo(700) }
                override fun onReadyForSpeech(p: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }
        escuchar()
    }

    private fun escucharConRetardo(ms: Long) = main.postDelayed({ escuchar() }, ms)

    private fun escuchar() {
        if (!activo || hablando) return
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-ES")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        }
        try { recognizer?.startListening(i) } catch (_: Exception) { escucharConRetardo(1000) }
    }

    override fun onDestroy() {
        activo = false
        main.removeCallbacksAndMessages(null)
        recognizer?.destroy()
        tts?.shutdown()
        super.onDestroy()
    }
}