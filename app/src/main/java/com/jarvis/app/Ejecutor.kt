package com.jarvis.app

import java.util.Locale

/** Interpreta la orden de voz y la ejecuta. Aquí se conectará Claude más adelante. */
object Ejecutor {

    private var pendiente: (() -> Unit)? = null
    private val sensibles = listOf(
        "borrar", "borra", "eliminar", "elimina", "enviar", "envía", "envia", "pagar", "paga"
    )
    private val afirmativo = Regex("^(sí|si|confirmo|adelante|dale)\\b")

    fun requiereConfirmacion(): Boolean = pendiente != null

    fun procesar(original: String, hablar: (String) -> Unit) {
        val t = original.lowercase(Locale("es")).trim().trimEnd('.', ',')
        val s = JarvisAccessibilityService.instance
        if (s == null) {
            hablar("Primero activa el servicio de accesibilidad de Jarvis")
            return
        }

        pendiente?.let { accion ->
            pendiente = null
            if (afirmativo.containsMatchIn(t)) accion()
            else if (t == "cancelar" || t == "no") hablar("Cancelado")
            else {
                pendiente = accion
                hablar("No entendí. Di confirmo o cancelar.")
            }
            return
        }

        if (t.contains("reinicia") || t.contains("reiniciar") || t.contains("reinicio")) {
            pendiente = {
                hacer {
                    if (s.solicitarReinicio()) hablar("Abriendo el menú de reinicio")
                    else hablar("Android no permitió abrir el menú de energía")
                }
            }
            hablar("Voy a reiniciar el teléfono. Di confirmo para continuar o cancelar para detenerlo.")
            return
        }

        Regex("^abre (.+?) y busca (.+)$").find(t)?.let { m ->
            val app = m.groupValues[1].removePrefix("la aplicación ").removePrefix("la app ")
            val consulta = m.groupValues[2]
            hacer {
                if (!s.abrirApp(app)) { hablar("No encontré $app"); return@hacer }
                Thread.sleep(3000)
                s.tocarTexto("Buscar")
                Thread.sleep(1000)
                s.escribir(consulta)
                Thread.sleep(500)
                s.pulsarEnter()
                hablar("Buscando $consulta en $app")
            }
            return
        }
        Regex("^abre (.+)$").find(t)?.let { m ->
            val app = m.groupValues[1].removePrefix("la aplicación ").removePrefix("la app ")
            hacer { hablar(if (s.abrirApp(app)) "Abriendo $app" else "No encontré $app") }
            return
        }
        Regex("^busca (.+)$").find(t)?.let { m ->
            val consulta = m.groupValues[1]
            hacer {
                s.tocarTexto("Buscar")
                Thread.sleep(1000)
                s.escribir(consulta)
                Thread.sleep(500)
                s.pulsarEnter()
                hablar("Buscando $consulta")
            }
            return
        }
        Regex("^(toca|pulsa|haz clic en) (.+)$").find(t)?.let { m ->
            val objetivo = m.groupValues[2]
            val accion = { hacer { hablar(if (s.tocarTexto(objetivo)) "Hecho" else "No encontré $objetivo") } }
            if (sensibles.any { objetivo.contains(it) }) {
                pendiente = accion
                hablar("¿Confirmas que toque $objetivo? Di sí para continuar")
            } else accion()
            return
        }
        Regex("^escribe (.+)$").find(t)?.let { m ->
            hacer { hablar(if (s.escribir(m.groupValues[1])) "Escrito" else "No hay un campo de texto") }
            return
        }
        when {
            t.contains("baja") || t.contains("abajo") -> hacer { s.scroll(true) }
            t.contains("sube") || t.contains("arriba") -> hacer { s.scroll(false) }
            t.contains("atrás") || t.contains("atras") || t.contains("vuelve") -> hacer { s.atras() }
            t.contains("inicio") -> hacer { s.inicio() }
            t.contains("pantalla") -> hacer {
                val txt = s.leerPantalla()
                hablar(if (txt.isBlank()) "No veo texto en pantalla" else txt)
            }
            else -> hablar("No entendí la orden")
        }
    }

    private fun hacer(bloque: () -> Unit) {
        Thread { bloque() }.start()
    }
}
