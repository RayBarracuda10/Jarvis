package com.jarvis.app

import android.Manifest
import android.app.Activity
import android.app.role.RoleManager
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
    private val roleRequest = 42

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
        boton("2. Elegir Jarvis como asistente predeterminado") { solicitarAsistente() }
        boton("3. Activar servicio de accesibilidad") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        boton("Configuración y permisos") { startActivity(Intent(this, ConfigActivity::class.java)) }
        boton("Iniciar / detener escucha manual") { alternar() }
        capa.addView(estado)
        setContentView(capa)
    }

    override fun onResume() {
        super.onResume()
        actualizar()
    }

    private fun solicitarAsistente() {
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            val roles = getSystemService(RoleManager::class.java)
            if (roles.isRoleAvailable(RoleManager.ROLE_ASSISTANT)) {
                if (!roles.isRoleHeld(RoleManager.ROLE_ASSISTANT)) {
                    startActivityForResult(roles.createRequestRoleIntent(RoleManager.ROLE_ASSISTANT), roleRequest)
                } else actualizar()
            } else startActivity(Intent(Settings.ACTION_VOICE_INPUT_SETTINGS))
        } else startActivity(Intent(Settings.ACTION_VOICE_INPUT_SETTINGS))
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == roleRequest) actualizar()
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
        val asistente = if (android.os.Build.VERSION.SDK_INT >= 29) {
            val roles = getSystemService(RoleManager::class.java)
            if (roles.isRoleHeld(RoleManager.ROLE_ASSISTANT)) "Jarvis es el asistente predeterminado"
            else "No seleccionado (necesario para la integración del sistema)"
        } else "Requiere selección desde ajustes del asistente"
        estado.text = "\nAsistente: $asistente\nAccesibilidad: $acc\n" +
            "Escucha manual: " + (if (escuchando) "encendida" else "apagada") + "\n\n" +
            "La selección como asistente integra Jarvis con Android. La palabra de activación personalizada depende del soporte de hotword del dispositivo."
    }
}