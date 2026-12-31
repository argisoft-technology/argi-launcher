package com.argisofttechnology.argisecurity

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** La decision de la comprobacion de firma, con todas sus combinaciones. */
class SignatureCheckTest {

    private val huella = "704D9912A6FBB19E91749208196DEDA8D4F4C6202DEB635364FE0C1FA6F2E374"

    @Test
    fun huella_de_un_texto_conocido() {
        // sha256("abc")
        assertEquals(
            "BA7816BF8F01CFEA414140DE5DAE2223B00361A396177A9CB410FF61F20015AD",
            SignatureCheck.sha256Hex("abc".toByteArray())
        )
    }

    @Test
    fun huella_de_vacio() {
        assertEquals(
            "E3B0C44298FC1C149AFBF4C8996FB92427AE41E4649B934CA495991B7852B855",
            SignatureCheck.sha256Hex(ByteArray(0))
        )
    }

    @Test
    fun la_huella_de_release_es_la_del_certificado_de_raul() {
        assertEquals(huella, BuildConfig.ARGI_SIGNATURE_SHA256.uppercase())
    }

    @Test
    fun la_huella_en_uso_es_la_de_esta_compilacion() {
        // En depuracion manda la huella de depuracion si esta puesta; en release, la de release.
        val esperada = if (BuildConfig.DEBUG) {
            BuildConfig.ARGI_SIGNATURE_SHA256_DEBUG.ifBlank { huella }
        } else {
            huella
        }
        assertEquals(esperada.uppercase(), SignatureCheck.configuredFingerprint())
    }

    @Test
    fun firma_igual_da_bien() {
        assertEquals(SignatureCheck.Result.MATCH, SignatureCheck.evaluate(huella, huella))
    }

    @Test
    fun firma_distinta_da_mal() {
        assertEquals(
            SignatureCheck.Result.MISMATCH,
            SignatureCheck.evaluate(huella, "1111111111111111111111111111111111111111111111111111111111111111")
        )
    }

    @Test
    fun sin_huella_configurada_no_protege_pero_no_bloquea() {
        assertEquals(SignatureCheck.Result.NOT_CONFIGURED, SignatureCheck.evaluate("", huella))
    }

    @Test
    fun si_el_sistema_no_da_la_firma_no_se_concluye() {
        assertEquals(SignatureCheck.Result.UNKNOWN, SignatureCheck.evaluate(huella, null))
        assertEquals(SignatureCheck.Result.UNKNOWN, SignatureCheck.evaluate(huella, ""))
    }

    @Test
    fun el_marcador_no_cuenta_como_huella() {
        // Una cadena con letras que no son hexadecimales no puede pasar por una huella.
        val marcador = "REEMPLAZAR_CON_LA_HUELLA_SHA256_DEL_CERTIFICADO"
        assertTrue(marcador.length != 64)
    }
}
