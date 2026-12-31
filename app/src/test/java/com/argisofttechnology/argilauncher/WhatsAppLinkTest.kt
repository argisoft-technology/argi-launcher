package com.argisofttechnology.argilauncher

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * El mensaje que se manda por WhatsApp: tiene que llegar entero y con el codigo tal cual, con su
 * guion, porque es lo que el dueno va a leer al otro lado.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class WhatsAppLinkTest {

    private val context: Context get() = RuntimeEnvironment.getApplication()

    private fun url(plantilla: Int, codigo: String) =
        WhatsAppLink.url("593981041345", context.getString(plantilla, codigo))

    @Test
    fun el_mensaje_de_prueba_llega_entero() {
        assertEquals(
            "Hello, I want to try Argi Suite. My request code is: A4F9-21B8",
            WhatsAppLink.textOf(url(R.string.license_whatsapp_trial, "A4F9-21B8"))
        )
    }

    @Test
    fun el_mensaje_de_licencia_llega_entero() {
        assertEquals(
            "Hello, I want to activate Argi Suite. My request code is: A4F9-21B8",
            WhatsAppLink.textOf(url(R.string.license_whatsapp_license, "A4F9-21B8"))
        )
    }

    @Test
    @Config(sdk = [33], qualifiers = "es-rES")
    fun en_espanol_los_dos_mensajes_llegan_enteros() {
        assertEquals(
            "Hola, quiero probar Argi Suite. Mi código de solicitud es: A4F9-21B8",
            WhatsAppLink.textOf(url(R.string.license_whatsapp_trial, "A4F9-21B8"))
        )
        assertEquals(
            "Hola, quiero activar Argi Suite. Mi código de solicitud es: A4F9-21B8",
            WhatsAppLink.textOf(url(R.string.license_whatsapp_license, "A4F9-21B8"))
        )
    }

    @Test
    fun el_codigo_va_con_su_guion() {
        val texto = WhatsAppLink.textOf(url(R.string.license_whatsapp_trial, "WMTW-PA8E"))
        assertTrue(texto != null && texto.contains("WMTW-PA8E"))
    }

    @Test
    fun el_enlace_no_lleva_espacios_ni_acentos_sueltos() {
        val enlace = url(R.string.license_whatsapp_license, "A4F9-21B8")
        assertFalse(enlace.contains(" "))
        assertFalse(enlace.contains("ó"))
        assertTrue(enlace.startsWith("https://wa.me/593981041345?text="))
    }
}
