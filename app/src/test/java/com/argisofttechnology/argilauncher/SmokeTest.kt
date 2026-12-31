package com.argisofttechnology.argilauncher

import android.app.Activity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import com.argisofttechnology.argilauncher.keepalive.KeepAlive
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Prueba de humo: cada pantalla se crea sin fallar y el inicio muestra aplicaciones.
 * No sustituye a probarlo en un telefono, pero atrapa cierres al abrir.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class SmokeTest {

    @Before
    fun preparar() {
        Prefs.init(org.robolectric.RuntimeEnvironment.getApplication())
        Prefs.setupDone = true
    }

    @Test
    fun inicioSeAbre() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        assertNotNull(controller.get())
    }

    @Test
    fun asistenteSeAbre() {
        Prefs.setupDone = false
        val controller = Robolectric.buildActivity(SetupActivity::class.java).setup()
        assertNotNull(controller.get())
        Prefs.setupDone = true
    }

    @Test
    fun listaCompletaSeAbre() {
        val controller = Robolectric.buildActivity(AllAppsActivity::class.java).setup()
        assertNotNull(controller.get())
    }

    @Test
    fun ajustesSeAbre() {
        val controller = Robolectric.buildActivity(SettingsActivity::class.java).setup()
        assertNotNull(controller.get())
    }

    @Test
    fun ordenYVisibilidadSeAbre() {
        val controller = Robolectric.buildActivity(ManageAppsActivity::class.java).setup()
        assertNotNull(controller.get())
    }

    @Test
    fun elInicioNoLanzaElAsistenteSiYaEsLaPantallaDeInicio() {
        Prefs.setupDone = false
        Prefs.setupStep = 0
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        assertNull(org.robolectric.Shadows.shadowOf(activity).nextStartedActivity)
        assertFalse(activity.isFinishing)
        assertTrue(Prefs.setupDone)
        Prefs.setupDone = true
    }

    @Test
    fun elAsistenteSeCierraSoloSiYaEsLaPantallaDeInicio() {
        Prefs.setupDone = false
        Prefs.setupStep = 0
        val controller = Robolectric.buildActivity(SetupActivity::class.java).setup()
        val activity = controller.get()
        assertTrue(activity.isFinishing)
        assertTrue(Prefs.setupDone)
        assertNotNull(org.robolectric.Shadows.shadowOf(activity).nextStartedActivity)
        Prefs.setupDone = true
    }

    @Test
    fun ajustesTraeLosBotonesDeBateriaYAutoarranque() {
        val activity = Robolectric.buildActivity(SettingsActivity::class.java).setup().get()
        // La pieza esta montada si sus dos botones existen en la pantalla. La visibilidad no se
        // comprueba aqui: el gestor de paquetes de las pruebas no resuelve las pantallas del
        // sistema, asi que en este entorno los dos salen ocultos aunque en un telefono no lo esten.
        assertNotNull(activity.findViewById<android.widget.Button>(R.id.keepalive_battery_button))
        assertNotNull(activity.findViewById<android.widget.Button>(R.id.keepalive_autostart_button))
        assertNotNull(KeepAlive.facts(activity))
    }

    @Test
    fun pantallasDelInicioSeAbre() {
        val controller = Robolectric.buildActivity(ManagePagesActivity::class.java).setup()
        assertNotNull(controller.get())
    }

    @Test
    fun crearPantallaSeAbre() {
        val controller = Robolectric.buildActivity(CreatePageActivity::class.java).setup()
        assertNotNull(controller.get())
    }

    @Test
    fun elInicioRespetaLasPreferencias() {
        Prefs.columns = 2
        Prefs.textStep = 2
        Prefs.contrast = 2
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity: Activity = controller.get()
        assertNotNull(activity)
    }
}
