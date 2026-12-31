package com.argisofttechnology.argisecurity

/**
 * Lo que se le hace a una clave antes de mirarla. El cliente la copia de WhatsApp y la pega, asi
 * que puede llegar con guiones, espacios, saltos de linea o en minusculas.
 */
object LicenseCode {

    /** Deja solo los caracteres utiles y en mayusculas. */
    fun normalize(raw: String): String {
        val out = StringBuilder(raw.length)
        for (c in raw) {
            if (c == '-' || c == ' ' || c == '\n' || c == '\r' || c == '\t') continue
            out.append(c.uppercaseChar())
        }
        return out.toString()
    }

    /** Parte la clave en bloques de cuatro para leerla o dictarla. */
    fun group(raw: String, size: Int = 4): String {
        val clean = normalize(raw)
        if (clean.isEmpty()) return ""
        val out = StringBuilder(clean.length + clean.length / size)
        var i = 0
        while (i < clean.length) {
            if (i > 0) out.append('-')
            out.append(clean, i, minOf(i + size, clean.length))
            i += size
        }
        return out.toString()
    }

    fun looksLikeLicense(raw: String): Boolean = normalize(raw).length >= 100
}
