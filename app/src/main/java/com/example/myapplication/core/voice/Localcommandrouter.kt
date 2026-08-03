package com.example.myapplication.core.voice

import android.util.Log
import com.example.myapplication.api.ActionDto

object LocalCommandRouter {

    private const val TAG = "LOCAL_ROUTER"
    private fun pick(vararg opciones: String): String = opciones.random()

    data class RouteResult(
        val actions: List<ActionDto>,
        val responseText: String,
        val isLocal: Boolean = true
    )

    data class RouteCandidate(
        val actions: List<ActionDto>,
        val responseText: String,
        val score: Int,
        val matchedKeywords: Int = 0
    )

    private val KNOWN_PACKAGES = mapOf(
        listOf("whatsapp", "watsap", "wasap")               to "com.whatsapp",
        listOf("telegram")                                   to "org.telegram.messenger",
        listOf("instagram", "insta")                         to "com.instagram.android",
        listOf("youtube", "you tube")                        to "com.google.android.youtube",
        listOf("tiktok", "tik tok")                          to "com.zhiliaoapp.musically",
        listOf("spotify")                                    to "com.spotify.music",
        listOf("netflix")                                    to "com.netflix.mediaclient",
        listOf("gmail", "correo", "email")                   to "com.google.android.gm",
        listOf("chrome", "navegador")                        to "com.android.chrome",
        listOf("maps", "google maps", "mapa", "mapas")       to "com.google.android.apps.maps",
        listOf("ajustes", "configuracion", "settings")       to "com.android.settings",
        listOf("play store", "playstore", "tienda")          to "com.android.vending",
        listOf("facebook")                                   to "com.facebook.katana",
        listOf("uber")                                       to "com.ubercab",
        listOf("zoom")                                       to "us.zoom.videomeetings",
        listOf("discord")                                    to "com.discord",
        listOf("twitter", "x")                               to "com.twitter.android",
        listOf("reloj", "clock", "alarma")                   to "com.android.deskclock",
        listOf("calculadora", "calculator")                  to "com.android.calculator2",
        listOf("camara", "camera", "camara")                 to "android.media.action.IMAGE_CAPTURE",
        listOf("galeria", "fotos", "photos")                 to "com.google.android.apps.photos",
        listOf("indrive", "in drive")                        to "sinet.startup.inDriver",
    )

    fun tryResolveLocally(texto: String): RouteResult? {
        val t = normalize(texto)
        Log.d(TAG, "Evaluando localmente: '$t'")

        val candidates = listOfNotNull(
            tryVolume(t),
            tryBrightness(t),
            tryTime(t),
            tryDate(t),
            tryWifi(t),
            tryBluetooth(t),
            tryFlashlight(t),
            tryGlobalAction(t),
            tryMediaControl(t),
            tryOpenWhatsAppChat(t),
            tryTypeAndSend(t),
            tryTypeText(t),
            trySendMessage(t),
            tryDismissNotifications(t),
            tryOpenApp(t),
            trySetAlarm(t),
            trySearchWeb(t),
            tryNavigate(t),
            tryPlayVideo(t),
            tryPlayMusic(t),
            tryOpenNotes(t),
            tryScreenshot(t)
        ).filter { it.score > 0 }

        if (candidates.isEmpty()) return null
        val best = candidates.maxByOrNull { it.score * 1000 + it.matchedKeywords } ?: return null
        Log.d(TAG, "Ganador: score=${best.score}, kw=${best.matchedKeywords}, actions=${best.actions.map { it.tipo }}")
        return RouteResult(actions = best.actions, responseText = best.responseText)
    }

