package com.argisofttechnology.argilauncher

import android.content.Context
import com.argisofttechnology.argisecurity.LicenseManager

/** Convierte el estado de la licencia en algo que se pueda leer en voz alta. */
object LicenseText {

    fun summary(context: Context, status: LicenseManager.Status): String = when (status.state) {
        LicenseManager.State.ACTIVE -> active(context, status)
        LicenseManager.State.TRIAL -> remaining(context, status.remainingMs)
        LicenseManager.State.GRACE ->
            context.getString(R.string.license_grace, margen(context, status.remainingMs))
        LicenseManager.State.NO_CODE -> context.getString(R.string.license_no_code)
        LicenseManager.State.EXPIRED -> context.getString(R.string.license_expired)
        LicenseManager.State.TAMPERED -> context.getString(R.string.license_tampered)
        LicenseManager.State.SIGNATURE_MISMATCH -> context.getString(R.string.license_signature_bad)
        LicenseManager.State.NOT_CONFIGURED -> context.getString(R.string.license_not_configured)
        LicenseManager.State.UNAVAILABLE -> context.getString(R.string.license_unavailable)
    }

    private fun active(context: Context, status: LicenseManager.Status): String {
        if (status.expiresWallMs <= 0L) return context.getString(R.string.license_active)
        val days = ((status.expiresWallMs - System.currentTimeMillis()) / 86_400_000L).coerceAtLeast(0)
        return context.getString(R.string.license_active_until, days)
    }

    /** Cuanto queda de prueba, con la unidad mas comoda de oir. */
    fun remaining(context: Context, remainingMs: Long): String {
        val totalMinutes = (remainingMs / 60_000L).coerceAtLeast(0)
        val hours = totalMinutes / 60
        val days = hours / 24
        return when {
            days >= 1 -> context.getString(
                R.string.license_remaining_days,
                days.toInt(),
                (hours % 24).toInt()
            )
            hours >= 1 -> context.getString(
                R.string.license_remaining_hours,
                hours.toInt(),
                (totalMinutes % 60).toInt()
            )
            totalMinutes >= 1 -> context.resources.getQuantityString(
                R.plurals.license_remaining_minutes,
                totalMinutes.toInt(),
                totalMinutes.toInt()
            )
            else -> {
                val seconds = (remainingMs / 1000L).coerceAtLeast(0)
                context.resources.getQuantityString(
                    R.plurals.license_remaining_seconds,
                    seconds.toInt(),
                    seconds.toInt()
                )
            }
        }
    }

    /**
     * Lo que se lee en la pantalla cuando la licencia ya esta activa, en orden: el agradecimiento y
     * la linea del telefono perdido. El boton de volver va despues.
     */
    fun activeLines(context: Context): List<String> = listOf(
        context.getString(R.string.license_thanks),
        context.getString(R.string.license_lost_phone)
    )

    /** Lo que queda de margen, en palabras: "5 minutos". Se redondea hacia arriba y nunca es cero. */
    fun margen(context: Context, remainingMs: Long): String {
        val minutos = ((remainingMs + 59_999L) / 60_000L).coerceAtLeast(1L)
        return duration(context, minutos.toInt())
    }

    /** La duracion de la prueba en palabras: "2 minutos", "48 horas". */
    fun duration(context: Context, minutes: Int): String =
        if (minutes >= 60 && minutes % 60 == 0) {
            val hours = minutes / 60
            context.resources.getQuantityString(R.plurals.license_duration_hours, hours, hours)
        } else {
            context.resources.getQuantityString(R.plurals.license_duration_minutes, minutes, minutes)
        }
}
