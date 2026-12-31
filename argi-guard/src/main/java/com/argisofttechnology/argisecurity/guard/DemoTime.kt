package com.argisofttechnology.argisecurity.guard

/**
 * Convierte lo que queda de prueba en la unidad con la que se dice en voz alta.
 *
 * Va aparte y sin Android a proposito: asi se puede probar sin telefono que "quedan 3 dias" no se
 * convierte en "quedan 0 dias" ni en "quedan 72 horas".
 */
internal object DemoTime {

    enum class Unit { DAYS, HOURS, MINUTES }

    data class Parts(val unit: Unit, val value: Long)

    fun parts(remainingMs: Long): Parts {
        val minutos = (remainingMs / 60_000L).coerceAtLeast(0L)
        return when {
            minutos >= 1_440L -> Parts(Unit.DAYS, minutos / 1_440L)
            minutos >= 60L -> Parts(Unit.HOURS, minutos / 60L)
            else -> Parts(Unit.MINUTES, minutos)
        }
    }
}
