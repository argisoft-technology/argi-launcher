package com.argisofttechnology.argisecurity.guard

import org.junit.Assert.assertEquals
import org.junit.Test

/** El aviso de demo dice el tiempo en la unidad que se entiende de un vistazo. */
class DemoTimeTest {

    private val minuto = 60_000L
    private val hora = 60 * minuto
    private val dia = 24 * hora

    @Test
    fun tresDiasYDosHorasSeDicenEnDias() {
        val p = DemoTime.parts(3 * dia + 2 * hora)
        assertEquals(DemoTime.Unit.DAYS, p.unit)
        assertEquals(3L, p.value)
    }

    @Test
    fun unDiaExactoSeDiceEnDias() {
        val p = DemoTime.parts(dia)
        assertEquals(DemoTime.Unit.DAYS, p.unit)
        assertEquals(1L, p.value)
    }

    @Test
    fun veintitresHorasSeDicenEnHoras() {
        val p = DemoTime.parts(23 * hora)
        assertEquals(DemoTime.Unit.HOURS, p.unit)
        assertEquals(23L, p.value)
    }

    @Test
    fun cincuentaYNueveMinutosSeDicenEnMinutos() {
        val p = DemoTime.parts(59 * minuto)
        assertEquals(DemoTime.Unit.MINUTES, p.unit)
        assertEquals(59L, p.value)
    }

    @Test
    fun noSeRedondeaHaciaArriba() {
        // 3 dias y 23 horas no son 4 dias: el aviso nunca promete mas de lo que queda.
        val p = DemoTime.parts(3 * dia + 23 * hora)
        assertEquals(DemoTime.Unit.DAYS, p.unit)
        assertEquals(3L, p.value)
    }

    @Test
    fun agotadoYNegativoDanCeroMinutos() {
        assertEquals(0L, DemoTime.parts(0L).value)
        assertEquals(DemoTime.Unit.MINUTES, DemoTime.parts(0L).unit)
        assertEquals(0L, DemoTime.parts(-5 * dia).value)
    }

    @Test
    fun menosDeUnMinutoSeDiceCeroMinutos() {
        val p = DemoTime.parts(59_000L)
        assertEquals(DemoTime.Unit.MINUTES, p.unit)
        assertEquals(0L, p.value)
    }
}
