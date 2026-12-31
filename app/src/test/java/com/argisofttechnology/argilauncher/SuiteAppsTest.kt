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
import java.io.File

/**
 * La tabla de las apps de la suite y la seccion del inicio.
 *
 * Lo que se comprueba aqui: que la tabla se lea bien (una linea por app, con sus cuatro campos),
 * que una app sin direccion o sin sha256 no se ofrezca para instalar, que una app ya instalada
 * deje de ofrecerse, y que el sha256 de un archivo se calcule como se espera.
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
    fun la_tabla_trae_las_cuatro_apps_en_orden() {
        val apps = SuiteApps.all(context)
        assertEquals(4, apps.size)
        assertEquals("Argi Phone", apps[0].name)
        assertEquals("Argi SMS", apps[1].name)
        assertEquals("Argi Notifications", apps[2].name)
        assertEquals("Argi Alarm", apps[3].name)
    }

    @Test
    fun los_paquetes_son_los_de_las_cuatro_apps() {
        val apps = SuiteApps.all(context)
        assertEquals("com.argisofttechnology.argiphone", apps[0].packageName)
        assertEquals("com.argisofttechnology.argisms", apps[1].packageName)
        assertEquals("com.argisofttechnology.arginotifications", apps[2].packageName)
        assertEquals("com.argisofttechnology.argialarm", apps[3].packageName)
    }

    @Test
    fun una_app_instalada_deja_de_ofrecerse() {
        // El propio lanzador esta instalado: sirve para comprobar la deteccion.
        assertTrue(SuiteApps.isInstalled(context, context.packageName))
        assertFalse(SuiteApps.isInstalled(context, "com.argisofttechnology.no.existe"))

        val faltan = SuiteApps.missing(context) { it == "com.argisofttechnology.argiphone" }
        assertEquals(3, faltan.size)
        assertEquals("Argi SMS", faltan[0].name)
    }

    @Test
    fun con_todas_instaladas_no_queda_seccion() {
        assertTrue(SuiteApps.missing(context) { true }.isEmpty())
    }

    @Test
    fun sin_paquete_configurado_se_sigue_ofreciendo() {
        assertFalse(SuiteApps.isInstalled(context, ""))
        val faltan = SuiteApps.missing(context) { paquete -> paquete.isEmpty() }
        assertEquals(4, faltan.size)
    }

    @Test
    fun la_tabla_se_lee_por_lineas_y_se_salta_lo_que_no_vale() {
        val texto = """
            # un comentario
            argi.phone=com.argi.phone|1.2.0|https://ejemplo/ArgiPhone-1.2.0.apk|AABBCC
            argi.sms=com.argi.sms|||
            sin_punto_igual
            argi.sin.textos=com.argi.x|1.0|https://ejemplo/x.apk|dd
        """.trimIndent()
        val filas = SuiteApps.leer(texto)
        assertEquals(3, filas.size)

        assertEquals("phone", filas[0].id)
        assertEquals("com.argi.phone", filas[0].packageName)
        assertEquals("1.2.0", filas[0].version)
        assertEquals("https://ejemplo/ArgiPhone-1.2.0.apk", filas[0].url)
        // El sha256 se guarda en minusculas, para poder compararlo sin sorpresas.
        assertEquals("aabbcc", filas[0].sha256)

        // Una linea con los campos vacios no se inventa nada.
        assertEquals("com.argi.sms", filas[1].packageName)
        assertEquals("", filas[1].version)
        assertEquals("", filas[1].url)
        assertEquals("", filas[1].sha256)
    }

    @Test
    fun sin_direccion_o_sin_sha256_no_se_ofrece_instalar() {
        val conTodo = SuiteApps.App(
            "phone", "Argi Phone", "Llamadas", "com.argi.phone", "1.2.0",
            "https://ejemplo/ArgiPhone-1.2.0.apk",
            "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"
        )
        assertTrue(conTodo.ready)

        assertFalse(conTodo.copy(url = "").ready)
        assertFalse(conTodo.copy(sha256 = "").ready)
        // Un sha256 a medias tampoco vale.
        assertFalse(conTodo.copy(sha256 = "0123456789abcdef").ready)
    }

    @Test
    fun el_sha256_de_un_archivo_es_el_que_toca() {
        val vacio = File(context.cacheDir, "vacio.bin").apply {
            parentFile?.mkdirs()
            writeBytes(ByteArray(0))
        }
        // Vector conocido: el sha256 de un archivo vacio.
        assertEquals(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
            SuiteInstaller.sha256(vacio)
        )
        vacio.delete()
    }

    @Test
    fun la_pantalla_principal_muestra_las_cuatro_con_su_boton() {
        val textos = textos()
        assertTrue(textos.any { it == "Argi Phone. Calls and contacts" })
        assertTrue(textos.any { it == "Argi SMS. Text messages" })
        assertTrue(textos.any { it == "Argi Notifications. Alerts and notifications" })
        assertTrue(textos.any { it == "Argi Alarm. Alarms, timer and stopwatch" })
        // Las cuatro estan publicadas: ninguna dice "Coming soon" y cada una tiene su boton,
        // el de descargar o, si el permiso no esta dado, el que lleva a darlo.
        assertTrue(textos.none { it.endsWith("Coming soon.") })
        val botones = textos.count { it.startsWith("Download ") || it == "Open the permission to install applications" }
        assertEquals(4, botones)
    }

    @Test
    fun una_app_sin_direccion_o_sin_sha_sale_como_proximamente() {
        val filas = SuiteApps.leer(
            """
            # comentario
            argi.phone=com.argisofttechnology.argiphone|||
            argi.sms=com.argisofttechnology.argisms|1.0|https://ejemplo/apk|1234
            """.trimIndent()
        )
        assertEquals(2, filas.size)
        // Sin direccion ni sha256 no esta lista.
        assertFalse(filas[0].url.isNotEmpty() && filas[0].sha256.length == 64)
        // Con direccion pero con un sha256 a medias tampoco.
        assertFalse(filas[1].url.isNotEmpty() && filas[1].sha256.length == 64)
    }
}
