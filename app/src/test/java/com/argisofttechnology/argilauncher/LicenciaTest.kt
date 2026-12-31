package com.argisofttechnology.argilauncher

import android.content.Context
import com.argisofttechnology.argisecurity.LicenseManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Los textos de la pantalla de licencia: lo unico que el usuario ve cuando algo va mal. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class LicenciaTest {

    private val context: Context get() = RuntimeEnvironment.getApplication()

    private fun estado(state: LicenseManager.State, remainingMs: Long = 0L): LicenseManager.Status =
        LicenseManager.Status(state, remainingMs, 0L, "A4F9-21B8", 2880)

    @Test
    fun prueba_con_dias_y_horas() {
        val dosDiasTresHoras = (2 * 24 + 3) * 3_600_000L
        assertEquals(
            "2 days and 3 hours of trial left.",
            LicenseText.summary(context, estado(LicenseManager.State.TRIAL, dosDiasTresHoras))
        )
    }

    @Test
    fun prueba_con_horas_y_minutos() {
        val cincoHorasMedia = (5 * 60 + 30) * 60_000L
        assertEquals(
            "5 hours and 30 minutes of trial left.",
            LicenseText.summary(context, estado(LicenseManager.State.TRIAL, cincoHorasMedia))
        )
    }

    @Test
    fun prueba_con_minutos() {
        assertEquals(
            "40 minutes of trial left.",
            LicenseText.summary(context, estado(LicenseManager.State.TRIAL, 40 * 60_000L))
        )
    }

    @Test
    fun licencia_activa_perpetua() {
        assertEquals("License active. Thank you.",
            LicenseText.summary(context, estado(LicenseManager.State.ACTIVE)))
    }

    @Test
    fun prueba_terminada_dice_que_hay_que_activar() {
        val texto = LicenseText.summary(context, estado(LicenseManager.State.EXPIRED))
        assertTrue(texto.contains("trial has ended"))
        assertTrue(texto.contains("Activate the license"))
    }

    @Test
    fun sin_codigo_lo_primero_que_ve_el_cliente_es_la_pantalla_de_solicitud() {
        val texto = LicenseText.summary(context, estado(LicenseManager.State.NO_CODE))
        assertTrue(texto.contains("trial code"))
        assertTrue(texto.contains("WhatsApp"))
        assertTrue(estado(LicenseManager.State.NO_CODE).blocks)
        // La libreria que no carga no quita el inicio: el telefono sigue teniendo inicio.
        assertFalse(estado(LicenseManager.State.UNAVAILABLE).blocksHome)
        assertTrue(estado(LicenseManager.State.NO_CODE).blocksHome)
        assertTrue(estado(LicenseManager.State.EXPIRED).blocksHome)
    }

    @Test
    fun una_prueba_de_dos_minutos_se_cuenta_en_segundos() {
        assertEquals(
            "45 seconds of trial left.",
            LicenseText.summary(context, estado(LicenseManager.State.TRIAL, 45_000L))
        )
    }

    @Test
    fun un_minuto_se_dice_en_singular() {
        assertEquals(
            "1 minute of trial left.",
            LicenseText.summary(context, estado(LicenseManager.State.TRIAL, 60_000L))
        )
    }

    @Test
    fun la_duracion_se_dice_en_palabras() {
        assertEquals("48 hours", LicenseText.duration(context, 2880))
        assertEquals("2 minutes", LicenseText.duration(context, 2))
        assertEquals("1 minute", LicenseText.duration(context, 1))
    }

    @Test
    fun copia_manipulada_se_explica_sin_tecnicismos() {
        val texto = LicenseText.summary(context, estado(LicenseManager.State.TAMPERED))
        assertTrue(texto.contains("could not verify"))
        assertFalse(texto.contains("HMAC"))
        assertFalse(texto.contains("signature"))
    }

    @Test
    fun firma_ajena_dice_que_no_es_la_original() {
        val texto = LicenseText.summary(context, estado(LicenseManager.State.SIGNATURE_MISMATCH))
        assertTrue(texto.contains("not signed by Argi Soft Technology"))
    }

    @Test
    fun version_de_desarrollo_lo_dice() {
        val texto = LicenseText.summary(context, estado(LicenseManager.State.NOT_CONFIGURED))
        assertTrue(texto.contains("development build"))
    }

    @Test
    @Config(sdk = [33], qualifiers = "es-rES")
    fun en_espanol() {
        val dosDias = 2 * 24 * 3_600_000L
        assertEquals(
            "Te quedan 2 días y 0 horas de prueba.",
            LicenseText.summary(context, estado(LicenseManager.State.TRIAL, dosDias))
        )
        assertEquals(
            "La prueba terminó. Activa la licencia para seguir usando Argi App Suite.",
            LicenseText.summary(context, estado(LicenseManager.State.EXPIRED))
        )
    }

    @Test
    fun el_margen_son_diez_minutos_y_no_bloquea() {
        assertEquals(10, LicenseManager.GRACE_MINUTES)
        val margen = estado(LicenseManager.State.GRACE, 5 * 60_000L)
        assertFalse(margen.blocks)
        assertFalse(margen.blocksHome)
        assertEquals(
            "5 minutes of grace left before the app asks for the code.",
            LicenseText.summary(context, margen)
        )
    }

    @Test
    fun solo_bloquea_cuando_no_hay_derecho() {
        assertFalse(estado(LicenseManager.State.TRIAL).blocks)
        assertFalse(estado(LicenseManager.State.ACTIVE).blocks)
        assertFalse(estado(LicenseManager.State.NOT_CONFIGURED).blocks)
        assertTrue(estado(LicenseManager.State.EXPIRED).blocks)
        assertTrue(estado(LicenseManager.State.NO_CODE).blocks)
        // La libreria que no carga no quita el inicio: el telefono sigue teniendo inicio.
        assertFalse(estado(LicenseManager.State.UNAVAILABLE).blocksHome)
        assertTrue(estado(LicenseManager.State.NO_CODE).blocksHome)
        assertTrue(estado(LicenseManager.State.EXPIRED).blocksHome)
        assertTrue(estado(LicenseManager.State.TAMPERED).blocks)
        assertTrue(estado(LicenseManager.State.SIGNATURE_MISMATCH).blocks)
        assertTrue(estado(LicenseManager.State.UNAVAILABLE).blocks)
    }
}
