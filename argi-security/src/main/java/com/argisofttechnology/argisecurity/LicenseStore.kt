package com.argisofttechnology.argisecurity

import android.content.Context
import java.io.File

/**
 * Guarda los dos registros: el de la prueba y el de la licencia. Son bloques ya cifrados y
 * autenticados por el nucleo nativo; aqui no se interpreta nada.
 *
 * Se escriben dos copias, en el almacenamiento privado normal y en el que no se respalda, para
 * que un respaldo viejo restaurado no devuelva la prueba al principio.
 */
internal object LicenseStore {

    private const val TRIAL = "prueba.bin"
    private const val LICENSE = "licencia.bin"

    /**
     * El margen de los primeros minutos, aparte de la prueba. Son dos cosas distintas: el margen
     * corre solo y no lo concede nadie; la prueba la concede un codigo firmado.
     */
    private const val GRACE = "margen.bin"

    private fun dirs(context: Context): List<File> = listOf(
        File(context.filesDir, "argi"),
        File(context.noBackupFilesDir, "argi")
    )

    private fun read(context: Context, name: String): ByteArray? {
        for (dir in dirs(context)) {
            val file = File(dir, name)
            if (file.exists()) {
                val bytes = runCatching { file.readBytes() }.getOrNull()
                if (bytes != null && bytes.isNotEmpty()) return bytes
            }
        }
        return null
    }

    private fun write(context: Context, name: String, bytes: ByteArray) {
        for (dir in dirs(context)) {
            runCatching {
                dir.mkdirs()
                val target = File(dir, name)
                val temp = File(dir, "$name.tmp")
                temp.writeBytes(bytes)
                if (!temp.renameTo(target)) {
                    target.writeBytes(bytes)
                    temp.delete()
                }
            }
        }
    }

    fun readTrial(context: Context): ByteArray? = read(context, TRIAL)

    fun writeTrial(context: Context, bytes: ByteArray) = write(context, TRIAL, bytes)

    fun readGrace(context: Context): ByteArray? = read(context, GRACE)

    fun writeGrace(context: Context, bytes: ByteArray) = write(context, GRACE, bytes)

    fun hasGrace(context: Context): Boolean = readGrace(context) != null

    fun readLicense(context: Context): ByteArray? = read(context, LICENSE)

    fun writeLicense(context: Context, bytes: ByteArray) = write(context, LICENSE, bytes)

    fun hasLicense(context: Context): Boolean = readLicense(context) != null
}
