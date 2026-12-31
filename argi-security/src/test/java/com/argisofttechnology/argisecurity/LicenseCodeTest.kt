package com.argisofttechnology.argisecurity

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Lo que se le hace a una clave pegada antes de mirarla. */
class LicenseCodeTest {

    @Test
    fun quita_guiones_espacios_y_saltos() {
        assertEquals("ABCD1234", LicenseCode.normalize("AB-CD 12\n34"))
    }

    @Test
    fun pasa_a_mayusculas() {
        assertEquals("ABCD", LicenseCode.normalize("abcd"))
    }

    @Test
    fun agrupa_en_bloques_de_cuatro() {
        assertEquals("ABCD-EFGH-IJ", LicenseCode.group("ABCDEFGHIJ"))
    }

    @Test
    fun agrupa_una_clave_larga_como_la_de_verdad() {
        val clave = "A".repeat(122)
        val agrupada = LicenseCode.group(clave)
        assertEquals(122 + 30, agrupada.length)
        assertEquals(clave, LicenseCode.normalize(agrupada))
    }

    @Test
    fun reconoce_una_clave_larga() {
        assertTrue(LicenseCode.looksLikeLicense("A".repeat(122)))
        assertFalse(LicenseCode.looksLikeLicense("A4F9-21B8"))
    }
}
