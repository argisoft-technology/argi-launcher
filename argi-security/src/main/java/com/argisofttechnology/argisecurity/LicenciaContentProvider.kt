package com.argisofttechnology.argisecurity

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import java.security.SecureRandom

/**
 * La puerta por la que las apps satelite preguntan si la suite esta activa.
 *
 * No entrega nada a cualquiera: el proveedor esta protegido con un permiso de nivel signature, de
 * modo que solo lo alcanzan apps firmadas con el mismo certificado. Ademas se comprueba la huella
 * del que llama, y la respuesta va firmada con HMAC sobre el nonce que manda la app satelite, para
 * que no se pueda reutilizar una respuesta vieja ni inventarla.
 *
 * ESTE CONTRATO LO LEEN TAMBIEN LAS VERSIONES ANTIGUAS DE LAS APPS DE LA SUITE, Y NO SE PUEDEN
 * ACTUALIZAR TODAS A LA VEZ. Por eso:
 *
 * - ANADIR CLAVES NUEVAS AL BUNDLE: si. Una app vieja las ignora y sigue funcionando. Asi se
 *   anadio lo que necesitaba Argi Alarm.
 * - ANADIR O CAMBIAR VALORES DE ESTADO: no. Una app con un guardian anterior que reciba un numero
 *   de estado que no conoce lo lee como copia no verificada y se bloquea sola, en el telefono del
 *   cliente y no en el de uno. Solo se puede hacer publicando todas las apps a la vez, y avisando.
 *
 * Lo mismo vale para el estado que devuelve LicenseManager.status: sus numeros son parte de este
 * contrato.
 */
class LicenciaContentProvider : ContentProvider() {

    companion object {
        const val AUTORIDAD = "com.argisofttechnology.argilauncher.license"
        const val METODO_ESTADO = "estado"

        const val CLAVE_NONCE = "nonce"
        const val CLAVE_PAQUETE = "paquete"
        const val CLAVE_VERSION = "version"
        const val CLAVE_ESTADO = "estado"
        const val CLAVE_RESTANTE = "restanteMs"
        const val CLAVE_HMAC = "hmac"
        const val CLAVE_PRUEBA_MINUTOS = "pruebaMinutos"
        const val VERSION_PROTOCOLO = 1

        private const val NONCE_MINIMO = 16
        private const val NONCE_MAXIMO = 64
    }

    override fun onCreate(): Boolean = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        val contexto = context ?: throw IllegalStateException("Sin contexto")
        if (method != METODO_ESTADO) {
            throw IllegalArgumentException("Metodo desconocido: $method")
        }
        val paquete = callerPackage(extras)
        if (!mismoCertificado(contexto, paquete)) {
            throw SecurityException("Esta app no pertenece a Argi App Suite.")
        }
        val nonce = extras?.getByteArray(CLAVE_NONCE)
        if (nonce == null || nonce.size < NONCE_MINIMO || nonce.size > NONCE_MAXIMO) {
            throw IllegalArgumentException("Falta el nonce de la consulta.")
        }

        val estado = LicenseManager.status(contexto)
        val codigoEstado = when (estado.state) {
            LicenseManager.State.ACTIVE -> LicenseManager.STATUS_ACTIVE
            LicenseManager.State.TRIAL -> LicenseManager.STATUS_TRIAL
            LicenseManager.State.GRACE -> LicenseManager.STATUS_GRACE
            LicenseManager.State.NO_CODE -> LicenseManager.STATUS_NO_CODE
            LicenseManager.State.EXPIRED -> LicenseManager.STATUS_EXPIRED
            LicenseManager.State.TAMPERED -> LicenseManager.STATUS_TAMPERED
            LicenseManager.State.SIGNATURE_MISMATCH -> LicenseManager.STATUS_TAMPERED
            LicenseManager.State.NOT_CONFIGURED -> LicenseManager.STATUS_NOT_CONFIGURED
            LicenseManager.State.UNAVAILABLE -> LicenseManager.STATUS_TAMPERED
        }
        val restante = if (estado.state == LicenseManager.State.TRIAL ||
            estado.state == LicenseManager.State.GRACE) estado.remainingMs else 0L
        val prueba = LicenseManager.guardProof(contexto, nonce, paquete, codigoEstado, restante)

        return Bundle().apply {
            putInt(CLAVE_VERSION, VERSION_PROTOCOLO)
            putInt(CLAVE_ESTADO, codigoEstado)
            putLong(CLAVE_RESTANTE, restante)
            putByteArray(CLAVE_HMAC, prueba)
            putInt(CLAVE_PRUEBA_MINUTOS, estado.trialMinutes)
        }
    }

    /** El paquete de quien llama, segun el sistema. Si el sistema no lo dice, el que declaro. */
    private fun callerPackage(extras: Bundle?): String {
        val delSistema = callingPackage
        if (!delSistema.isNullOrEmpty()) return delSistema
        val declarado = extras?.getString(CLAVE_PAQUETE)
        return declarado.orEmpty()
    }

    private fun mismoCertificado(contexto: Context, paquete: String): Boolean {
        if (paquete.isEmpty()) return false
        val suya = SignatureCheck.certificateSha256(contexto, paquete) ?: return false
        val nuestra = SignatureCheck.certificateSha256(contexto, contexto.packageName) ?: return false
        return suya == nuestra
    }

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?,
                       selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? =
        throw UnsupportedOperationException("Este proveedor solo responde consultas de licencia.")

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException("Este proveedor solo responde consultas de licencia.")

    override fun update(uri: Uri, values: ContentValues?, selection: String?,
                        selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException("Este proveedor solo responde consultas de licencia.")
}
