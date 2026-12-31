package com.argisofttechnology.argilauncher

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * La cola de la actualizacion de la suite entera.
 *
 * Android pide confirmacion por cada APK, una detras de otra, y no hay forma de saltarselo. Asi
 * que se instala de una en una: se lanza la primera, el telefono se queda en el instalador, y al
 * volver a la app se mira si esa quedo instalada para pasar a la siguiente.
 *
 * La cola vive en las preferencias, no en memoria: si el telefono mata la app a mitad, o si lo
 * que se esta instalando es el propio lanzador (que se cierra al instalarse), al volver se
 * retoma donde estaba en vez de empezar de cero.
 *
 * El lanzador va siempre el ultimo.
 *
 * Este archivo no habla con el usuario: no tiene ni un texto.
 */
object SuiteUpdateQueue {

    private const val PREFS = "suite-actualizacion"

    /** Un paso de la cola. */
    data class Item(
        val id: String,
        val paquete: String,
        val version: String,
        val versionCode: Long,
        val url: String,
        val sha256: String,
        val esLanzador: Boolean
    )

    /** Lo que hay que hacer al volver del instalador. */
    enum class Paso {
        /** No hay ninguna actualizacion empezada. */
        NADA,

        /** Hay una app lanzada al instalador y hay que mirar si quedo instalada. */
        ESPERANDO,

        /** Quedan apps por instalar y ninguna esta en el instalador. */
        SIGUIENTE
    }

    /** Lo que se encontro al volver. */
    data class Revision(val paso: Paso, val item: Item?, val instalada: Boolean)

    fun hayPendiente(context: Context): Boolean = leer(context).isNotEmpty() && indice(context) < leer(context).size

    /** Deja la cola lista: las apps atrasadas primero y el lanzador al final. */
    fun empezar(context: Context, apps: List<SuiteUpdates.Remoto>, lanzador: SuiteUpdates.Remoto?) {
        val lista = JSONArray()
        apps.forEach { r ->
            lista.put(
                JSONObject()
                    .put("id", r.id)
                    .put("paquete", r.paquete)
                    .put("version", r.version)
                    .put("versionCode", r.versionCode)
                    .put("url", r.url)
                    .put("sha256", r.sha256)
                    .put("lanzador", false)
            )
        }
        lanzador?.let { r ->
            lista.put(
                JSONObject()
                    .put("id", "launcher")
                    .put("paquete", r.paquete)
                    .put("version", r.version)
                    .put("versionCode", r.versionCode)
                    .put("url", r.url)
                    .put("sha256", r.sha256)
                    .put("lanzador", true)
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("cola", lista.toString())
            .putInt("indice", 0)
            .putBoolean("lanzado", false)
            .apply()
    }

    /** El paso que toca ahora, sin tocar nada. */
    fun revisar(context: Context): Revision {
        val cola = leer(context)
        val i = indice(context)
        if (cola.isEmpty() || i >= cola.size) return Revision(Paso.NADA, null, false)
        val item = cola[i]
        if (!lanzado(context)) return Revision(Paso.SIGUIENTE, item, false)
        // Se lanzo el instalador de este item: miramos si quedo instalada la version nueva.
        val instalada = SuiteUpdates.versionInstalada(context.packageManager, item.paquete) ?: 0L
        return Revision(Paso.ESPERANDO, item, instalada >= item.versionCode)
    }

    /** Apunta que este item ya se mando al instalador. */
    fun marcarLanzado(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean("lanzado", true)
            .apply()
    }

    /** Pasa al siguiente de la cola. */
    fun avanzar(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.edit()
            .putInt("indice", prefs.getInt("indice", 0) + 1)
            .putBoolean("lanzado", false)
            .apply()
    }

    /** Se acabo: no queda nada pendiente. */
    fun terminar(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("cola", "[]")
            .putInt("indice", 0)
            .putBoolean("lanzado", false)
            .apply()
    }

    /** Cuantos van y cuantos son, para poder decirlo en voz alta. */
    fun cuenta(context: Context): Pair<Int, Int> {
        val total = leer(context).size
        return (indice(context) + 1).coerceAtMost(total) to total
    }

    private fun indice(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt("indice", 0)

    private fun lanzado(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("lanzado", false)

    private fun leer(context: Context): List<Item> {
        val texto = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("cola", null) ?: return emptyList()
        val lista = try {
            JSONArray(texto)
        } catch (e: Exception) {
            return emptyList()
        }
        val items = ArrayList<Item>()
        for (i in 0 until lista.length()) {
            val o = lista.optJSONObject(i) ?: continue
            items.add(
                Item(
                    id = o.optString("id"),
                    paquete = o.optString("paquete"),
                    version = o.optString("version"),
                    versionCode = o.optLong("versionCode", 0L),
                    url = o.optString("url"),
                    sha256 = o.optString("sha256"),
                    esLanzador = o.optBoolean("lanzador", false)
                )
            )
        }
        return items
    }
}
