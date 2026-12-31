package com.argisofttechnology.argisecurity

import android.content.Context
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.os.Build
import java.security.MessageDigest

/**
 * Comprueba que la app instalada esta firmada con el certificado de Argi Soft Technology.
 *
 * Hay dos caminos a proposito: desde Android 9 (API 28) el sistema entrega las firmas con
 * GET_SIGNING_CERTIFICATES y por debajo solo con GET_SIGNATURES. Si se programa uno solo, en los
 * telefonos del otro lado la comprobacion falla siempre.
 */
object SignatureCheck {

    enum class Result {
        /** Coincide con la huella configurada. */
        MATCH,

        /** No coincide: la app fue reempaquetada o firmada con otra clave. */
        MISMATCH,

        /** La compilacion todavia no tiene huella configurada. No protege, pero no bloquea. */
        NOT_CONFIGURED,

        /** El sistema no entrega la firma de esta app. Se trata como no concluyente. */
        UNKNOWN
    }

    /**
     * Huella que se acepta en esta compilacion. En una compilacion de depuracion se puede tener
     * una huella aparte, para seguir probando en el telefono despues de configurar la de release.
     * En release esa segunda huella se ignora por completo.
     */
    fun configuredFingerprint(): String {
        val raw = if (BuildConfig.DEBUG) {
            BuildConfig.ARGI_SIGNATURE_SHA256_DEBUG.ifBlank { BuildConfig.ARGI_SIGNATURE_SHA256 }
        } else {
            BuildConfig.ARGI_SIGNATURE_SHA256
        }
        val clean = raw.uppercase().replace(":", "").replace(" ", "")
        val hex = clean.length == 64 && clean.all { it in '0'..'9' || it in 'A'..'F' }
        return if (hex) clean else ""
    }

    fun check(context: Context): Result =
        evaluate(configuredFingerprint(), certificateSha256(context, context.packageName))

    /**
     * La decision, separada de donde salen los datos, para poder probarla entera sin telefono.
     */
    fun evaluate(expected: String, actual: String?): Result {
        if (expected.isEmpty()) return Result.NOT_CONFIGURED
        if (actual.isNullOrEmpty()) return Result.UNKNOWN
        return if (actual.equals(expected, ignoreCase = true)) Result.MATCH else Result.MISMATCH
    }

    /** Huella SHA-256 del certificado con el que esta firmado un paquete, en mayusculas. */
    fun certificateSha256(context: Context, packageName: String): String? {
        val signatures: Array<Signature> = try {
            if (Build.VERSION.SDK_INT >= 28) {
                val info = context.packageManager.getPackageInfo(
                    packageName,
                    PackageManager.GET_SIGNING_CERTIFICATES
                )
                val signing = info.signingInfo ?: return null
                if (signing.hasMultipleSigners()) {
                    signing.apkContentsSigners
                } else {
                    signing.signingCertificateHistory
                }
            } else {
                @Suppress("DEPRECATION")
                val info = context.packageManager.getPackageInfo(
                    packageName,
                    PackageManager.GET_SIGNATURES
                )
                @Suppress("DEPRECATION")
                info.signatures
            }
        } catch (e: PackageManager.NameNotFoundException) {
            return null
        } ?: return null

        val signature = signatures.firstOrNull() ?: return null
        return sha256Hex(signature.toByteArray())
    }

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        val out = StringBuilder(64)
        for (byte in digest) {
            val value = byte.toInt() and 0xFF
            out.append("0123456789ABCDEF"[value shr 4])
            out.append("0123456789ABCDEF"[value and 0x0F])
        }
        return out.toString()
    }
}
