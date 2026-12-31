package com.argisofttechnology.argisecurity

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Los contactos de WhatsApp configurados y como se leen sus numeros. */
class LicenseManagerTest {

    @Test
    fun hay_dos_contactos_configurados() {
        val contactos = LicenseManager.whatsappContacts()
        assertEquals(2, contactos.size)
    }

    @Test
    fun los_numeros_son_los_de_raul_y_van_limpios_para_wa_me() {
        val contactos = LicenseManager.whatsappContacts()
        assertEquals("593981041345", contactos[0].number)
        assertEquals("593982624112", contactos[1].number)
        assertTrue(contactos.all { c -> c.number.all { it.isDigit() } })
    }

    @Test
    fun cada_boton_lleva_su_nombre_su_subtitulo_y_su_horario() {
        val contactos = LicenseManager.whatsappContacts()
        assertEquals("Fundación FASI", contactos[0].name)
        assertEquals("Argi Soft Technology", contactos[0].subtitle)
        assertEquals("24 horas, de lunes a domingo", contactos[0].hours)
        assertEquals("NEREXI TELLO", contactos[1].name)
        assertEquals("Distribuidora autorizada Argi Soft Technology", contactos[1].subtitle)
        assertEquals(
            "de lunes a domingo, de 6 de la mañana a 9 de la noche, hora Ecuador",
            contactos[1].hours
        )
    }

    @Test
    fun el_boton_se_lee_entero_nombre_subtitulo_y_horario() {
        val contactos = LicenseManager.whatsappContacts()
        assertEquals(
            "Fundación FASI, Argi Soft Technology, 24 horas, de lunes a domingo",
            contactos[0].spoken
        )
        assertTrue(contactos[1].spoken.startsWith("NEREXI TELLO, Distribuidora autorizada"))
        assertTrue(contactos[1].spoken.contains("hora Ecuador"))
        // Y no se oyen igual uno y otro.
        assertTrue(contactos[0].spoken != contactos[1].spoken)
    }

    @Test
    fun el_precio_es_el_de_configuracion() {
        assertEquals("Licencia perpetua: 20 USD", LicenseManager.priceText())
    }

    @Test
    fun el_tope_de_la_ventana_son_90_dias() {
        // Ya no es la duracion de la prueba: la decide el codigo. Esto es el maximo aceptado.
        assertEquals(129600, LicenseManager.trialMinutes())
    }

    @Test
    fun el_numero_se_lee_en_grupos_de_tres() {
        assertEquals("593 981 041 345", LicenseManager.spellNumber("593981041345"))
    }

    @Test
    fun un_numero_corto_se_deja_como_esta() {
        assertEquals("12345", LicenseManager.spellNumber("12345"))
    }
}
