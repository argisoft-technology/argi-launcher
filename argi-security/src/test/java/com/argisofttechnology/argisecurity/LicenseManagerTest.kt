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
    fun cada_boton_lleva_su_etiqueta_y_su_nombre() {
        val contactos = LicenseManager.whatsappContacts()
        assertEquals("Enviar por WhatsApp a Fundación FASI", contactos[0].label)
        assertEquals("Fundación FASI & Argisoft Technology", contactos[0].name)
        assertEquals("Enviar por WhatsApp a Nerexi Tello", contactos[1].label)
        assertEquals("Nerexi Tello", contactos[1].name)
    }

    @Test
    fun las_dos_etiquetas_se_distinguen_de_oido() {
        val contactos = LicenseManager.whatsappContacts()
        assertTrue(contactos[0].label != contactos[1].label)
    }

    @Test
    fun el_precio_es_el_de_configuracion() {
        assertEquals("Licencia perpetua: 10 USD", LicenseManager.priceText())
    }

    @Test
    fun la_prueba_son_48_horas() {
        assertEquals(2880, LicenseManager.trialMinutes())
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
