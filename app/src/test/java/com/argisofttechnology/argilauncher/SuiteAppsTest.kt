package com.argisofttechnology.argilauncher

import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * La seccion de las apps de la suite en la pantalla principal: que esten las tres que existen, que
 * Argi Alarm no aparezca, que sin enlace diga "proximamente" sin boton, y que una app ya instalada
 * deje de ofrecerse.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class SuiteAppsTest {

    private val context get() = RuntimeEnvironment.getApplication()

    @Before
    fun preparar() {
        Prefs.init(context)
        Prefs.setupDone = true
    }

    private fun textos(): List<String> {
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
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
    fun son_tres_y_en_orden() {
        val apps = SuiteApps.all(context)
        assertEquals(3, apps.size)
        assertEquals("Argi Phone", apps[0].name)
        assertEquals("Argi SMS", apps[1].name)
        assertEquals("Argi Notifications", apps[2].name)
    }

    @Test
    fun argi_alarm_no_esta_porque_todavia_no_existe() {
        assertTrue(SuiteApps.all(context).none { it.name.contains("Alarm") })
    }

    @Test
    fun una_app_instalada_deja_de_ofrecerse() {
        // El propio lanzador esta instalado: sirve para comprobar la deteccion.
        assertTrue(SuiteApps.isInstalled(context, context.packageName))
        assertFalse(SuiteApps.isInstalled(context, "com.argisofttechnology.no.existe"))
    }

    @Test
    fun los_paquetes_configurados_son_los_de_las_tres_apps() {
        val apps = SuiteApps.all(context)
        assertEquals("com.argisofttechnology.argiphone", apps[0].packageName)
        assertEquals("com.argisofttechnology.argisms", apps[1].packageName)
        assertEquals("com.argisofttechnology.arginotifications", apps[2].packageName)
    }

    @Test
    fun una_app_instalada_desaparece_de_la_lista() {
        val faltan = SuiteApps.missing(context) { it == "com.argisofttechnology.argiphone" }
        assertEquals(2, faltan.size)
        assertEquals("Argi SMS", faltan[0].name)
        assertEquals("Argi Notifications", faltan[1].name)
    }

    @Test
    fun con_las_tres_instaladas_no_queda_seccion() {
        val faltan = SuiteApps.missing(context) { true }
        assertTrue(faltan.isEmpty())
    }

    @Test
    fun sin_paquete_configurado_se_sigue_ofreciendo() {
        // Sin nombre de paquete no se puede saber, y se ofrece igual: mejor eso que esconderla.
        assertFalse(SuiteApps.isInstalled(context, ""))
        // Un paquete vacio no se puede comprobar: se ofrece igual.
        val faltan = SuiteApps.missing(context) { paquete -> paquete.isEmpty() }
        assertEquals(3, faltan.size)
    }

    @Test
    fun la_pantalla_principal_muestra_las_tres_y_dice_proximamente() {
        val textos = textos()
        assertTrue(textos.any { it == "Argi Phone. Calls and contacts. Coming soon." })
        assertTrue(textos.any { it == "Argi SMS. Text messages. Coming soon." })
        assertTrue(textos.any { it == "Argi Notifications. Alerts and notifications. Coming soon." })
        assertTrue(textos.none { it.startsWith("Download ") })
        assertTrue(textos.none { it.contains("Argi Alarm") })
    }
}
