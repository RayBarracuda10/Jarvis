package com.jarvis.app

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

class ConfigActivity : Activity() {
    private lateinit var palabra: EditText
    private lateinit var espera: EditText
    private lateinit var estadoPermisos: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("jarvis_config", MODE_PRIVATE)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 48, 40, 40)
        }
        fun texto(s: String, size: Float = 16f) {
            root.addView(TextView(this).apply { text = s; textSize = size; setPadding(0, 12, 0, 8) })
        }
        fun boton(s: String, action: () -> Unit) {
            root.addView(Button(this).apply { text = s; setOnClickListener { action() } })
        }

        texto("CONFIGURACIÓN DE JARVIS", 23f)
        texto("Palabra o frase de activación")
        palabra = EditText(this).apply {
            setSingleLine(true)
            hint = "Ej.: Jarvis"
            setText(prefs.getString("wake_word", "Jarvis"))
        }
        root.addView(palabra)
        texto("Tiempo de espera por inactividad (minutos)")
        espera = EditText(this).apply {
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            setSingleLine(true)
            hint = "0 = nunca"
            setText(prefs.getInt("timeout_minutos", 5).toString())
        }
        root.addView(espera)
        texto("Al agotarse el tiempo, Jarvis detendrá la escucha. Usa 0 para desactivar el apagado automático.")
        boton("Guardar configuración") {
            val nuevaPalabra = palabra.text.toString().trim()
            val minutos = espera.text.toString().toIntOrNull()
            if (nuevaPalabra.isBlank() || minutos == null || minutos < 0 || minutos > 1440) {
                espera.error = "Ingresa de 0 a 1440 minutos"
                if (nuevaPalabra.isBlank()) palabra.error = "Escribe una palabra de activación"
            } else {
                prefs.edit().putString("wake_word", nuevaPalabra)
                    .putInt("timeout_minutos", minutos).apply()
                android.widget.Toast.makeText(this, "Configuración guardada", android.widget.Toast.LENGTH_SHORT).show()
            }
        }

        texto("PERMISOS Y ACCESOS", 21f)
        estadoPermisos = TextView(this).apply { textSize = 15f }
        root.addView(estadoPermisos)
        boton("Solicitar permisos de micrófono y notificaciones") { solicitarPermisos() }
        boton("Abrir permisos de la aplicación") {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
        }
        boton("Abrir ajustes de Accesibilidad") { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        boton("Actualizar estado de permisos") { actualizarPermisos() }
        setContentView(root)
        actualizarPermisos()
    }

    override fun onResume() {
        super.onResume()
        if (::estadoPermisos.isInitialized) actualizarPermisos()
    }

    private fun solicitarPermisos() {
        val lista = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= 33) lista.add(Manifest.permission.POST_NOTIFICATIONS)
        requestPermissions(lista.toTypedArray(), 21)
    }

    private fun actualizarPermisos() {
        fun estado(permission: String): String =
            if (checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED) "Concedido" else "No concedido"
        val micro = estado(Manifest.permission.RECORD_AUDIO)
        val notif = if (Build.VERSION.SDK_INT >= 33) estado(Manifest.permission.POST_NOTIFICATIONS) else "No requerido en esta versión"
        val accesibilidad = try {
            Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
                ?.contains(packageName, ignoreCase = true) == true
        } catch (_: Exception) { false }
        estadoPermisos.text = "• Micrófono: $micro\n" +
            "• Notificaciones: $notif\n" +
            "• Internet: incluido (permiso normal, se concede automáticamente)\n" +
            "• Servicio en primer plano: incluido (permiso del sistema)\n" +
            "• Accesibilidad: ${if (accesibilidad) "Activada" else "Desactivada"}\n\n" +
            "Nota: Android puede limitar el uso del micrófono en segundo plano. Esta pantalla muestra permisos declarados y accesos especiales; no concede permisos por sí sola."
    }
}