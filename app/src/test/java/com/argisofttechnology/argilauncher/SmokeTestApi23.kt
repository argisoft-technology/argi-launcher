package com.argisofttechnology.argilauncher

import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Las mismas pantallas, pero en Android 6 (API 23), que es el suelo de la aplicacion.
 * Sirve para atrapar llamadas a metodos que no existen en esa version.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [23])
class SmokeTestApi23 {

    @Before
    fun preparar() {
        Prefs.init(RuntimeEnvironment.getApplication())
        Prefs.setupDone = true
    }

    @Test
    fun inicioSeAbreEnAndroid6() {
        assertNotNull(Robolectric.buildActivity(MainActivity::class.java).setup().get())
    }

    @Test
    fun asistenteSeAbreEnAndroid6() {
        Prefs.setupDone = false
        assertNotNull(Robolectric.buildActivity(SetupActivity::class.java).setup().get())
        Prefs.setupDone = true
    }

    @Test
    fun listaSeAbreEnAndroid6() {
        assertNotNull(Robolectric.buildActivity(AllAppsActivity::class.java).setup().get())
    }

    @Test
    fun ajustesSeAbreEnAndroid6() {
        assertNotNull(Robolectric.buildActivity(SettingsActivity::class.java).setup().get())
    }

    @Test
    fun pantallasDelInicioSeAbreEnAndroid6() {
        assertNotNull(Robolectric.buildActivity(ManagePagesActivity::class.java).setup().get())
    }

    @Test
    fun crearPantallaSeAbreEnAndroid6() {
        assertNotNull(Robolectric.buildActivity(CreatePageActivity::class.java).setup().get())
    }

    @Test
    fun ordenSeAbreEnAndroid6() {
        assertNotNull(Robolectric.buildActivity(ManageAppsActivity::class.java).setup().get())
    }
}
