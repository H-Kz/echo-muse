package jp.nuits.echomuse.service

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

/** Reads and replaces the standby dashboard page. Only index.html is reachable, never config.js. */
internal class DashboardHtmlStore(val dir: File) {
    val index = File(dir, "index.html")
    private val backup = File(dir, "index.html.bak")
    private val temp = File(dir, "index.html.new")
    private val _revision = MutableStateFlow(0)

    /** Increases after every successful update, so the standby screen can reload at once. */
    val revision: StateFlow<Int> = _revision.asStateFlow()

    @Synchronized
    fun get(): JSONObject {
        if (!index.isFile) return failure("dashboard html not found")
        if (index.length() > MAX_BYTES) return failure("html too large")
        val bytes = try {
            index.readBytes()
        } catch (_: IOException) {
            return failure("dashboard html not readable")
        }
        return JSONObject().put("ok", true).put(
            "payload",
            JSONObject()
                .put("html", String(bytes, Charsets.UTF_8))
                .put("sha256", sha256(bytes))
                .put("bytes", bytes.size)
                .put("modified_at_ms", index.lastModified()),
        )
    }

    /** [stillAllowed] is checked again right before the page is replaced. */
    @Synchronized
    fun update(params: JSONObject, stillAllowed: () -> Boolean = { true }): JSONObject {
        val html = params.opt("html") as? String ?: return failure("invalid html")
        val bytes = html.toByteArray(Charsets.UTF_8)
        if (bytes.size > MAX_BYTES) return failure("html too large")
        val head = html.take(HEAD_CHARS).lowercase()
        if ("<!doctype html" !in head && "<html" !in head) return failure("invalid html")
        try {
            val expected = if (params.isNull("expected_sha256")) "" else params.get("expected_sha256").toString().trim()
            if (expected.isNotEmpty()) {
                val current = if (index.isFile) sha256(index.readBytes()) else ""
                if (!expected.equals(current, ignoreCase = true)) {
                    return failure("conflict").put("payload", JSONObject().put("sha256", current))
                }
            }
            dir.mkdirs()
            FileOutputStream(temp).use {
                it.write(bytes)
                it.flush()
                it.fd.sync()
            }
            if (!stillAllowed()) return failure("unpaired")
            // The old page stays in place until the rename, so a failure never leaves it missing.
            if (index.isFile) Files.copy(index.toPath(), backup.toPath(), StandardCopyOption.REPLACE_EXISTING)
            try {
                Files.move(temp.toPath(), index.toPath(), StandardCopyOption.REPLACE_EXISTING)
            } catch (e: IOException) {
                if (!index.isFile && backup.isFile) Files.copy(backup.toPath(), index.toPath())
                throw e
            }
        } catch (_: IOException) {
            return failure("dashboard write failed")
        } finally {
            temp.delete()
        }
        _revision.value++
        return JSONObject().put("ok", true)
            .put("payload", JSONObject().put("sha256", sha256(bytes)).put("bytes", bytes.size))
    }

    private fun failure(error: String) = JSONObject().put("ok", false).put("error", error)

    private fun sha256(bytes: ByteArray) =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    companion object {
        const val MAX_BYTES = 256 * 1024
        private const val HEAD_CHARS = 1024
    }
}
