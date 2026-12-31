package com.argisofttechnology.argilauncher

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Descarga una app de la suite y la manda al instalador del sistema.
 *
 * Reglas, y no se saltan:
 * - Se descarga al almacenamiento propio de la app, nunca a una carpeta publica.
 * - Antes de instalar se comprueba el sha256 contra el que dice la tabla. Si no coincide, el
 *   archivo se borra y no se instala nada.
 * - Si la descarga se corta, se borra lo descargado y se puede volver a intentar.
 * - Sin el permiso de instalar apps no se intenta nada: se dice y se ofrece la pantalla del
 *   permiso.
 *
 * Los avisos llegan en el hilo principal, listos para hablar.
 */
object SuiteInstaller {

    /** Lo que puede salir mal, para que la pantalla lo pueda decir con palabras. */
    enum class Fallo {
        SIN_PERMISO,
        SIN_RED,
        SERVIDOR,
        SHA,
        ESCRITURA,
        INSTALADOR
    }

    sealed class Resultado {
        /** Descargada, comprobada y el instalador del sistema ya abierto. */
        object Instalando : Resultado()

        data class Error(val fallo: Fallo) : Resultado()
    }

    private const val TIMEOUT_CONEXION_MS = 15_000
    private const val TIMEOUT_LECTURA_MS = 20_000
    private const val TAMANO_TROZO = 32 * 1024

    private val handler = Handler(Looper.getMainLooper())
    private val enCurso = HashSet<String>()

    fun carpeta(context: Context): File = File(context.filesDir, "suite")

    /** Nombre del archivo ya descargado de una app, con su version. */
    fun archivo(context: Context, app: SuiteApps.App): File =
        File(carpeta(context), "${app.packageName}-${app.version}.apk")

    /**
     * Android 8 y siguientes obligan a que el usuario permita instalar apps a mano. Por debajo de
     * Android 8 no existe ese permiso y se puede instalar siempre.
     */
    fun puedeInstalar(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= 26) context.packageManager.canRequestPackageInstalls() else true

