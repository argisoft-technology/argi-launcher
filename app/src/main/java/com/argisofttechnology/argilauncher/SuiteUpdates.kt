package com.argisofttechnology.argilauncher

import android.content.Context
import android.content.pm.PackageManager
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Lo que hay publicado hoy de la suite.
 *
 * La tabla de `assets/suite-apps.properties` se queda fija desde que se instala el APK, asi que no
 * sirve para saber si hay versiones nuevas. Esto lee `suite.json`, un archivo pequeno que los
 * workflows que publican reescriben en el mismo momento en que suben cada Release.
 *
 * La direccion es fija y se lee sin sesion, desde raw.githubusercontent.com.
 *
 * Si no hay red o el archivo no se puede leer, se devuelve la ultima copia buena guardada y se
 * dice de cuando es. Si tampoco hay copia, se dice que no se pudo comprobar: nunca se afirma que
 * todo esta al dia cuando no se sabe.
 *
 * Este archivo no habla con el usuario: no tiene ni un texto. Los textos viven en `strings.xml`.
 */
object SuiteUpdates {

    /**
     * Las direcciones del manifiesto, en el orden en que se prueban.
     *
     * La primera es la API de GitHub: no pasa por la cache del CDN y devuelve el archivo al
     * instante. La segunda es jsDelivr, que tampoco se queda pegada. La tercera es la direccion
     * de raw, que es la mas sencilla pero puede servir una copia vieja durante un buen rato: se
     * la vio devolviendo el manifiesto de hacia veinte minutos con la cache pegada.
     *
     * Si una falla se pasa a la siguiente. Si fallan las tres, queda la copia guardada.
     */
    val FUENTES: List<Fuente> = listOf(
        Fuente(
            "https://api.github.com/repos/argisoft-technology/argi-suite/contents/suite.json",
            "application/vnd.github.raw"
        ),
        Fuente("https://raw.githubusercontent.com/argisoft-technology/argi-suite/main/suite.json", null),
        Fuente("https://cdn.jsdelivr.net/gh/argisoft-technology/argi-suite@main/suite.json", null)
    )

    /** Una direccion de la que se puede leer el manifiesto. */
    data class Fuente(val url: String, val acepta: String?)

    /** Nombre del archivo donde se guarda la ultima lectura buena. */
    private const val CACHE = "suite-manifiesto"

    private const val ESPERA_CONEXION_MS = 8_000
    private const val ESPERA_LECTURA_MS = 8_000

    /** Una app tal como la publica el manifiesto. */
    data class Remoto(
        val id: String,
        val paquete: String,
        val version: String,
        val versionCode: Long,
        val url: String,
        val sha256: String
    ) {
        /** Tiene lo necesario para descargar y comprobar: direccion y sha256 completo. */
        val completo: Boolean get() = url.isNotEmpty() && sha256.length == 64
    }

    /**
     * El resultado de mirar el manifiesto.
     *
     * `Ok` puede venir de la red o de la copia guardada; `deCopia` y `momento` lo dicen, para que
     * quien lo muestre pueda avisar de que la informacion es de antes.
     */
    sealed class Estado {
        data class Ok(
            val apps: List<Remoto>,
            val lanzador: Remoto?,
            val momento: Long,
            val deCopia: Boolean,
            /** La fecha que trae el propio manifiesto, en milisegundos. 0 si no se pudo leer. */
            val actualizado: Long = 0L
        ) : Estado()

        /** No se pudo leer y no hay copia guardada: no se sabe si hay algo nuevo. */
        object SinDatos : Estado()

        /** Se leyo, pero no se entiende: no se toca nada. */
        object Ilegible : Estado()
    }

    /** Una app que esta instalada y publicada mas nueva que la que tiene el telefono. */
    data class Atrasada(val remoto: Remoto, val instalada: Long)

    /**
     * Lee el manifiesto. Llama a la red: no lo llames desde el hilo principal.
     *
     * Si la red falla, intenta la copia guardada. Si la copia tampoco sirve, `SinDatos`.
     */
    fun leer(context: Context): Estado {
        // Se preguntan las dos primeras fuentes y se hace caso a la que traiga el manifiesto mas
        // nuevo: asi una cache pegada en una de ellas no hace creer que todo esta al dia.
        var mejor: Estado.Ok? = null
        var mejorTexto: String? = null
        var leidas = 0
        for (fuente in FUENTES) {
            if (leidas >= 2 && mejor != null) break
            val texto = descargar(fuente) ?: continue
            val estado = interpretar(texto, momento = System.currentTimeMillis(), deCopia = false)
            if (estado !is Estado.Ok) continue
            leidas++
            if (mejor == null || estado.actualizado > mejor.actualizado) {
                mejor = estado
                mejorTexto = texto
            }
        }
        if (mejor != null && mejorTexto != null) {
            guardar(context, mejorTexto)
            return mejor
        }
        val copia = leerCopia(context) ?: return Estado.SinDatos
        return interpretar(copia.first, momento = copia.second, deCopia = true)
    }

