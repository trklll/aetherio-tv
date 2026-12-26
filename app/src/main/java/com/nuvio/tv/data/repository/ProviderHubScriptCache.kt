package com.nuvio.tv.data.repository

import android.content.Context
import com.nuvio.tv.domain.model.ScraperManifestInfo
import com.squareup.moshi.JsonAdapter
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

private const val CACHE_DIRECTORY_NAME = "provider_hub_scripts"
private const val MANIFEST_CACHE_FILE_NAME = "manifest.json"
private const val MAX_CACHED_MANIFEST_BYTES = 2 * 1024 * 1024
internal const val MAX_PROVIDER_HUB_SCRIPT_BYTES = 5 * 1024 * 1024

/** Private, version-keyed disk cache for Provider Hub metadata and downloaded scripts. */
@Singleton
class ProviderHubScriptCache internal constructor(
    private val directory: File
) {
    @Inject
    constructor(@ApplicationContext context: Context) : this(
        File(context.cacheDir, CACHE_DIRECTORY_NAME)
    )

    private val manifestAdapter: JsonAdapter<List<ScraperManifestInfo>> =
        Moshi.Builder().build().adapter(
            Types.newParameterizedType(List::class.java, ScraperManifestInfo::class.java)
        )

    @Synchronized
    fun readManifest(): List<ScraperManifestInfo>? {
        val bytes = readBytes(File(directory, MANIFEST_CACHE_FILE_NAME), MAX_CACHED_MANIFEST_BYTES)
            ?: return null
        return runCatching { manifestAdapter.fromJson(bytes.toString(Charsets.UTF_8)) }.getOrNull()
    }

    @Synchronized
    fun writeManifest(scripts: List<ScraperManifestInfo>) {
        val bytes = runCatching {
            manifestAdapter.toJson(scripts).toByteArray(Charsets.UTF_8)
        }.getOrNull() ?: return
        if (bytes.size > MAX_CACHED_MANIFEST_BYTES) return
        runCatching {
            writeCacheFile(File(directory, MANIFEST_CACHE_FILE_NAME), bytes)
            val retainedCodeFiles = scripts.map { scriptFile(it).name }.toSet()
            directory.listFiles().orEmpty()
                .filter {
                    it.name.startsWith("code-") && it.name.endsWith(".js") &&
                        it.name !in retainedCodeFiles
                }
                .forEach { it.delete() }
        }
    }

    @Synchronized
    fun readCode(script: ScraperManifestInfo): String? {
        val bytes = readBytes(scriptFile(script), MAX_PROVIDER_HUB_SCRIPT_BYTES) ?: return null
        return bytes.toString(Charsets.UTF_8).takeIf { it.isNotBlank() }
    }

    @Synchronized
    fun writeCode(script: ScraperManifestInfo, code: String) {
        if (script.id.isBlank() || code.isBlank()) return
        val bytes = code.toByteArray(Charsets.UTF_8)
        if (bytes.size > MAX_PROVIDER_HUB_SCRIPT_BYTES) return

        val target = scriptFile(script)
        runCatching {
            writeCacheFile(target, bytes)
            val currentPrefix = "code-${sha256(script.id)}-"
            directory.listFiles().orEmpty()
                .filter { it.name.startsWith(currentPrefix) && it != target }
                .forEach { it.delete() }
        }
    }

    private fun readBytes(file: File, maxBytes: Int): ByteArray? {
        if (!file.isFile || file.length() !in 1..maxBytes.toLong()) return null
        return runCatching {
            file.readBytes().takeIf { it.size in 1..maxBytes }
        }.getOrNull()
    }

    private fun scriptFile(script: ScraperManifestInfo): File {
        val providerKey = sha256(script.id)
        val revisionKey = sha256("${script.version}\u0000${script.filename}")
        return File(directory, "code-$providerKey-$revisionKey.js")
    }

    private fun writeCacheFile(target: File, bytes: ByteArray) {
        if (!directory.exists() && !directory.mkdirs()) {
            throw IOException("Could not create Provider Hub cache directory")
        }
        val temporary = File(directory, "${target.name}.${UUID.randomUUID()}.tmp")
        try {
            FileOutputStream(temporary).use { output ->
                output.write(bytes)
                output.fd.sync()
            }
            if (target.exists() && !target.delete()) {
                throw IOException("Could not replace Provider Hub cache entry")
            }
            if (!temporary.renameTo(target)) {
                throw IOException("Could not save Provider Hub cache entry")
            }
        } finally {
            temporary.delete()
        }
    }

    private fun sha256(value: String): String {
        val hex = "0123456789abcdef"
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return buildString(digest.size * 2) {
            digest.forEach { byte ->
                val value = byte.toInt() and 0xff
                append(hex[value ushr 4])
                append(hex[value and 0x0f])
            }
        }
    }
}
