package com.jarvis.app

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import java.util.Locale

class JarvisAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        var instance: JarvisAccessibilityService? = null
    }

    override fun onServiceConnected() {
        instance = this
    }

    override fun onUnbind(intent: Intent?): Boolean {
        instance = null
        return super.onUnbind(intent)
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private var reinicioEnCurso = false

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (!reinicioEnCurso) return
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ||
            event?.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
            intentarSeleccionarReinicio(0)
        }
    }
    override fun onInterrupt() {}

    /** Abre una app instalada buscando por su nombre. */
    fun abrirApp(nombre: String): Boolean {
        val pm = packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val buscado = nombre.lowercase(Locale("es")).trim()
        val apps = pm.queryIntentActivities(intent, 0)
        val match = apps.firstOrNull { it.loadLabel(pm).toString().lowercase(Locale("es")) == buscado }
            ?: apps.firstOrNull { it.loadLabel(pm).toString().lowercase(Locale("es")).contains(buscado) }
            ?: return false
        val launch = pm.getLaunchIntentForPackage(match.activityInfo.packageName) ?: return false
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(launch)
        return true
    }

    /** Toca el elemento cuyo texto o descripción coincide. */
    fun tocarTexto(texto: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val nodos = root.findAccessibilityNodeInfosByText(texto)
        for (nodo in nodos) {
            var n: AccessibilityNodeInfo? = nodo
            while (n != null && !n.isClickable) n = n.parent
            if (n != null && n.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
        }
        return false
    }

    /** Escribe en el campo de texto enfocado (o en el primero editable). */
    fun escribir(texto: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val campo = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            ?: primerEditable(root)
            ?: return false
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, texto)
        }
        return campo.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    /** Pulsa Enter/Buscar del teclado (Android 11+). */
    fun pulsarEnter(): Boolean {
        val root = rootInActiveWindow ?: return false
        val campo = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return false
        return campo.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
    }

    fun scroll(abajo: Boolean): Boolean {
        val root = rootInActiveWindow ?: return false
        val accion = if (abajo) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
        else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        val nodo = primerDesplazable(root) ?: return false
        return nodo.performAction(accion)
    }

    /** Abre el menú de energía y selecciona Reiniciar si Samsung lo expone a Accesibilidad. */
    fun solicitarReinicio(): Boolean {
        if (reinicioEnCurso) return true
        reinicioEnCurso = true
        val abierto = performGlobalAction(GLOBAL_ACTION_POWER_DIALOG)
        if (!abierto) {
            reinicioEnCurso = false
            return false
        }
        mainHandler.postDelayed({ intentarSeleccionarReinicio(0) }, 700)
        return true
    }

    private fun intentarSeleccionarReinicio(intento: Int) {
        if (!reinicioEnCurso) return
        val root = rootInActiveWindow
        val paquete = root?.packageName?.toString().orEmpty()
        if (root != null && paquete.contains("systemui", true)) {
            val objetivo = buscarTexto(root, listOf("reiniciar", "restart"))
            if (objetivo != null) {
                var clicable: AccessibilityNodeInfo? = objetivo
                while (clicable != null && !clicable.isClickable) clicable = clicable.parent
                if (clicable?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true) {
                    reinicioEnCurso = false
                    return
                }
            }
        }
        if (intento >= 8) {
            reinicioEnCurso = false
            return
        }
        mainHandler.postDelayed({ intentarSeleccionarReinicio(intento + 1) }, 450)
    }

    private fun buscarTexto(nodo: AccessibilityNodeInfo, palabras: List<String>): AccessibilityNodeInfo? {
        val texto = nodo.text?.toString()?.trim()?.lowercase(Locale.ROOT).orEmpty()
        val descripcion = nodo.contentDescription?.toString()?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (palabras.any { texto == it || descripcion == it }) return nodo
        for (i in 0 until nodo.childCount) {
            val encontrado = nodo.getChild(i)?.let { buscarTexto(it, palabras) }
            if (encontrado != null) return encontrado
        }
        return null
    }

    fun atras() = performGlobalAction(GLOBAL_ACTION_BACK)
    fun inicio() = performGlobalAction(GLOBAL_ACTION_HOME)

    /** Resumen de los textos visibles en pantalla. */
    fun leerPantalla(max: Int = 20): String {
        val root = rootInActiveWindow ?: return ""
        val textos = mutableListOf<String>()
        recoger(root, textos)
        return textos.distinct().take(max).joinToString(". ")
    }

    private fun recoger(n: AccessibilityNodeInfo?, out: MutableList<String>) {
        if (n == null) return
        val t = n.text?.toString() ?: n.contentDescription?.toString()
        if (!t.isNullOrBlank()) out.add(t)
        for (i in 0 until n.childCount) recoger(n.getChild(i), out)
    }

    private fun primerEditable(n: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (n == null) return null
        if (n.isEditable) return n
        for (i in 0 until n.childCount) primerEditable(n.getChild(i))?.let { return it }
        return null
    }

    private fun primerDesplazable(n: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (n == null) return null
        if (n.isScrollable) return n
        for (i in 0 until n.childCount) primerDesplazable(n.getChild(i))?.let { return it }
        return null
    }
}
