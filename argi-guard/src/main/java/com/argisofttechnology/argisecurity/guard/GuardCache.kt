package com.argisofttechnology.argisecurity.guard

import android.content.Context

/**
 * Guarda en la propia satelite lo ultimo que respondio Argi Launcher.
 *
 * Vive en los datos de la satelite, no en los del lanzador, y por eso sirve justo para lo que hace
 * falta: saber que decia el lanzador cuando ahora no contesta. No guarda nada de la licencia ni
 * decide nada; solo recuerda.
 */
internal object GuardCache {

    private const val FICHERO = "argi_guard_estado"
    private const val CLAVE_ESTADO = "estado"
    private const val CLAVE_RESTANTE = "restante"
    private const val CLAVE_HORA = "hora"

    fun save(context: Context, status: Int, remainingMs: Long, atMs: Long) {
        runCatching {
            context.applicationContext
                .getSharedPreferences(FICHERO, Context.MODE_PRIVATE)
                .edit()
                .putInt(CLAVE_ESTADO, status)
                .putLong(CLAVE_RESTANTE, remainingMs)
                .putLong(CLAVE_HORA, atMs)
                .apply()
        }
    }

    fun load(context: Context): GuardPolicy.Cache? = runCatching {
        val prefs = context.applicationContext.getSharedPreferences(FICHERO, Context.MODE_PRIVATE)
        if (!prefs.contains(CLAVE_ESTADO)) return null
        GuardPolicy.Cache(
            status = prefs.getInt(CLAVE_ESTADO, -1),
            remainingMs = prefs.getLong(CLAVE_RESTANTE, 0L),
            atMs = prefs.getLong(CLAVE_HORA, 0L)
        )
    }.getOrNull()
}
