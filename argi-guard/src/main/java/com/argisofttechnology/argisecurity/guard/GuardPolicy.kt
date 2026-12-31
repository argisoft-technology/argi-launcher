package com.argisofttechnology.argisecurity.guard

/**
 * Que hace una app satelite cuando Argi Launcher no responde.
 *
 * El lanzador es el unico que lleva la cuenta, asi que si no contesta la satelite no puede saber
 * nada. Bloquear a la primera seria castigar al cliente por un fallo ajeno (el lanzador cerrado a
 * la fuerza, el telefono muy cargado, el sistema que mato el proceso). Y no bloquear nunca seria
 * regalar la suite: bastaria cerrar el lanzador para seguir usando la app.
 *
 * El termino medio: se aguanta un rato, y solo si lo ultimo que dijo el lanzador fue que habia
 * derecho. Si alguna vez dijo que no, la satelite se queda bloqueada aunque despues no conteste.
 * El margen se gasta, no se renueva: el reloj corre desde la ultima respuesta buena, y cuando la
 * prueba se agota dentro de ese margen, tambien se bloquea.
 *
 * Esta pieza es aparte y sin Android a proposito: asi se puede probar sin telefono.
 */
internal object GuardPolicy {

    /** Margen maximo sin poder preguntar al lanzador. */
    const val GRACE_MS: Long = 60L * 60L * 1000L

    /** Reintentos antes de bloquear cuando la satelite no tiene nada guardado todavia. */
    const val REINTENTOS_PRIMER_ARRANQUE: Int = 2

    enum class Verdict { ALLOWED, BLOCKED }

    /** Lo ultimo que respondio el lanzador, con la hora a la que lo dijo. */
    data class Cache(val status: Int, val remainingMs: Long, val atMs: Long)

    /**
     * Una satelite recien instalada no tiene nada guardado. Si el lanzador no contesta en ese
     * primer momento (proceso recien matado, telefono cargado, el propio lanzador actualizandose),
     * no es un bloqueo: es un lanzador que todavia no esta. Se reintenta un par de veces antes de
     * enseñar la pantalla de bloqueo, para que nadie piense que la app esta rota el primer dia.
     *
     * Solo vale cuando NO hay nada guardado. Si ya hay cache, manda [onUnreachable], que es mas
     * estricto y no reintenta.
     */
    fun reintentarAntesDeBloquear(hayCache: Boolean, inalcanzable: Boolean, intentos: Int): Boolean =
        inalcanzable && !hayCache && intentos < REINTENTOS_PRIMER_ARRANQUE

    fun onUnreachable(cache: Cache?, nowMs: Long): Verdict {
        if (cache == null) return Verdict.BLOCKED
        val conDerecho = cache.status == ArgiSuiteGuard.STATUS_TRIAL ||
            cache.status == ArgiSuiteGuard.STATUS_ACTIVE
        if (!conDerecho) return Verdict.BLOCKED
        val edad = nowMs - cache.atMs
        if (edad < 0L || edad > GRACE_MS) return Verdict.BLOCKED
        if (cache.status == ArgiSuiteGuard.STATUS_TRIAL && remaining(cache, nowMs) <= 0L) {
            return Verdict.BLOCKED
        }
        return Verdict.ALLOWED
    }

    /** Lo que le queda a la prueba segun lo ultimo que dijo el lanzador. */
    fun remaining(cache: Cache, nowMs: Long): Long {
        if (cache.status != ArgiSuiteGuard.STATUS_TRIAL) return 0L
        val edad = (nowMs - cache.atMs).coerceAtLeast(0L)
        return (cache.remainingMs - edad).coerceAtLeast(0L)
    }
}
