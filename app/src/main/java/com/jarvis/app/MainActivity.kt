package com.jarvis.app

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var estado: TextView
    private var escuchando = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val capa = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 96, 48, 48)
        }
        estado = TextView(this).apply { textSize = 16f }
        fun boton(texto: String, accion: () -> Unit) = Button(this).apply {
            this.text = texto
            setOnClickListener { accion() }
            capa.addView(this)
        }
        capa.addView(TextView(this).apply { text = "JARVIS"; textSize = 28f })
        boton("1. Dar permiso de micrófono y notificaciones") { pedirPermisos() }
        boton("2. Activar servicio de accesibilidad") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        boton("Configuración y permisos") {
            startActivity(Intent(this, ConfigActivity::class.java))
        }
        boton("Iniciar / detener escucha") { alternar() }
        capa.addView(estado)
        setContentView(capa)
    }

    override fun onResume() {
        super.onResume()
        actualizar()
    }

    private fun pedirPermisos() {
        val pendientes = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (android.os.Build.VERSION.SDK_INT >= 33) pendientes.add(Manifest.permission.POST_NOTIFICATIONS)
        requestPermissions(pendientes.toTypedArray(), 1)
    }

    private fun alternar() {
        val micOk = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (!micOk) { pedirPermisos(); return }
        val i = Intent(this, VoiceService::class.java)
        if (escuchando) stopService(i) else startForegroundService(i)
        escuchando = !escuchando
        actualizar()
    }

    private fun actualizar() {
        val acc = if (JarvisAccessibilityService.instance != null) "activo" else "NO activo"
        estado.text = "\nAccesibilidad: $acc\nEscucha: ${if (escuchando) "encendida" else "apagada"}\n\n" +
            "Prueba: di la palabra de activación y luego una orden. Ej.: «Jarvis, abre YouTube»."
    }
}