package com.argisofttechnology.argilauncher

import android.content.Context

/**
 * Las aplicaciones de Argi Suite que se instalan aparte.
 *
 * La tabla esta en `assets/suite-apps.properties`: una linea por app, con el paquete, la version,
 * la direccion de descarga y el sha256. Ese es el unico sitio donde se cambia la version de una
 * app de la suite; aqui no hay ninguna direccion escrita.
 *
 * Los nombres y lo que hace cada app son textos, y viven en `strings.xml`. Un id que no tenga
 * textos se ignora: es preferible no ofrecer una app a ofrecerla sin nombre.
 *
 * Cuando ya estan todas instaladas la seccion desaparece: deja de servir y no estorba.
 *
 * Si el nombre de paquete no esta configurado no se puede saber si la app esta instalada, y se
 * sigue ofreciendo. Es a proposito: mejor ofrecer de mas que esconder una app que el cliente
 * necesita.
 */
object SuiteApps {

    /** Nombre del archivo de la tabla, dentro de assets. */
    const val TABLA = "suite-apps.properties"

    data class App(
        val id: String,
        val name: String,
        val what: String,
        val packageName: String,
        val version: String,
        val url: String,
        val sha256: String
    ) {
        /**
         * Se puede descargar e instalar: hay direccion y hay un sha256 completo que comprobar.
         * Sin las dos cosas, la app sale como proximamente y sin boton.
         */
        val ready: Boolean get() = url.isNotEmpty() && sha256.length == 64
    }

    /** Una linea de la tabla, ya separada y sin textos. */
    data class Fila(
        val id: String,
        val packageName: String,
        val version: String,
        val url: String,
        val sha256: String
    )

    fun all(context: Context): List<App> {
        val texto = context.assets.open(TABLA).bufferedReader().use { it.readText() }
        return leer(texto).mapNotNull { fila ->
            val textos = textos(context, fila.id) ?: return@mapNotNull null
            App(
                id = fila.id,
                name = textos.first,
                what = textos.second,
                packageName = fila.packageName,
                version = fila.version,
                url = fila.url,
                sha256 = fila.sha256
            )
        }
    }

    /**
     * Separa la tabla. Cada linea util es `id=paquete|version|direccion|sha256`.
     * Las lineas vacias, las que empiezan por # y las que no tienen los cuatro campos se
     * convierten en una fila con lo que haya; el resto se queda vacio.
     */
    internal fun leer(texto: String): List<Fila> {
        val filas = ArrayList<Fila>()
        texto.lineSequence().forEach { linea ->
            val limpia = linea.trim()
            if (limpia.isEmpty() || limpia.startsWith("#")) return@forEach
            val corte = limpia.indexOf('=')
            if (corte <= 0) return@forEach
            val clave = limpia.substring(0, corte).trim()
            val campos = limpia.substring(corte + 1).split('|')
            fun campo(i: Int): String = campos.getOrNull(i)?.trim() ?: ""
            val id = if (clave.startsWith("argi.")) clave.removePrefix("argi.") else clave
            if (id.isEmpty()) return@forEach
            filas.add(
                Fila(
                    id = id,
                    packageName = campo(0),
                    version = campo(1),
                    url = campo(2),
                    sha256 = campo(3).lowercase()
                )
            )
        }
        return filas
    }

    internal fun textos(context: Context, id: String): Pair<String, String>? {
        val par = when (id) {
            "phone" -> R.string.suite_phone_name to R.string.suite_phone_what
            "sms" -> R.string.suite_sms_name to R.string.suite_sms_what
            "notifications" -> R.string.suite_notifications_name to R.string.suite_notifications_what
            "alarm" -> R.string.suite_alarm_name to R.string.suite_alarm_what
            else -> null
        } ?: return null
        return context.getString(par.first) to context.getString(par.second)
    }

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

    internal fun isInstalled(context: Context, packageName: String): Boolean {
        if (packageName.isEmpty()) return false
        return try {
            context.packageManager.getPackageInfo(packageName, 0)
            true
        } catch (e: android.content.pm.PackageManager.NameNotFoundException) {
            false
        }
    }
}
