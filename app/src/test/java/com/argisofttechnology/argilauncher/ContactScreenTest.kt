package com.argisofttechnology.argilauncher

import android.content.Intent
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * La pantalla de contactos: el orden exacto de lo que se oye, botón por botón.
 *
 * Esto es lo que el lector de pantalla anuncia al recorrerla, en el mismo orden en que se dibuja.
 * Los cuatro botones (demo y definitiva, por dos contactos) tienen que leerse igual: la frase del
 * botón, y debajo el subtítulo y el horario.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ContactScreenTest {

    private val context get() = RuntimeEnvironment.getApplication()

    @Before
    fun preparar() {
        Prefs.init(context)
        Prefs.setupDone = true
    }

    private fun textos(demo: Boolean): List<String> {
        val intent = Intent(context, ContactActivity::class.java).apply {
            putExtra(ContactActivity.EXTRA_MODO, if (demo) ContactActivity.MODO_DEMO else ContactActivity.MODO_LICENCIA)
        }
        val activity = Robolectric.buildActivity(ContactActivity::class.java, intent).setup().get()
        val salida = ArrayList<String>()
        recorrer(activity.findViewById(android.R.id.content), salida)
        return salida
    }

    private fun recorrer(view: View, salida: MutableList<String>) {
        if (view is TextView) {
            val texto = view.text?.toString().orEmpty()
            if (texto.isNotEmpty()) salida.add(texto)
        }
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) recorrer(view.getChildAt(i), salida)
        }
    }

    @Test
    fun demo_se_oye_boton_subtitulo_y_horario_en_los_dos_contactos() {
        assertEquals(
            listOf(
                "Ask on WhatsApp",
                "Choose who to write to. The message is already written with your request code: you only have to send it. They will reply with the trial code.",
                "Licencia perpetua: 20 USD",
                "Send request for a trial to Fundación FASI",
                "Argi Soft Technology",
                "24 horas de lunes a domingo",
                "Send request for a trial to Nerexi Tello",
                "Distribuidora autorizada Argi Soft Technology",
                "de lunes a domingo, de 6 de la mañana a 9 de la noche, hora Ecuador",
                "Back"
            ),
            textos(demo = true)
        )
    }

    @Test
    fun definitiva_igual_pero_pidiendo_la_activacion() {
        val textos = textos(demo = false)
        assertEquals("Send request for the permanent activation to Fundación FASI", textos[3])
        assertEquals("Send request for the permanent activation to Nerexi Tello", textos[6])
    }

    @Test
    @Config(sdk = [33], qualifiers = "es-rES")
    fun en_espanol_se_oye_igual_de_entero() {
        val textos = textos(demo = true)
        assertEquals("Enviar solicitud para probar a Fundación FASI", textos[3])
        assertEquals("Argi Soft Technology", textos[4])
        assertEquals("24 horas de lunes a domingo", textos[5])
        assertEquals("Enviar solicitud para probar a Nerexi Tello", textos[6])
        assertEquals(
            "de lunes a domingo, de 6 de la mañana a 9 de la noche, hora Ecuador",
            textos[8]
        )
    }
}
