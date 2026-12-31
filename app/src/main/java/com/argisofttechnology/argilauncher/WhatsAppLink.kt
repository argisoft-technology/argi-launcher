package com.argisofttechnology.argilauncher

import android.net.Uri

/**
 * El enlace de WhatsApp con el mensaje ya escrito.
 *
 * El mensaje se codifica entero para que llegue completo: los acentos, los dos puntos y el guion
 * del codigo viajan tal cual y WhatsApp los recibe sin cortar nada. El texto es plano, sin formato,
 * asi que se puede mantener pulsado sobre el codigo y copiarlo desde el propio mensaje.
 */
object WhatsAppLink {

    fun url(number: String, text: String): String =
        "https://wa.me/$number?text=" + Uri.encode(text)

    /** Lo que WhatsApp va a escribir en el mensaje. Sirve para comprobarlo en las pruebas. */
    fun textOf(url: String): String? = Uri.parse(url).getQueryParameter("text")
}
