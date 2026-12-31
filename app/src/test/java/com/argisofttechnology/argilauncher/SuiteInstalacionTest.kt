package com.argisofttechnology.argilauncher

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
 * La comprobacion de lo que quedo instalado tras volver del navegador.
 *
 * Lo que se comprueba aqui es la parte que importa para el cliente: que «no lo instalo» no se
 * confunda con «instalo otra cosa». La firma de verdad no se puede montar en una prueba sin un
 * certificado, asi que aqui se cubre la version y la ausencia.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class SuiteInstalacionTest {

    private val context get() = RuntimeEnvironment.getApplication()
    private val paquete = "com.argisofttechnology.argiphone"

    private fun instalar(pm: PackageManager, versionCode: Long) {
        val info = PackageInfo().apply {
            packageName = paquete
            this.versionCode = versionCode.toInt()
            applicationInfo = ApplicationInfo().apply { packageName = paquete }
            longVersionCode = versionCode
        }
        Shadows.shadowOf(pm).installPackage(info)
    }

    private fun espera(versionCode: Long) = SuiteInstaller.Espera(paquete, "1.27", versionCode, "Argi Phone")

    @Test
    fun si_no_hay_nada_instalado_es_que_no_lo_instalo() {
        assertEquals(
            SuiteInstaller.Resultado.NO_INSTALADA,
            SuiteInstaller.comprobar(context, espera(33))
        )
    }

    @Test
    fun si_sigue_la_version_vieja_tampoco_se_instalo() {
        instalar(context.packageManager, 32)
        assertEquals(
            SuiteInstaller.Resultado.NO_INSTALADA,
            SuiteInstaller.comprobar(context, espera(33))
        )
    }

    @Test
    fun una_app_sin_firma_legible_no_se_da_por_buena() {
        instalar(context.packageManager, 33)
        val resultado = SuiteInstaller.comprobar(context, espera(33))
        // Sin firma no se puede afirmar que sea nuestra: nunca CORRECTA.
        assertEquals(true, resultado == SuiteInstaller.Resultado.SIN_LEER || resultado == SuiteInstaller.Resultado.AJENA)
    }

    @Test
    fun la_espera_se_guarda_y_se_borra() {
        SuiteInstaller.recordar(context, espera(33))
        val guardada = SuiteInstaller.espera(context)
        assertEquals(paquete, guardada?.paquete)
        assertEquals(33L, guardada?.versionCode)
        SuiteInstaller.olvidar(context)
        assertEquals(null, SuiteInstaller.espera(context))
    }
}
