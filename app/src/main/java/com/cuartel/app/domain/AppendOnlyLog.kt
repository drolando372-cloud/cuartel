package com.cuartel.app.domain

import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.charset.StandardCharsets

/**
 * Registro local append-only. No descarta líneas antiguas por un límite arbitrario.
 * Las escrituras se sincronizan a disco y admiten una clave idempotente al final de línea.
 */
class AppendOnlyLog(private val file: File) {
    private var identitiesLoaded = false
    private val identities = mutableSetOf<String>()

    fun read(): String = synchronized(LOCK) {
        if (!file.isFile) return@synchronized ""
        runCatching { file.readText(StandardCharsets.UTF_8) }.getOrDefault("")
    }

    fun append(line: String) = synchronized(LOCK) {
        require(line.isNotBlank() && '\n' !in line && '\r' !in line) {
            "Cada evento debe ocupar una sola línea no vacía"
        }
        appendBytes(line)
        if (identitiesLoaded && '|' in line) identities.add(line.substringAfterLast('|'))
    }

    /** identity debe ser el último campo separado por | en cada registro. */
    fun appendUnique(line: String, identity: String): Boolean = synchronized(LOCK) {
        require(identity.isNotBlank())
        require(line.isNotBlank() && '\n' !in line && '\r' !in line)
        ensureIdentityIndex()
        if (identity in identities) return@synchronized false
        appendBytes(line)
        identities.add(identity)
        true
    }

    private fun ensureIdentityIndex() {
        if (identitiesLoaded) return
        identities.clear()
        if (file.isFile) {
            file.useLines(StandardCharsets.UTF_8) { lines ->
                lines.forEach { row ->
                    val identity = row.substringAfterLast('|', missingDelimiterValue = "")
                    if (identity.isNotBlank()) identities.add(identity)
                }
            }
        }
        identitiesLoaded = true
    }

    /** Conserva separadas las filas antiguas aunque la preferencia migrada no acabara en salto. */
    private fun appendBytes(line: String) {
        file.parentFile?.mkdirs()
        FileOutputStream(file, true).use { output ->
            if (file.length() > 0L) {
                val lastByte = RandomAccessFile(file, "r").use { input ->
                    input.seek(input.length() - 1L)
                    input.read()
                }
                if (lastByte != '\n'.code) output.write('\n'.code)
            }
            output.write((line + "\n").toByteArray(StandardCharsets.UTF_8))
            output.fd.sync()
        }
    }

    fun replace(content: String) = synchronized(LOCK) {
        require('\u0000' !in content)
        file.parentFile?.mkdirs()
        val temp = File(file.parentFile, file.name + ".tmp")
        FileOutputStream(temp, false).use { output ->
            output.write(content.toByteArray(StandardCharsets.UTF_8))
            output.fd.sync()
        }
        if (file.exists() && !file.delete()) {
            temp.delete()
            error("No se pudo reemplazar el registro local")
        }
        if (!temp.renameTo(file)) {
            temp.copyTo(file, overwrite = true)
            temp.delete()
        }
        identities.clear()
        identitiesLoaded = false
    }

    fun clear() = synchronized(LOCK) {
        if (file.exists() && !file.delete()) error("No se pudo limpiar el registro local")
        File(file.parentFile, file.name + ".tmp").delete()
        identities.clear()
        identitiesLoaded = false
    }

    fun exists(): Boolean = synchronized(LOCK) { file.isFile }

    companion object {
        private val LOCK = Any()
    }
}