    /** Baja el manifiesto de una fuente. Devuelve null si no hay red o la respuesta no es buena. */
    private fun descargar(fuente: Fuente): String? {
        var conexion: HttpURLConnection? = null
        return try {
            conexion = (URL(fuente.url).openConnection() as HttpURLConnection).apply {
                connectTimeout = ESPERA_CONEXION_MS
                readTimeout = ESPERA_LECTURA_MS
                requestMethod = "GET"
                instanceFollowRedirects = true
                setRequestProperty("Accept", fuente.acepta ?: "application/json")
            }
            if (conexion.responseCode != HttpURLConnection.HTTP_OK) return null
            conexion.inputStream.bufferedReader().use { it.readText() }
        } catch (e: Exception) {
            null
        } finally {
            conexion?.disconnect()
        }
    }

    /**
     * Convierte el texto del manifiesto en apps.
     *
     * Una entrada sin paquete, sin version o con la direccion o el sha256 a medias se descarta:
     * es preferible no ofrecer una actualizacion a ofrecer una que no se puede comprobar.
     */
    internal fun interpretar(texto: String, momento: Long, deCopia: Boolean): Estado {
        val raiz = try {
            JSONObject(texto)
        } catch (e: Exception) {
            return Estado.Ilegible
        }
        val lista = raiz.optJSONArray("apps") ?: return Estado.Ilegible
        val apps = ArrayList<Remoto>()
        for (i in 0 until lista.length()) {
            val o = lista.optJSONObject(i) ?: continue
            val remoto = leerRemoto(o) ?: continue
            if (!remoto.completo) continue
            apps.add(remoto)
        }
        val lanzador = raiz.optJSONObject("lanzador")?.let { leerRemoto(it) }?.takeIf { it.completo }
        if (apps.isEmpty() && lanzador == null) return Estado.Ilegible
        return Estado.Ok(apps, lanzador, momento, deCopia, fecha(raiz.optString("actualizado")))
    }

    /** Convierte la fecha del manifiesto (2026-12-31T15:43:45Z) en milisegundos. */
    internal fun fecha(texto: String): Long {
        if (texto.isEmpty()) return 0L
        return try {
            val formato = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US)
            formato.timeZone = java.util.TimeZone.getTimeZone("UTC")
            formato.parse(texto)?.time ?: 0L
        } catch (e: Exception) {
            0L
        }
    }

    private fun leerRemoto(o: JSONObject): Remoto? {
        val paquete = o.optString("paquete").trim()
        val version = o.optString("version").trim()
        if (paquete.isEmpty() || version.isEmpty()) return null
        return Remoto(
            id = o.optString("id").trim().ifEmpty { paquete },
            paquete = paquete,
            version = version,
            versionCode = o.optLong("versionCode", 0L),
            url = o.optString("url").trim(),
            sha256 = o.optString("sha256").trim().lowercase()
        )
    }

    /**
     * Las apps del manifiesto que estan instaladas y van por detras de lo publicado.
     *
     * Una app que no esta instalada no entra aqui: para esa esta la seccion de descarga.
     */
    fun atrasadas(context: Context, estado: Estado): List<Atrasada> {
        if (estado !is Estado.Ok) return emptyList()
        val pm = context.packageManager
        return estado.apps.mapNotNull { remoto ->
            val instalada = versionInstalada(pm, remoto.paquete) ?: return@mapNotNull null
            if (remoto.versionCode > instalada) Atrasada(remoto, instalada) else null
        }
    }

    /** El versionCode que tiene instalado ese paquete, o null si no esta instalado. */
    fun versionInstalada(pm: PackageManager, paquete: String): Long? {
        if (paquete.isEmpty()) return null
        return try {
            val info = pm.getPackageInfo(paquete, 0)
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                info.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                info.versionCode.toLong()
            }
        } catch (e: PackageManager.NameNotFoundException) {
            null
        }
    }

    /** Si el lanzador publicado es mas nuevo que el que esta corriendo. */
    fun lanzadorAtrasado(context: Context, estado: Estado): Remoto? {
        if (estado !is Estado.Ok) return null
        val remoto = estado.lanzador ?: return null
        val instalada = versionInstalada(context.packageManager, context.packageName) ?: return null
        return if (remoto.versionCode > instalada) remoto else null
    }

    private fun guardar(context: Context, texto: String) {
        context.getSharedPreferences(CACHE, Context.MODE_PRIVATE).edit()
            .putString("texto", texto)
            .putLong("momento", System.currentTimeMillis())
            .apply()
    }

    private fun leerCopia(context: Context): Pair<String, Long>? {
        val prefs = context.getSharedPreferences(CACHE, Context.MODE_PRIVATE)
        val texto = prefs.getString("texto", null) ?: return null
        val momento = prefs.getLong("momento", 0L)
        if (momento <= 0L) return null
        return texto to momento
    }
}
