package com.argisofttechnology.argilauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config

/**
 * La lectura del manifiesto de versiones.
 *
 * Lo que se comprueba aqui es lo que se puede comprobar sin red: que un manifiesto bueno se
 * entienda, que uno roto no se toque, y que una entrada a medias se descarte en vez de ofrecerse.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class SuiteUpdatesTest {

    private val sha = "05659913724a1a3c6784d15ac8bba8add87ca21d3830c2a155e0433a64bb61b4"

    @Test
    fun un_manifiesto_bueno_se_entiende() {
        val texto = """
            {
              "apps": [
                {"id":"alarm","paquete":"com.argisofttechnology.argialarm","version":"1.0.0",
                 "versionCode":1,"url":"https://ejemplo/ArgiAlarm-1.0.0.apk","sha256":"$sha"}
              ],
              "lanzador": {"paquete":"com.argisofttechnology.argilauncher","version":"1.7.1",
                           "versionCode":9,"url":"https://ejemplo/ArgiLauncher-1.7.1.apk","sha256":"$sha"}
            }
        """.trimIndent()
        val estado = SuiteUpdates.interpretar(texto, momento = 1000L, deCopia = false)
        assertTrue(estado is SuiteUpdates.Estado.Ok)
        estado as SuiteUpdates.Estado.Ok
        assertEquals(1, estado.apps.size)
        assertEquals("1.0.0", estado.apps[0].version)
        assertEquals(1L, estado.apps[0].versionCode)
        assertTrue(estado.apps[0].completo)
        assertEquals("1.7.1", estado.lanzador?.version)
        assertFalse(estado.deCopia)
    }

    @Test
    fun un_manifiesto_roto_no_se_toca() {
        assertTrue(SuiteUpdates.interpretar("no es json", 0L, false) is SuiteUpdates.Estado.Ilegible)
        assertTrue(SuiteUpdates.interpretar("""{"apps":[]}""", 0L, false) is SuiteUpdates.Estado.Ilegible)
    }

    @Test
    fun una_entrada_a_medias_se_descarta() {
        val texto = """
            {
              "apps": [
                {"id":"phone","paquete":"com.argisofttechnology.argiphone","version":"1.26",
                 "versionCode":32,"url":"https://ejemplo/ArgiPhone-1.26.apk","sha256":"1234"},
                {"id":"sms","paquete":"","version":"1.8.1","versionCode":10,
                 "url":"https://ejemplo/ArgiSMS-1.8.1.apk","sha256":"$sha"}
              ],
              "lanzador": {"paquete":"com.argisofttechnology.argilauncher","version":"1.7.1",
                           "versionCode":9,"url":"https://ejemplo/ArgiLauncher-1.7.1.apk","sha256":"$sha"}
            }
        """.trimIndent()
        val estado = SuiteUpdates.interpretar(texto, 0L, false)
        assertTrue(estado is SuiteUpdates.Estado.Ok)
        estado as SuiteUpdates.Estado.Ok
        // El sha256 a medias y la entrada sin paquete no llegan a la lista.
        assertEquals(0, estado.apps.size)
    }
    /** Deja instalado un paquete con ese versionCode, como si estuviera en el telefono. */
    private fun instalar(pm: PackageManager, paquete: String, versionCode: Long) {
        val info = PackageInfo().apply {
            packageName = paquete
            this.versionCode = versionCode.toInt()
            applicationInfo = ApplicationInfo().apply { packageName = paquete }
            longVersionCode = versionCode
        }
        Shadows.shadowOf(pm).installPackage(info)
    }

    private fun manifiesto(versionPhone: String, vcPhone: Long): String = """
        {
          "apps": [
            {"id":"phone","paquete":"com.argisofttechnology.argiphone","version":"$versionPhone",
             "versionCode":$vcPhone,"url":"https://ejemplo/ArgiPhone-$versionPhone.apk","sha256":"$sha"}
          ]
        }
    """.trimIndent()

    /**
     * Lo que el boton tiene que decir: con la version vieja instalada, que hay actualizacion; con
     * la nueva instalada, que esta al dia.
     */
    @Test
    fun con_la_vieja_instalada_hay_actualizacion_y_con_la_nueva_no() {
        val context = RuntimeEnvironment.getApplication()
        val pm = context.packageManager
        val paquete = "com.argisofttechnology.argiphone"

        // Telefono con la 1.26 (versionCode 32) y manifiesto con la 1.27 (33).
        instalar(pm, paquete, 32)
        val viejo = SuiteUpdates.interpretar(manifiesto("1.27", 33), 0L, false)
        assertEquals(1, SuiteUpdates.atrasadas(context, viejo).size)
        assertEquals("1.27", SuiteUpdates.atrasadas(context, viejo)[0].remoto.version)

        // El mismo telefono, ya con la 1.27 instalada: no hay nada que ofrecer.
        instalar(pm, paquete, 33)
        assertEquals(0, SuiteUpdates.atrasadas(context, viejo).size)

        // Y si el telefono va por delante de lo publicado, tampoco se le ofrece nada.
        instalar(pm, paquete, 34)
        assertEquals(0, SuiteUpdates.atrasadas(context, viejo).size)
    }

    /** Una app que no esta instalada no entra en las actualizaciones: para esa esta la descarga. */
    @Test
    fun una_app_que_no_esta_instalada_no_sale_como_actualizacion() {
        val context = RuntimeEnvironment.getApplication()
        val estado = SuiteUpdates.interpretar(manifiesto("1.27", 33), 0L, false)
        assertEquals(0, SuiteUpdates.atrasadas(context, estado).size)
    }
    /** La fecha del manifiesto se lee bien, que es lo que decide cual de las fuentes es la buena. */
    @Test
    fun la_fecha_del_manifiesto_se_entiende() {
        assertEquals(0L, SuiteUpdates.fecha(""))
        assertEquals(0L, SuiteUpdates.fecha("ayer"))
        val antes = SuiteUpdates.fecha("2026-12-31T15:20:31Z")
        val despues = SuiteUpdates.fecha("2026-12-31T15:43:45Z")
        assertTrue(despues > antes)
        assertTrue(antes > 0L)
    }
}