    // ── Normalización ─────────────────────────────────────────────────────────
    private fun normalize(text: String): String {
        return text.lowercase()
            .replace("á", "a").replace("é", "e").replace("í", "i")
            .replace("ó", "o").replace("ú", "u").replace("ü", "u")
            .replace("ñ", "n")
            .replace(Regex("[^a-z0-9\\s%]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    // ── Volumen ───────────────────────────────────────────────────────────────
    private fun tryVolume(t: String): RouteCandidate? {
        val isVolume = t.contains("volumen") || t.contains("volume") ||
                t.contains("audio") || t.contains("sonido")
        val kw = countKeywords(t, "volumen", "volume", "audio", "sonido",
                "silencia", "silencio", "mute", "muda", "sube", "baja", "aumenta", "reduce")

        if (anyOf(t, "silencia", "silencio", "mute", "muda", "sin sonido")) {
            return RouteCandidate(
                actions = listOf(ActionDto("adjust_volume", mapOf("direction" to "down", "percent" to 0))),
                responseText = pick("Silenciando", "Dejo todo en silencio", "Mudo el sonido", "Sin volumen, listo"),
                score = 100, matchedKeywords = kw + 1
            )
        }

        val pctMatch = Regex("(?:volumen|audio|sonido).*?(\\d+)\\s*%").find(t)
            ?: Regex("(\\d+)\\s*%.*(?:volumen|audio|sonido)").find(t)
        if (pctMatch != null) {
            val pct = pctMatch.groupValues[1].toIntOrNull()?.coerceIn(0, 100) ?: return null
            val dir = if (pct >= 50) "up" else "down"
            return RouteCandidate(
                actions = listOf(ActionDto("adjust_volume", mapOf("direction" to dir, "percent" to pct))),
                responseText = pick("Volumen al $pct por ciento", "Dejo el volumen en $pct por ciento", "Ajustado a $pct por ciento", "Listo, $pct por ciento de volumen"),
                score = 100, matchedKeywords = kw + 1
            )
        }

        if (!isVolume) return null

        val isUp = anyOf(t, "sube", "subir", "aumenta", "aumentar", "mas", "mas alto", "maximo", "max")
        val isDown = anyOf(t, "baja", "bajar", "reduce", "reducir", "menos", "minimo", "min")

        return when {
            isUp -> RouteCandidate(
                actions = listOf(ActionDto("adjust_volume", mapOf("direction" to "up", "steps" to 3))),
                responseText = pick("Subiendo el volumen", "Aumentando el volumen", "Le subo un poco", "Más volumen, ahí va"),
                score = 100, matchedKeywords = kw
            )
            isDown -> RouteCandidate(
                actions = listOf(ActionDto("adjust_volume", mapOf("direction" to "down", "steps" to 3))),
                responseText = pick("Bajando el volumen", "Reduciendo el volumen", "Le bajo un poco", "Menos volumen, listo"),
                score = 100, matchedKeywords = kw
            )
            else -> null
        }
    }

    // ── Brillo ────────────────────────────────────────────────────────────────
    private fun tryBrightness(t: String): RouteCandidate? {
        val isBrightness = anyOf(t, "brillo", "pantalla", "luminosidad", "brightness")
        if (!isBrightness) return null
        val kw = countKeywords(t, "brillo", "pantalla", "luminosidad", "brightness", "sube", "baja", "aumenta", "reduce")

        val pctMatch = Regex("(\\d+)\\s*%").find(t)
        if (pctMatch != null) {
            val pct = pctMatch.groupValues[1].toIntOrNull()?.coerceIn(0, 100) ?: return null
            val dir = if (pct >= 50) "up" else "down"
            return RouteCandidate(
                actions = listOf(ActionDto("adjust_brightness", mapOf("direction" to dir, "percent" to pct))),
                responseText = pick("Brillo al $pct por ciento", "Ajusto el brillo a $pct por ciento", "Pantalla al $pct por ciento", "Listo, $pct por ciento de brillo"),
                score = 100, matchedKeywords = kw + 1
            )
        }

        val isUp = anyOf(t, "sube", "subir", "aumenta", "maximo", "max", "mas")
        val isDown = anyOf(t, "baja", "bajar", "reduce", "minimo", "min", "menos")

        return when {
            isUp -> RouteCandidate(
                actions = listOf(ActionDto("adjust_brightness", mapOf("direction" to "up", "steps" to 3))),
                responseText = pick("Subiendo el brillo", "Aumentando el brillo", "Más brillo en pantalla", "Aclarando la pantalla"),
                score = 100, matchedKeywords = kw
            )
            isDown -> RouteCandidate(
                actions = listOf(ActionDto("adjust_brightness", mapOf("direction" to "down", "steps" to 3))),
                responseText = pick("Bajando el brillo", "Reduciendo el brillo", "Menos brillo en pantalla", "Oscureciendo un poco"),
                score = 100, matchedKeywords = kw
            )
            else -> null
        }
    }

    // ── Hora ──────────────────────────────────────────────────────────────────
    private fun tryTime(t: String): RouteCandidate? {
        if (!anyOf(t, "que hora", "hora es", "la hora", "dime la hora", "hora actual", "que horas son")) return null
        return RouteCandidate(
            actions = listOf(ActionDto("query_time", emptyMap())),
            responseText = "",
            score = 100,
            matchedKeywords = 1
        )
    }

    // ── Fecha ─────────────────────────────────────────────────────────────────
    private fun tryDate(t: String): RouteCandidate? {
        if (!anyOf(t, "que dia es", "que fecha", "la fecha", "fecha de hoy", "dia de hoy", "hoy es",
                "dia es hoy", "que dia")) return null
        return RouteCandidate(
            actions = listOf(ActionDto("query_date", emptyMap())),
            responseText = "",
            score = 100,
            matchedKeywords = 1
        )
    }

    // ── WiFi ──────────────────────────────────────────────────────────────────
    private fun tryWifi(t: String): RouteCandidate? {
        if (!t.contains("wifi") && !t.contains("wi fi") && !t.contains("red")) return null
        val state = when {
            anyOf(t, "activa", "enciende", "prende", "conecta", "encender", "activar", "on") -> "on"
            anyOf(t, "desactiva", "apaga", "desconecta", "apagar", "desactivar", "off") -> "off"
            else -> "toggle"
        }
        val resp = if (state == "on") "Encendiendo WiFi" else if (state == "off") "Apagando WiFi" else "Cambiando WiFi"
        return RouteCandidate(
            actions = listOf(ActionDto("toggle_wifi", mapOf("state" to state))),
            responseText = resp,
            score = 100,
            matchedKeywords = 1
        )
    }

    // ── Bluetooth ─────────────────────────────────────────────────────────────
    private fun tryBluetooth(t: String): RouteCandidate? {
        if (!anyOf(t, "bluetooth", "bluethoot", "bluetoot", "bt")) return null
        val state = when {
            anyOf(t, "activa", "enciende", "prende", "conecta", "on", "encender", "activar") -> "on"
            anyOf(t, "desactiva", "apaga", "desconecta", "off", "apagar", "desactivar") -> "off"
            else -> "toggle"
        }
        val resp = if (state == "on") "Encendiendo Bluetooth" else if (state == "off") "Apagando Bluetooth" else "Cambiando Bluetooth"
        return RouteCandidate(
            actions = listOf(ActionDto("toggle_bluetooth", mapOf("state" to state))),
            responseText = resp,
            score = 100,
            matchedKeywords = 1
        )
    }

    // ── Linterna ──────────────────────────────────────────────────────────────
    private fun tryFlashlight(t: String): RouteCandidate? {
        if (!anyOf(t, "linterna", "flashlight", "flash", "luz", "torch")) return null
        if (anyOf(t, "pantalla", "brillo")) return null
        val state = when {
            anyOf(t, "apaga", "apagar", "desactiva", "off") -> "off"
            else -> "on"
        }
        val resp = if (state == "on") pick("Linterna encendida", "Prendí la linterna", "Ya tienes luz", "Linterna activada")  else pick("Linterna apagada", "Apagué la linterna", "Sin linterna", "Linterna desactivada")
        return RouteCandidate(
            actions = listOf(ActionDto("toggle_flashlight", mapOf("state" to state))),
            responseText = resp,
            score = 100,
            matchedKeywords = 1
        )
    }

    // ── Acciones globales ─────────────────────────────────────────────────────
    private fun tryGlobalAction(t: String): RouteCandidate? {
        return when {
            anyOf(t, "volver", "atras", "regresa", "back") -> RouteCandidate(
                actions = listOf(ActionDto("global_action", mapOf("action" to "back"))),
                responseText = pick("Volviendo", "Regresando", "Listo, atras", "Retrocediendo"),
                score = 100, matchedKeywords = 1
            )
            anyOf(t, "inicio", "home", "pantalla principal", "ir a inicio","ve al inicio","anda al inicio", "cierra todo","sale de todo","quita todo") -> RouteCandidate(
                actions = listOf(ActionDto("global_action", mapOf("action" to "home"))),
                responseText = pick("Yendo al inicio", "Volviendo al inicio", "De vuelta a inicio", "Regresando a la pantalla principal","cerrando todo"),
                score = 100, matchedKeywords = 1
            )
            anyOf(t, "notificaciones", "panel de notificaciones", "barra de notificaciones") -> RouteCandidate(
                actions = listOf(ActionDto("global_action", mapOf("action" to "notifications"))),
                responseText = pick("Abriendo notificaciones", "Mostrando notificaciones", "Panel de notificaciones abierto", "Aquí están tus notificaciones"),
                score = 100, matchedKeywords = 1
            )
            anyOf(t, "recientes", "apps recientes", "multitarea") -> RouteCandidate(
                actions = listOf(ActionDto("global_action", mapOf("action" to "recents"))),
                responseText = pick("Abriendo apps recientes", "Mostrando apps recientes", "Aquí están tus apps recientes", "Vista de multitarea abierta"),
                score = 100, matchedKeywords = 1
            )
            anyOf(t, "captura de pantalla", "screenshot", "captura pantalla", "tomar captura") -> RouteCandidate(
                actions = listOf(ActionDto("global_action", mapOf("action" to "screenshot"))),
                responseText = pick("Tomando captura", "Capturando pantalla", "Foto de pantalla lista", "Ya guardé la captura"),
                score = 100, matchedKeywords = 1
            )
            anyOf(t, "bloquea pantalla", "bloquear pantalla", "bloquear el telefono", "bloquear movil") -> RouteCandidate(
                actions = listOf(ActionDto("global_action", mapOf("action" to "lock"))),
                responseText = pick("Bloqueando pantalla", "Bloqueo el teléfono", "Pantalla bloqueada", "Listo, bloqueado"),
                score = 100, matchedKeywords = 1
            )
            else -> null
        }
    }

    // ── Control multimedia ─────────────────────────────────────────────────────
    private fun tryMediaControl(t: String): RouteCandidate? {
        val tieneMusicaOVideo = anyOf(t, "musica", "cancion", "canciones", "tema", "temas",
                "album", "albumes", "artista", "artistas", "video", "videos",
                "spotify", "youtube", "netflix", "playlist", "lista")
        val esSoloReproduce = anyOf(t, "reproduce", "play") && !tieneMusicaOVideo
        val kw = countKeywords(t, "pausa", "siguiente", "anterior", "reproduce", "play", "reanuda")

        return when {
            anyOf(t, "pausa", "pausar", "pausa la musica", "pausa el video",
                    "detener", "deten", "para", "parar") -> RouteCandidate(
                actions = listOf(ActionDto("global_action", mapOf("action" to "media_play_pause"))),
                responseText = pick("Pausado", "Listo, pausa", "Pausando la reproducción", "Hecho, en pausa"),
                score = 100, matchedKeywords = 1
            )
            anyOf(t, "siguiente", "siguiente cancion", "siguiente video", "saltar",
                    "next", "skip", "adelante", "pasa a la siguiente") -> RouteCandidate(
                actions = listOf(ActionDto("global_action", mapOf("action" to "media_next"))),
                responseText = pick("Siguiente", "Pasando a la siguiente", "Saltando a la siguiente canción", "Listo, siguiente"),
                score = 100, matchedKeywords = 1
            )
            anyOf(t, "anterior", "anterior cancion", "anterior video", "previo",
                    "prev", "back song", "regresa a la anterior") -> RouteCandidate(
                actions = listOf(ActionDto("global_action", mapOf("action" to "media_previous"))),
                responseText = pick("Anterior", "Regresando a la anterior", "Volviendo a la canción anterior", "Listo, atrás"),
                score = 100, matchedKeywords = 1
            )
            esSoloReproduce || anyOf(t, "reanuda", "reanudar", "continua", "continuar",
                    "sigue", "seguir") -> RouteCandidate(
                actions = listOf(ActionDto("global_action", mapOf("action" to "media_play_pause"))),
                responseText = pick("Reanudando", "Continuando la reproducción", "De vuelta a la música", "Listo, reproduciendo"),
                score = 100, matchedKeywords = kw
            )
            else -> null
        }
    }

    // ── Screenshot (alias directo) ────────────────────────────────────────────
    private fun tryScreenshot(t: String): RouteCandidate? = null

    // ── Abrir chat de WhatsApp ────────────────────────────────────────────────
    private fun tryOpenWhatsAppChat(t: String): RouteCandidate? {
        if (!t.contains("whatsapp") && !t.contains("watsap") && !t.contains("wasap")) return null
        if (!anyOf(t, "abre", "abrir", "entra", "entrar", "inicia", "iniciar")) return null
        if (!anyOf(t, "chat", "conversacion", "conversación")) return null

        val contact = t
            .replace(Regex("^(abre|abrir|entra|entrar|inicia|iniciar)\\s+(el\\s+)?(chat|conversacion|conversación)(\\s+de\\s+whatsapp|\\s+en\\s+whatsapp|\\s+por\\s+whatsapp|\\s+de\\s+whatsApp)?(\\s+con|\\s+de|\\s+para)?\\s*"), "")
            .replace(Regex("^(whatsapp\\s+)?(chat|conversacion|conversación)?(\\s+con|\\s+de|\\s+para)?\\s*"), "")
            .replace(Regex("\\s+(por\\s+favor|ahora|urgente)"), "")
            .trim()
            .removePrefix("mi ")

        if (contact.isBlank() || contact.length < 2) return null

        Log.d(TAG, "WhatsApp chat detectado localmente: contacto='$contact'")
        return RouteCandidate(
            actions = listOf(ActionDto("open_whatsapp_chat", mapOf("contact" to contact))),
            responseText = pick("Abriendo chat de $contact en WhatsApp", "Buscando a $contact en WhatsApp", "Te abro el chat de $contact en WhatsApp", "Dame un segundo, abro el chat de $contact"),
            score = 100,
            matchedKeywords = 3
        )
    }

    // ── Cerrar/descartar notificaciones ──────────────────────────────────────
    private fun tryDismissNotifications(t: String): RouteCandidate? {
        val esCerrar = anyOf(
            t, "cerrar notificaciones", "cierra las notificaciones", "cierra notificaciones",
            "descartar notificaciones", "descartar las notificaciones", "descartar",
            "quitar notificaciones", "quita las notificaciones", "quitar las notificaciones",
            "limpiar notificaciones", "limpia las notificaciones", "limpia notificaciones",
            "borrar notificaciones", "borra las notificaciones", "borra notificaciones",
            "dismiss", "dismiss notifications", "dismiss notificaciones"
        )
        if (!esCerrar) return null
        // No confundir con "abrir/ver notificaciones" (abre el panel)
        if (anyOf(t, "abre", "abrir", "ver", "muestra", "mostrar", "panel")) return null
        return RouteCandidate(
            actions = listOf(ActionDto("dismiss_notifications", emptyMap())),
            responseText = pick("Cerrando notificaciones", "Listo, notificaciones cerradas", "Descartadas", "Limpio, sin notificaciones"),
            score = 120,
            matchedKeywords = 2
        )
    }

    // ── Enviar mensaje (solo presiona el botón Enviar del chat actual) ───────
    private fun trySendMessage(t: String): RouteCandidate? {
        val esEnviar = anyOf(
            t, "envia el mensaje", "enviar el mensaje", "envia mensaje", "enviar mensaje",
            "manda el mensaje", "mandar el mensaje", "manda mensaje", "mandar mensaje",
            "envialo", "mandalo",
            "presiona enviar", "presionar enviar", "toca enviar", "tocar enviar",
            "toca el boton de enviar", "dale enviar", "dale al enviar", "aprieta enviar"
        )
        if (!esEnviar) return null

        // Si menciona contacto ("mensaje a X", "envíalo a X", "para X") o texto (":")
        // → va al servidor con parámetros
        val conContacto = Regex("mensaje\\s+(?:de\\s+whatsapp|por\\s+whatsapp|en\\s+whatsapp)?\\s+a\\s+[a-z0-9]+").containsMatchIn(t) ||
                Regex("\\b(?:a|para)\\s+[a-z0-9]+").containsMatchIn(t)
        if (conContacto || t.contains(":")) return null

        return RouteCandidate(
            actions = listOf(ActionDto("tap_send_button", emptyMap())),
            responseText = pick("Enviando el mensaje", "Listo, envío", "Ahí va", "Enviando"),
            score = 100,
            matchedKeywords = 2
        )
    }

    // ── Escribir Y enviar (comando compuesto: type_text + tap_send_button) ──
    private fun tryTypeAndSend(t: String): RouteCandidate? {
        // Patrón 1: "escribir y enviar X" / "escribe y manda X" / "pon y envíalo X"
        val p1 = Regex(
            "^(?:escribe|escribir|tipea|typea|pon|ingresa)\\s+" +
                "(?:y\\s+)?(?:enviar|envia|manda|mandar|enviarlo|envialo|mandalo)\\s+(.+?)\\s*$"
        )
        // Patrón 2: "escribe X y envíalo" / "pon X y mandalo"
        val p2 = Regex(
            "^(?:escribe|escribir|tipea|typea|pon|ingresa)\\s+(.+?)\\s+" +
                "y\\s+(?:enviar|envia|manda|mandar|enviarlo|envialo|mandalo)" +
                "(?:\\s+(?:a|por|en)\\s+whatsapp)?\\s*$"
        )
        val texto = p1.find(t)?.groupValues?.get(1)?.trim()
            ?: p2.find(t)?.groupValues?.get(1)?.trim()
            ?: return null
        if (texto.isBlank() || texto.length < 2) return null

        return RouteCandidate(
            actions = listOf(
                ActionDto("type_text", mapOf("texto" to texto)),
                ActionDto("tap_send_button", emptyMap())
            ),
            responseText = "Escribo y envío: $texto",
            score = 100,
            matchedKeywords = 3
        )
    }

    // ── Escribir texto en campo ───────────────────────────────────────────────
    private fun tryTypeText(t: String): RouteCandidate? {
        // Patrón exacto: "escribir texto:", "escribe texto:", "tipea:" etc.
        val exactPatterns = listOf(
            Regex("^(?:escribe|escribir|tipea|typea|pon|ingresa)\\s+texto\\s*:"),
            Regex("^(?:escribe|escribir|tipea|typea|pon|ingresa)\\s+aqu[ií]\\s*:"),
            Regex("^(?:escribe|escribir|tipea|typea|pon|ingresa)\\s+en\\s+el\\s+campo\\s*:")
        )
        for (pat in exactPatterns) {
            if (pat.find(t) != null) {
                val texto = t.replace(pat, "").trim()
                if (texto.isNotBlank() && texto.length > 1) {
                    return RouteCandidate(
                        actions = listOf(ActionDto("type_text", mapOf("texto" to texto))),
                        responseText = pick("Escribiendo eso", "Voy a escribir eso", "Lo escribo ahora", "Ahí va el texto"),
                        score = 100,
                        matchedKeywords = 2
                    )
                }
            }
        }

        // Si tiene "texto:" (sin "nota/apunte"), también es type_text
        if (t.contains("texto:") && !anyOf(t, "nota", "notas", "apunte", "apuntes")) {
            val texto = t.substringAfter("texto:").trim()
            if (texto.isNotBlank() && texto.length > 1) {
                return RouteCandidate(
                    actions = listOf(ActionDto("type_text", mapOf("texto" to texto))),
                    responseText = pick("Escribiendo eso", "Voy a escribir eso", "Lo escribo ahora", "Ahí va el texto"),
                    score = 100,
                    matchedKeywords = 2
                )
            }
        }

        // "escribe X" genérico (sin "nota") → posible type_text, score medio
        val escribeGeneric = Regex("^(?:escribe|escribir|tipea|typea|pon|ingresa)\\s+(.+?)$").find(t)
        if (escribeGeneric != null && !anyOf(t, "nota", "notas", "apunte", "apuntes", "canción", "cancion", "musica")) {
            val texto = escribeGeneric.groupValues[1].trim()
            // Evitar que "y enviar/mandar" (comando compuesto sin texto) se escriba como basura
            val esSoloEnviar = listOf("y enviar", "y envia", "y envialo", "y mandar", "y manda", "y mandalo")
                .any { texto == it || texto.startsWith("$it ") }
            if (texto.isNotBlank() && texto.length > 1 && !esSoloEnviar) {
                return RouteCandidate(
                    actions = listOf(ActionDto("type_text", mapOf("texto" to texto))),
                    responseText = pick("Escribiendo $texto", "Voy a escribir $texto", "Lo escribo ahora", "Ahí va el texto"),
                    score = 50,
                    matchedKeywords = 1
                )
            }
        }

        return null
    }

    // ── Abrir app ─────────────────────────────────────────────────────────────
    private fun tryOpenApp(t: String): RouteCandidate? {
        if (!anyOf(t, "abre", "abrir", "abrir la", "abrir el", "abre el", "abre la",
                "pon", "poner", "lanza", "lanzar", "entra", "entrar", "ir a", "anda a")) return null

        for ((keywords, pkg) in KNOWN_PACKAGES) {
            for (kw in keywords) {
                if (t.contains(kw)) {
                    val appName = keywords.first().replaceFirstChar { it.uppercase() }
                    val isWhatsapp = pkg == "com.whatsapp"
                    val hasChatContext = anyOf(t, "chat", "conversacion", "mensaje", "conversación")

                    // Si es WhatsApp con chat, dar score bajo para que tryOpenWhatsAppChat gane
                    val baseScore = when {
                        isWhatsapp && hasChatContext -> 30
                        isWhatsapp -> 50
                        else -> 80
                    }
                    return RouteCandidate(
                        actions = listOf(ActionDto("open_app", mapOf("package" to pkg))),
                        responseText = pick("Abriendo $appName", "Abriendo $appName ahora", "Dame un segundo, abro $appName", "Ya casi, abriendo $appName", "ahorita voy a $appName"),
                        score = baseScore,
                        matchedKeywords = 1
                    )
                }
            }
        }
        return null
    }

    // ── Alarma ────────────────────────────────────────────────────────────────
    private fun trySetAlarm(t: String): RouteCandidate? {
        if (!anyOf(t, "alarma", "despertador", "alarm")) return null
        if (!anyOf(t, "pon", "poner", "set", "crea", "crear", "programar", "a las", "para las")) return null

        val timeRegex = Regex("(\\d{1,2})(?::(\\d{2}))?\\s*(?:(am|pm))?")
        val match = timeRegex.find(t) ?: return null

        var hour = match.groupValues[1].toIntOrNull() ?: return null
        val minute = match.groupValues[2].toIntOrNull() ?: 0
        val ampm = match.groupValues[3]

        if (ampm == "pm" && hour < 12) hour += 12
        if (ampm == "am" && hour == 12) hour = 0

        val label = when {
            t.contains("trabajo") -> "Trabajo"
            t.contains("ejercicio") || t.contains("gimnasio") -> "Ejercicio"
            t.contains("medicamento") || t.contains("pastilla") -> "Medicamento"
            else -> "Alarma"
        }

        val hora12 = if (hour == 0) 12 else if (hour > 12) hour - 12 else hour
        val minStr = if (minute > 0) " y $minute" else ""
        return RouteCandidate(
            actions = listOf(ActionDto("set_alarm", mapOf("hour" to hour, "minute" to minute, "label" to label))),
            responseText = pick("Alarma a las $hora12$minStr", "Lista tu alarma para las $hora12$minStr", "Alarma puesta a las $hora12$minStr", "Te despierto a las $hora12$minStr"),
            score = 100,
            matchedKeywords = 2
        )
    }

    // ── Búsqueda web ─────────────────────────────────────────────────────────
    private fun trySearchWeb(t: String): RouteCandidate? {
        if (anyOf(t, "youtube", "you tube")) return null
        val prefixes = listOf("busca en google", "busca en internet", "busca en la web",
            "buscar en google", "googlea", "busca", "buscar")
        for (prefix in prefixes) {
            if (t.startsWith(prefix)) {
                val query = t.removePrefix(prefix).trim()
                if (query.length < 2) return null
                return RouteCandidate(
                    actions = listOf(ActionDto("search_web", mapOf("query" to query))),
                    responseText = pick("Buscando $query", "Te busco $query", "Investigando sobre $query", "Un momento, busco $query"),
                    score = 100,
                    matchedKeywords = 1
                )
            }
        }
        return null
    }

    // ── Navegación ────────────────────────────────────────────────────────────
    private fun tryNavigate(t: String): RouteCandidate? {
        val prefixes = listOf("llévame a", "llevame a", "navega a", "navegar a",
            "como llego a", "como llegar a", "ruta a", "direcciones a", "ir a")
        for (prefix in prefixes) {
            if (t.contains(prefix)) {
                val dest = t.substringAfter(prefix).trim()
                if (dest.length < 2) return null
                return RouteCandidate(
                    actions = listOf(ActionDto("navigate_to", mapOf("destination" to dest))),
                    responseText = pick("Navegando a $dest", "Trazando ruta a $dest", "Vamos hacia $dest", "Calculando el camino a $dest"),
                    score = 100,
                    matchedKeywords = 1
                )
            }
        }
        return null
    }

    // ── Video (YouTube) ────────────────────────────────────────────────────────
    private fun tryPlayVideo(t: String): RouteCandidate? {
        if (!anyOf(t, "youtube", "you tube")) return null
        if (!anyOf(t, "reproduce", "reproducir", "pon", "play", "escuchar", "ver", "muestra",
                "busca", "buscar", "video", "videos")) return null

        val queryMatch = Regex("(?:reproduce|reproducir|pon|play|escuchar|ver|muestra|busca|buscar)\\s+(?:el\\s+)?(?:video\\s+de\\s+|la\\s+)?(.+?)(?:\\s+en\\s+youtube|\\s+en\\s+you\\s+tube|$)", RegexOption.IGNORE_CASE).find(t)
        val query = queryMatch?.groupValues?.get(1)?.trim() ?: ""

        if (query.length > 2) {
            return RouteCandidate(
                actions = listOf(ActionDto("play_video", mapOf("query" to query))),
                responseText = pick("Buscando $query en YouTube", "Te pongo $query en YouTube", "Ahí va $query en YouTube", "Reproduciendo $query en YouTube"),
                score = 100,
                matchedKeywords = 2
            )
        }
        return RouteCandidate(
            actions = listOf(ActionDto("open_app", mapOf("package" to "com.google.android.youtube"))),
            responseText = pick("Abriendo YouTube", "YouTube abierto", "Listo, YouTube"),
            score = 80,
            matchedKeywords = 1
        )
    }

    // ── Música ────────────────────────────────────────────────────────────────
    private fun tryPlayMusic(t: String): RouteCandidate? {
        if (anyOf(t, "youtube", "you tube")) return null

        if (!anyOf(t, "pon musica", "poner musica", "reproduce", "reproducir", "play",
                "escuchar", "pon una", "pon el", "pon la", "suena")) return null
        if (!anyOf(t, "musica", "cancion", "tema", "album", "artista", "play", "spotify",
                "youtube music", "banda")) {
            val queryMatch = Regex("(?:pon|reproduce|play)\\s+(.+)").find(t)
            if (queryMatch != null) {
                val q = queryMatch.groupValues[1].trim()
                if (q.length > 2) return RouteCandidate(
                    actions = listOf(ActionDto("play_music", mapOf("query" to q))),
                    responseText = pick("Reproduciendo $q", "Poniendo $q", "Ahí va $q", "Sonando: $q"),
                    score = 100, matchedKeywords = 2
                )
            }
            return null
        }
        val queryMatch = Regex("(?:pon|reproduce|play|escuchar|suena)\\s+(?:musica\\s+de\\s+|la cancion\\s+|el tema\\s+|)?(.+)").find(t)
        val query = queryMatch?.groupValues?.get(1)?.trim() ?: "música"
        return RouteCandidate(
            actions = listOf(ActionDto("play_music", mapOf("query" to query))),
            responseText = pick("Reproduciendo $query", "Poniendo $query", "Ahí va $query", "Sonando: $query"),
            score = 100,
            matchedKeywords = 2
        )
    }

    // ── Notas ──────────────────────────────────────────────────────────────────
    private fun tryOpenNotes(t: String): RouteCandidate? {
        // Requiere palabra clave de nota para activarse (NO solo "escribe")
        if (!anyOf(t, "nota", "notas", "apunte", "apuntes", "bloc", "tomar nota", "take note", "note", "notes")) return null

        val modoEscritura = anyOf(t, "escribe", "escribir", "anota", "anotar", "crea", "crear",
                "nueva", "nuevo", "nuevo apunte", "nueva nota")

        val textMatch = Regex("(?:escribe|escribir|anota|anotar|crea|crear)\\s+(?:una\\s+)?(?:nota|notas|apunte|apuntes)\\s+(.+)").find(t)
        val texto = textMatch?.groupValues?.get(1)?.trim() ?: ""

        if (modoEscritura) {
            val params = mutableMapOf<String, String>()
            params["action"] = "new"
            if (texto.length > 2) {
                params["text"] = texto
            }
            val score = if (texto.length > 2) 100 else 70
            return RouteCandidate(
                actions = listOf(ActionDto("open_note", params)),
                responseText = pick("Abriendo notas", "Voy a escribir eso", "Listo, abriendo bloc de notas", "Nueva nota"),
                score = score,
                matchedKeywords = if (texto.length > 2) 2 else 1
            )
        }
        // Solo "abre notas"
        return RouteCandidate(
            actions = listOf(ActionDto("open_note", mapOf("action" to "open"))),
            responseText = pick("Abriendo notas", "Aquí tienes tus notas", "Bloc de notas abierto"),
            score = 60,
            matchedKeywords = 1
        )
    }

    // ── Helpers ────────────────────────────────────────────────────────────────
    private fun anyOf(text: String, vararg keywords: String): Boolean =
        keywords.any { text.contains(it) }

    private fun countKeywords(text: String, vararg keywords: String): Int =
        keywords.count { text.contains(it) }
}
