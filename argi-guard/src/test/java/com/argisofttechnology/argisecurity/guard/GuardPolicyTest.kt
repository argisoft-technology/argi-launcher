package com.argisofttechnology.argisecurity.guard

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Las reglas de cuando una satelite aguanta sin el lanzador y cuando bloquea. Sin Android: es la
 * pieza que decide, y por eso se puede probar aqui entera.
 */
class GuardPolicyTest {

    private val ahora = 1_800_000_000_000L

    @Test
    fun sin_nada_guardado_bloquea() {
        assertEquals(GuardPolicy.Verdict.BLOCKED, GuardPolicy.onUnreachable(null, ahora))
    }

    @Test
    fun si_lo_ultimo_fue_prueba_y_hace_poco_deja_pasar() {
        val cache = GuardPolicy.Cache(ArgiSuiteGuard.STATUS_TRIAL, 10 * 60_000L, ahora - 60_000L)
        assertEquals(GuardPolicy.Verdict.ALLOWED, GuardPolicy.onUnreachable(cache, ahora))
    }

    @Test
    fun si_lo_ultimo_fue_activa_deja_pasar() {
        val cache = GuardPolicy.Cache(ArgiSuiteGuard.STATUS_ACTIVE, 0L, ahora - 60_000L)
        assertEquals(GuardPolicy.Verdict.ALLOWED, GuardPolicy.onUnreachable(cache, ahora))
    }

    @Test
    fun si_ya_habia_vencido_un_cierre_forzado_no_sirve_de_nada() {
        val bloqueados = listOf(
            ArgiSuiteGuard.STATUS_EXPIRED,
            ArgiSuiteGuard.STATUS_NO_CODE,
            ArgiSuiteGuard.STATUS_TAMPERED
        )
        for (status in bloqueados) {
            val cache = GuardPolicy.Cache(status, 0L, ahora - 1_000L)
            assertEquals("estado $status", GuardPolicy.Verdict.BLOCKED,
                GuardPolicy.onUnreachable(cache, ahora))
        }
    }

    @Test
    fun el_margen_se_gasta_y_no_se_renueva() {
        val justo = GuardPolicy.Cache(ArgiSuiteGuard.STATUS_ACTIVE, 0L, ahora - GuardPolicy.GRACE_MS)
        assertEquals(GuardPolicy.Verdict.ALLOWED, GuardPolicy.onUnreachable(justo, ahora))
        val pasado = GuardPolicy.Cache(ArgiSuiteGuard.STATUS_ACTIVE, 0L,
            ahora - GuardPolicy.GRACE_MS - 1)
        assertEquals(GuardPolicy.Verdict.BLOCKED, GuardPolicy.onUnreachable(pasado, ahora))
    }

    @Test
    fun la_prueba_que_se_agota_dentro_del_margen_bloquea() {
        val cache = GuardPolicy.Cache(ArgiSuiteGuard.STATUS_TRIAL, 5 * 60_000L, ahora - 6 * 60_000L)
        assertEquals(GuardPolicy.Verdict.BLOCKED, GuardPolicy.onUnreachable(cache, ahora))
    }

    @Test
    fun un_reloj_que_retrocede_no_da_margen() {
        val cache = GuardPolicy.Cache(ArgiSuiteGuard.STATUS_ACTIVE, 0L, ahora + 60_000L)
        assertEquals(GuardPolicy.Verdict.BLOCKED, GuardPolicy.onUnreachable(cache, ahora))
    }

    @Test
    fun lo_que_queda_de_prueba_descuenta_el_tiempo_sin_lanzador() {
        val cache = GuardPolicy.Cache(ArgiSuiteGuard.STATUS_TRIAL, 10 * 60_000L, ahora - 2 * 60_000L)
        assertEquals(8 * 60_000L, GuardPolicy.remaining(cache, ahora))
    }

    @Test
    fun con_licencia_activa_no_hay_cuenta_que_descontar() {
        val cache = GuardPolicy.Cache(ArgiSuiteGuard.STATUS_ACTIVE, 0L, ahora - 2 * 60_000L)
        assertEquals(0L, GuardPolicy.remaining(cache, ahora))
    }

    // --- primer arranque de una satelite recien instalada ---

    @Test
    fun sinNadaGuardadoSeReintentaAntesDeBloquear() {
        assertEquals(true, GuardPolicy.reintentarAntesDeBloquear(false, true, 0))
        assertEquals(true, GuardPolicy.reintentarAntesDeBloquear(false, true, 1))
    }

    @Test
    fun losReintentosSeAcaban() {
        assertEquals(false, GuardPolicy.reintentarAntesDeBloquear(false, true, 2))
        assertEquals(false, GuardPolicy.reintentarAntesDeBloquear(false, true, 5))
    }

    @Test
    fun conAlgoGuardadoNoSeReintenta() {
        // Ya hay cache: manda la regla de la hora, que es mas estricta.
        assertEquals(false, GuardPolicy.reintentarAntesDeBloquear(true, true, 0))
    }

    @Test
    fun siElProblemaNoEsQueNoContestaNoSeReintenta() {
        assertEquals(false, GuardPolicy.reintentarAntesDeBloquear(false, false, 0))
    }
}
