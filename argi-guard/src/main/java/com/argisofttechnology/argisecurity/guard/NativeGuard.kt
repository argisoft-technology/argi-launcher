package com.argisofttechnology.argisecurity.guard

/** Puente con libargi_guard.so: deriva la llave del dispositivo y comprueba la prueba HMAC. */
internal object NativeGuard {

    /** Si la libreria no carga, la app satelite se bloquea con explicacion, no se cae. */
    var available: Boolean = true
        private set

    init {
        available = try {
            System.loadLibrary("argi_guard")
            true
        } catch (t: Throwable) {
            false
        }
    }

    external fun nativeInit(androidId: String, signatureSha256: String)

    external fun nativeVerify(
        nonce: ByteArray,
        callerPackage: String,
        status: Int,
        remainingMs: Long,
        proof: ByteArray
    ): Boolean
}
