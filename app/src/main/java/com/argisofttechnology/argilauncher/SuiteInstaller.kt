package com.argisofttechnology.argilauncher

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import java.security.MessageDigest

/**
 * La descarga y la comprobacion de las apps de la suite.
 *
 * El lanzador NO instala nada: instalar desde dentro de la app obliga a pedir el permiso
 * REQUEST_INSTALL_PACKAGES, y Google Play Protect clasifica como dañina cualquier app de fuera de
 * su tienda que pueda instalar paquetes. Se comprobo: con ese permiso, el aviso de app dañina sale
 * siempre, aunque el analisis del telefono no encuentre nada.
 *
 * Asi que el boton abre el navegador en la direccion publicada del APK, y la instalacion la hace
 * el sistema. Al volver al lanzador se comprueba lo que quedo instalado: que sea de Argi, por su
 * firma, y que sea la version que se ofrecia. Eso sustituye al sha256 de antes: la comprobacion se
 * hace despues, sobre lo instalado, y para el cliente es igual de segura.
 *
 * Este archivo no habla con el usuario: no tiene ni un texto.
 */
object SuiteInstaller {

    /** La huella del certificado de Argi Soft Technology, la unica con la que firmamos. */
    const val HUELLA_ARGI = "704d9912a6fbb19e91749208196deda8d4f4c6202deb635364fe0c1fa6f2e374"

    private const val PREFS = "suite-espera"

    /** Lo que se espera encontrar instalado despues de mandar al cliente al navegador. */
    data class Espera(
        val paquete: String,
        val version: String,
        val versionCode: Long,
        val nombre: String
    )

    /** Lo que se encontro al volver. */
    enum class Resultado {
        /** No hay nada instalado, o sigue la version vieja: no lo instalo. No es un error. */
        NO_INSTALADA,

        /** Esta instalada, es la version ofrecida y esta firmada por Argi. */
        CORRECTA,

        /** Hay algo instalado con ese nombre de paquete, pero no lo firmamos nosotros. */
        AJENA,

        /** No se pudo leer la firma de lo instalado. */
        SIN_LEER
    }

    /** Abre el navegador en la direccion del APK. Devuelve false si no hay ninguno. */
    fun abrirDescarga(context: Context, url: String): Boolean {
        if (url.isEmpty()) return false
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            false
        }
    }

    /** Apunta que se mando al cliente a instalar esto, para comprobarlo al volver. */
    fun recordar(context: Context, espera: Espera) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("paquete", espera.paquete)
            .putString("version", espera.version)
            .putLong("versionCode", espera.versionCode)
            .putString("nombre", espera.nombre)
            .apply()
    }

    /** Lo que se estaba esperando, o null. */
    fun espera(context: Context): Espera? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val paquete = prefs.getString("paquete", null) ?: return null
        return Espera(
            paquete = paquete,
            version = prefs.getString("version", "").orEmpty(),
            versionCode = prefs.getLong("versionCode", 0L),
            nombre = prefs.getString("nombre", "").orEmpty()
        )
    }

    /** Se acabo la espera: ya se dijo lo que habia. */
    fun olvidar(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    }

    /**
     * Mira lo que hay instalado y lo compara con lo que se esperaba.
     *
     * Primero la version: si sigue la vieja, o no hay nada, no se instalo. Solo despues se mira la
     * firma, porque una app que no esta no tiene firma que mirar.
     */
    fun comprobar(context: Context, espera: Espera): Resultado {
        val instalada = SuiteUpdates.versionInstalada(context.packageManager, espera.paquete)
            ?: return Resultado.NO_INSTALADA
        if (instalada < espera.versionCode) return Resultado.NO_INSTALADA
        val huella = huellaFirma(context.packageManager, espera.paquete) ?: return Resultado.SIN_LEER
        return if (huella == HUELLA_ARGI) Resultado.CORRECTA else Resultado.AJENA
    }

    /** El SHA-256 del certificado con el que esta firmada una app instalada, en minusculas. */
    fun huellaFirma(pm: PackageManager, paquete: String): String? {
        if (paquete.isEmpty()) return null
        return try {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pm.getPackageInfo(paquete, PackageManager.GET_SIGNING_CERTIFICATES)
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(paquete, PackageManager.GET_SIGNATURES)
            }
            val firmas = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val firma = info.signingInfo ?: return null
                if (firma.hasMultipleSigners()) firma.apkContentsSigners else firma.signingCertificateHistory
            } else {
                @Suppress("DEPRECATION")
                info.signatures
            }
            val primera = firmas?.firstOrNull() ?: return null
            val resumen = MessageDigest.getInstance("SHA-256").digest(primera.toByteArray())
            resumen.joinToString("") { "%02x".format(it) }
        } catch (e: Exception) {
            null
        }
    }

    /** El sha256 de un archivo, en minusculas. Se usa en las pruebas. */
    internal fun sha256(archivo: java.io.File): String {
        val resumen = MessageDigest.getInstance("SHA-256")
        archivo.inputStream().use { entrada ->
            val trozo = ByteArray(8192)
            while (true) {
                val leidos = entrada.read(trozo)
                if (leidos <= 0) break
                resumen.update(trozo, 0, leidos)
            }
        }
        return resumen.digest().joinToString("") { "%02x".format(it) }
    }
}
