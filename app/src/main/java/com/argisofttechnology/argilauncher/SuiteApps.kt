package com.argisofttechnology.argilauncher

import android.content.Context
import android.content.pm.PackageManager

/**
 * Las aplicaciones de la suite que se instalan aparte.
 *
 * La prueba es de la suite entera, así que tienen que estar a un toque desde el inicio. Cuando ya
 * están todas instaladas la sección desaparece: deja de servir y no estorba.
 *
 * Argi Alarm todavía no existe y no aparece aquí. Cuando exista se añade en un sitio: esta lista y
 * sus textos.
 *
 * Si el nombre de paquete no está configurado no se puede saber si la app está instalada, y se
 * sigue ofreciendo. Es a propósito: mejor ofrecer de más que esconder una app que el cliente
 * necesita.
 */
object SuiteApps {

    data class App(
        val name: String,
        val what: String,
        val url: String,
        val packageName: String
    )

    fun all(context: Context): List<App> = listOf(
        App(
            context.getString(R.string.suite_phone_name),
            context.getString(R.string.suite_phone_what),
            BuildConfig.ARGI_SUITE_PHONE_URL.trim(),
            BuildConfig.ARGI_SUITE_PHONE_PACKAGE.trim()
        ),
        App(
            context.getString(R.string.suite_sms_name),
            context.getString(R.string.suite_sms_what),
            BuildConfig.ARGI_SUITE_SMS_URL.trim(),
            BuildConfig.ARGI_SUITE_SMS_PACKAGE.trim()
        ),
        App(
            context.getString(R.string.suite_notifications_name),
            context.getString(R.string.suite_notifications_what),
            BuildConfig.ARGI_SUITE_NOTIFICATIONS_URL.trim(),
            BuildConfig.ARGI_SUITE_NOTIFICATIONS_PACKAGE.trim()
        )
    )

    /** Las que faltan por instalar. */
    fun missing(context: Context): List<App> =
        missing(context) { paquete -> isInstalled(context, paquete) }

    /**
     * Igual, pero con la comprobacion de si esta instalada pasada por fuera. Sirve para poder
     * probar la regla sin un telefono delante.
     */
    internal fun missing(context: Context, instalada: (String) -> Boolean): List<App> =
        all(context).filter { app ->
            app.packageName.isEmpty() || !instalada(app.packageName)
        }

    fun isInstalled(context: Context, packageName: String): Boolean {
        if (packageName.isEmpty()) return false
        return try {
            context.packageManager.getPackageInfo(packageName, 0)
            true
        } catch (e: PackageManager.NameNotFoundException) {
            false
        }
    }
}
