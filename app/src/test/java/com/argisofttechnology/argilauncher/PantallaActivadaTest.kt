package com.argisofttechnology.argilauncher

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * La pantalla que se ve cuando la licencia ya esta activa: el orden de lo que se lee.
 * Agradecimiento, la linea del telefono perdido y despues el boton de volver.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class PantallaActivadaTest {

    private val context: Context get() = RuntimeEnvironment.getApplication()

    @Test
    fun se_lee_agradecimiento_y_linea_del_telefono_perdido() {
        assertEquals(
            listOf(
                "Thank you for trusting Argi Soft Technology.",
                "If you lose the phone or change it, the first new license is free. " +
                    "Write to us and we will send it."
            ),
            LicenseText.activeLines(context)
        )
    }

    @Test
    @Config(sdk = [33], qualifiers = "es-rES")
    fun en_espanol_dice_lo_mismo() {
        assertEquals(
            listOf(
                "Gracias por confiar en Argi Soft Technology.",
                "Si pierdes el teléfono o lo cambias, la primera licencia nueva es gratis. " +
                    "Escríbenos y te la enviamos."
            ),
            LicenseText.activeLines(context)
        )
    }
}
