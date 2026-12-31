package com.argisofttechnology.argisecurity

/**
 * Puente con libargi_security.so. Todo lo que decide esta del otro lado, en C++: el codigo de
 * solicitud, el registro de la prueba, la verificacion de la clave de activacion y la prueba HMAC
 * para las apps satelite. Aqui solo hay declaraciones.
 */
internal object NativeCore {

    /**
     * Si la libreria no se puede cargar (una arquitectura que no esta en el APK, un archivo que
     * falta), la app no se cae: se queda sin poder comprobar nada y lo dice. Es preferible a
     * arrancar sin proteccion y sin avisar.
     */
    var available: Boolean = true
        private set

    init {
        available = try {
            System.loadLibrary("argi_security")
            true
        } catch (t: Throwable) {
            false
        }
    }

    external fun nativeInit(androidId: String, signatureSha256: String)

    external fun nativeRequestCode(androidId: String): String

    external fun nativeConfigured(): Boolean

    external fun nativeStartTrial(wallMs: Long, elapsedMs: Long): ByteArray

    /** [estado, milisegundos concedidos] de un codigo de prueba pegado por el usuario. */
    external fun nativeVerifyTrialCode(code: String, deviceCode: String, wallMs: Long): LongArray

    /** Abre la prueba desplazada para que lo que quede sea la ventana concedida por el codigo. */
    external fun nativeStartTrialWindow(
        firstWallMs: Long,
        nowWallMs: Long,
        elapsedMs: Long
    ): ByteArray

    /** Devuelve el registro actualizado, o vacio si el registro guardado no es autentico. */
    external fun nativeStepTrial(record: ByteArray, wallMs: Long, elapsedMs: Long): ByteArray

    /** [estado, milisegundos que quedan, banderas]. */
    external fun nativeTrialInfo(record: ByteArray): LongArray

    /** Devuelve el registro sellado de la licencia, o vacio si la clave no vale. */
    external fun nativeActivate(code: String, deviceCode: String, wallMs: Long): ByteArray

    external fun nativeActivateError(code: String, deviceCode: String, wallMs: Long): Int

    /** [estado, fecha de caducidad en milisegundos; 0 = perpetua]. */
    external fun nativeLicenseInfo(record: ByteArray, deviceCode: String, wallMs: Long): LongArray

    external fun nativeGuardProof(
        nonce: ByteArray,
        callerPackage: String,
        status: Int,
        remainingMs: Long
    ): ByteArray
}
