package com.nuvio.tv.core.sync

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonParser
import com.nuvio.tv.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

data class AetherioCloudPairingStart(
    val deviceCode: String = "",
    val userCode: String = "",
    val verificationUri: String = "",
    val expiresIn: Int = 0,
    val pollIntervalSeconds: Int = 5
)

data class AetherioCloudPairingPoll(
    val status: String = "",
    val accountId: String? = null,
    val sessionToken: String? = null,
    val pollIntervalSeconds: Int = 5,
    val device: AetherioCloudPairedDevice? = null
)

data class AetherioCloudPairedDevice(
    val id: String = "",
    val deviceName: String? = null,
    val platform: String? = null
)

internal data class AetherioCloudRecord(
    val revision: Long = 0L,
    val profileId: String = "",
    val category: String = "",
    val entityId: String = "",
    val schemaVersion: Int = 0,
    val payload: Map<String, Any?>? = null,
    val deleted: Boolean = false,
    val updatedAt: Long = 0L,
    val deviceId: String? = null
)

internal data class AetherioCloudSnapshotPage(
    val schemaVersion: Int = 0,
    val cursor: Long = 0L,
    val records: List<AetherioCloudRecord> = emptyList(),
    val hasMore: Boolean = false,
    val nextPageToken: String? = null
)

internal data class AetherioCloudChangesPage(
    val schemaVersion: Int = 0,
    val cursor: Long = 0L,
    val changes: List<AetherioCloudRecord> = emptyList(),
    val hasMore: Boolean = false
)

internal data class AetherioCloudMutation(
    val mutationId: String,
    val profileId: String,
    val category: String,
    val entityId: String,
    val baseRevision: Long,
    val deleted: Boolean,
    val payload: Map<String, Any?>?
)

internal data class AetherioCloudWriteResult(
    val schemaVersion: Int = 0,
    val applied: List<AetherioCloudWriteRevision> = emptyList(),
    val duplicates: List<AetherioCloudWriteRevision> = emptyList(),
    val conflicts: List<AetherioCloudConflict> = emptyList(),
    val idempotencyConflicts: List<Map<String, Any?>> = emptyList(),
    val cursor: Long = 0L
)

internal data class AetherioCloudWriteRevision(
    val mutationId: String = "",
    val revision: Long = 0L
)

internal data class AetherioCloudConflict(
    val mutationId: String = "",
    val current: AetherioCloudRecord? = null
)

internal class AetherioCloudHttpException(
    val statusCode: Int,
    message: String
) : IOException(message)

/** First-party Worker API client. Authorization headers and response bodies are never logged. */
@Singleton
internal class AetherioCloudSyncApi @Inject constructor() {
    private val gson: Gson = GsonBuilder().serializeNulls().create()
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val baseUrl = requireCloudSyncBaseUrl(BuildConfig.AETHERIO_API_BASE_URL)
    // Use a dedicated client so app-wide debug interceptors cannot log opaque page tokens or
    // accidentally include authorization headers in request diagnostics.
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    suspend fun startPairing(deviceName: String): AetherioCloudPairingStart = requestJson(
        path = "/api/sync/pairings",
        method = "POST",
        body = mapOf("deviceName" to deviceName, "platform" to "android_tv")
    )

    suspend fun pollPairing(deviceCode: String): AetherioCloudPairingPoll = requestJson(
        path = "/api/sync/pairings/poll",
        method = "POST",
        body = mapOf("deviceCode" to deviceCode)
    )

    suspend fun cancelPairing(deviceCode: String) {
        requestEmpty("/api/sync/pairings/cancel", "POST", body = mapOf("deviceCode" to deviceCode))
    }

    suspend fun revokeCurrentDevice(session: AetherioCloudSession) {
        requestEmpty(
            path = "/api/sync/device/revoke",
            method = "POST",
            session = session
        )
    }

    suspend fun snapshot(session: AetherioCloudSession, pageToken: String?): AetherioCloudSnapshotPage {
        val path = if (pageToken.isNullOrBlank()) {
            "/api/sync/v1/snapshot"
        } else {
            "/api/sync/v1/snapshot?page_token=${pageToken.urlEncoded()}"
        }
        return requestJson(path, "GET", session = session)
    }

    suspend fun changes(session: AetherioCloudSession, cursor: Long): AetherioCloudChangesPage =
        requestJson(
            path = "/api/sync/v1/changes?cursor=$cursor&limit=200",
            method = "GET",
            session = session
        )

    suspend fun writeChanges(
        session: AetherioCloudSession,
        mutations: List<AetherioCloudMutation>
    ): AetherioCloudWriteResult = requestJson(
        path = "/api/sync/v1/changes",
        method = "POST",
        session = session,
        body = mapOf("schemaVersion" to CLOUD_SYNC_SCHEMA_VERSION, "mutations" to mutations)
    )

    private suspend fun requestEmpty(
        path: String,
        method: String,
        session: AetherioCloudSession? = null,
        body: Any? = null
    ) {
        request(path, method, session, body)
    }

    private suspend inline fun <reified T : Any> requestJson(
        path: String,
        method: String,
        session: AetherioCloudSession? = null,
        body: Any? = null
    ): T {
        val responseBody = request(path, method, session, body)
        return runCatching { gson.fromJson(responseBody, T::class.java) }
            .getOrNull()
            ?: throw IOException("El servidor devolvió una respuesta de sincronización vacía o inválida.")
    }

    private suspend fun request(
        path: String,
        method: String,
        session: AetherioCloudSession? = null,
        body: Any? = null
    ): String = withContext(Dispatchers.IO) {
        val url = (baseUrl + path).toHttpUrlOrNull()
            ?: throw IOException("La URL de sincronización no es válida.")
        val requestBody = body?.let { gson.toJson(it).toRequestBody(jsonMediaType) }
        val builder = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
        if (session != null) builder.header("Authorization", "Bearer ${session.sessionToken}")
        when (method) {
            "GET" -> builder.get()
            "POST" -> builder.post(requestBody ?: ByteArray(0).toRequestBody(jsonMediaType))
            else -> throw IllegalArgumentException("Unsupported cloud-sync HTTP method")
        }

        client.newCall(builder.build()).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val message = runCatching {
                    JsonParser.parseString(text).asJsonObject.get("error")?.asString
                }.getOrNull()?.takeIf { it.isNotBlank() }
                    ?: "No se pudo completar la solicitud de sincronización (HTTP ${response.code})."
                throw AetherioCloudHttpException(response.code, message)
            }
            text
        }
    }

    private fun String.urlEncoded(): String =
        java.net.URLEncoder.encode(this, Charsets.UTF_8.name()).replace("+", "%20")

    private fun requireCloudSyncBaseUrl(value: String): String {
        val normalized = value.trim().trimEnd('/')
        val parsed: HttpUrl = normalized.toHttpUrlOrNull()
            ?: throw IllegalStateException("AETHERIO_API_BASE_URL is not a valid URL")
        require(parsed.isHttps || parsed.host == "localhost" || parsed.host == "127.0.0.1") {
            "Aetherio cloud sync requires HTTPS outside localhost"
        }
        return normalized
    }

    private companion object {
        const val CLOUD_SYNC_SCHEMA_VERSION = 1
    }
}