    /**
     * Abre la pantalla del permiso de ESTA app, no la lista general de apps.
     * Devuelve false si el telefono no tiene esa pantalla.
     */
    fun abrirAjustesDeInstalacion(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 26) return false
        val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES)
            .setData(Uri.parse("package:" + context.packageName))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            true
        } catch (e: ActivityNotFoundException) {
            false
        }
    }

    /**
     * Descarga e instala una app. `onProgreso` recibe de 0 a 100, o -1 cuando el servidor no dice
     * el tamano. Se llama pocas veces a proposito: un aviso por cada trozo vuelve loco al lector.
     */
    fun descargarEInstalar(
        context: Context,
        app: SuiteApps.App,
        onProgreso: (Int) -> Unit,
        onFin: (Resultado) -> Unit
    ) {
        if (!app.ready) {
            onFin(Resultado.Error(Fallo.SERVIDOR))
            return
        }
        if (!puedeInstalar(context)) {
            onFin(Resultado.Error(Fallo.SIN_PERMISO))
            return
        }
        synchronized(enCurso) {
            if (!enCurso.add(app.packageName)) return
        }
        val appContext = context.applicationContext
        Thread {
            val resultado = try {
                descargar(appContext, app, onProgreso)
            } catch (e: IOException) {
                Resultado.Error(Fallo.SIN_RED)
            } catch (e: SecurityException) {
                Resultado.Error(Fallo.ESCRITURA)
            } finally {
                synchronized(enCurso) { enCurso.remove(app.packageName) }
            }
            handler.post { onFin(resultado) }
        }.start()
    }

    /** Vuelve a abrir el instalador con un archivo ya descargado y comprobado. */
    fun instalar(context: Context, app: SuiteApps.App): Resultado {
        if (!puedeInstalar(context)) return Resultado.Error(Fallo.SIN_PERMISO)
        val archivo = archivo(context, app)
        if (!archivo.isFile) return Resultado.Error(Fallo.SERVIDOR)
        return if (abrirInstalador(context, archivo)) Resultado.Instalando
        else Resultado.Error(Fallo.INSTALADOR)
    }

    private fun descargar(
        context: Context,
        app: SuiteApps.App,
        onProgreso: (Int) -> Unit
    ): Resultado {
        val destino = archivo(context, app)

        // Si ya esta descargada y es la buena, no se vuelve a bajar: solo se instala.
        if (destino.isFile && sha256(destino) == app.sha256) {
            return if (abrirInstalador(context, destino)) Resultado.Instalando
            else Resultado.Error(Fallo.INSTALADOR)
        }

        val carpeta = carpeta(context)
        if (!carpeta.isDirectory && !carpeta.mkdirs()) return Resultado.Error(Fallo.ESCRITURA)

        // Se borran las versiones anteriores de esta misma app y los restos de intentos cortados.
        carpeta.listFiles()?.forEach { viejo ->
            if (viejo.isFile && viejo.name.startsWith("${app.packageName}-") && viejo != destino) {
                viejo.delete()
            }
        }
        val temporal = File(carpeta, "${app.packageName}.part")
        temporal.delete()

        val conexion = (URL(app.url).openConnection() as HttpURLConnection).apply {
            connectTimeout = TIMEOUT_CONEXION_MS
            readTimeout = TIMEOUT_LECTURA_MS
            instanceFollowRedirects = true
            requestMethod = "GET"
        }
        try {
            val codigo = conexion.responseCode
            if (codigo !in 200..299) return Resultado.Error(Fallo.SERVIDOR)
            val total = conexion.contentLengthLong
            val resumen = MessageDigest.getInstance("SHA-256")
            var leidos = 0L
            var ultimoAviso = -1

            conexion.inputStream.use { entrada ->
                java.io.FileOutputStream(temporal).use { salida ->
                    val trozo = ByteArray(TAMANO_TROZO)
                    while (true) {
                        val n = entrada.read(trozo)
                        if (n <= 0) break
                        salida.write(trozo, 0, n)
                        resumen.update(trozo, 0, n)
                        leidos += n
                        val aviso = if (total > 0) ((leidos * 100) / total).toInt() else -1
                        if (total > 0 && aviso != ultimoAviso && (aviso % 10 == 0 || aviso >= 100)) {
                            ultimoAviso = aviso
                            handler.post { onProgreso(aviso) }
                        }
                    }
                    salida.flush()
                }
            }

            val calculado = resumen.digest().joinToString("") { "%02x".format(it) }
            if (!calculado.equals(app.sha256, ignoreCase = true)) {
                temporal.delete()
                return Resultado.Error(Fallo.SHA)
            }

            if (destino.exists()) destino.delete()
            if (!temporal.renameTo(destino)) {
                temporal.delete()
                return Resultado.Error(Fallo.ESCRITURA)
            }

            handler.post { onProgreso(100) }
            return if (abrirInstalador(context, destino)) Resultado.Instalando
            else Resultado.Error(Fallo.INSTALADOR)
        } finally {
            conexion.disconnect()
            if (temporal.exists()) temporal.delete()
        }
    }

    private fun abrirInstalador(context: Context, archivo: File): Boolean {
        val uri = try {
            FileProvider.getUriForFile(context, context.packageName + ".archivos", archivo)
        } catch (e: IllegalArgumentException) {
            return false
        }
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            true
        } catch (e: ActivityNotFoundException) {
            false
        }
    }

    /** Sha256 de un archivo, en minusculas. */
    internal fun sha256(archivo: File): String {
        val resumen = MessageDigest.getInstance("SHA-256")
        archivo.inputStream().use { entrada ->
            val trozo = ByteArray(TAMANO_TROZO)
            while (true) {
                val n = entrada.read(trozo)
                if (n <= 0) break
                resumen.update(trozo, 0, n)
            }
        }
        return resumen.digest().joinToString("") { "%02x".format(it) }
    }
}
