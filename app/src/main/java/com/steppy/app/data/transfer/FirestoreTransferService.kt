package com.steppy.app.data.transfer

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.security.SecureRandom
import java.time.Duration
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.Base64

/**
 * Stores the backup for a transfer in Cloud Firestore, through its REST API.
 *
 * One document per transfer: `transfers/{random id}` with the backup text and an expiry time.
 * The QR code holds the document's URL, so the new phone downloads it with a plain GET.
 * The Firestore security rules (firestore.rules in the project root) let anyone with the link read or delete it,
 * but nobody can list the documents, so a transfer can only be found through its QR code.
 *
 * @param baseUrl only changed by tests (MockWebServer)
 */
class FirestoreTransferService(
    private val client: OkHttpClient,
    private val projectId: String,
    private val baseUrl: String = "https://firestore.googleapis.com/v1/",
    private val now: () -> Instant = { Instant.now() },
    private val newId: () -> String = { randomTransferId() }
) : TransferService {

    /** Every Steppy link starts with this; any other QR code is refused before a request is made. */
    private val collectionUrl: String =
        "${baseUrl}projects/$projectId/databases/(default)/documents/transfers"

    override suspend fun upload(backupJson: String): TransferResult<String> {
        if (projectId.isBlank()) {
            return TransferResult.Failure(NOT_SET_UP)
        }
        val id: String = newId()
        val expiresAt: Instant = now()
            .plus(Duration.ofHours(TransferConfig.VALID_HOURS))
            .truncatedTo(ChronoUnit.SECONDS)

        // Firestore's REST format: every field says its type
        val body: String = buildJsonObject {
            putJsonObject("fields") {
                putJsonObject("payload") { put("stringValue", backupJson) }
                putJsonObject("expiresAt") { put("timestampValue", expiresAt.toString()) }
            }
        }.toString()

        val request: Request = Request.Builder()
            .url("$collectionUrl?documentId=$id")
            .post(body.toRequestBody(JSON))
            .build()

        return when (val result: HttpResult = execute(request)) {
            is HttpResult.Ok -> TransferResult.Success("$collectionUrl/$id")
            is HttpResult.Error -> TransferResult.Failure(UPLOAD_FAILED)
            HttpResult.NoConnection -> TransferResult.Failure(NO_CONNECTION)
        }
    }

    override suspend fun download(link: String): TransferResult<String> {
        if (projectId.isBlank()) {
            return TransferResult.Failure(NOT_SET_UP)
        }
        if (!isSteppyLink(link)) {
            return TransferResult.Failure(NOT_A_TRANSFER_CODE)
        }
        val request: Request = Request.Builder().url(link).get().build()

        return when (val result: HttpResult = execute(request)) {
            is HttpResult.Ok -> {
                val payload: String? = readPayload(result.body)
                if (payload == null) {
                    TransferResult.Failure(DOWNLOAD_FAILED)
                } else {
                    TransferResult.Success(payload)
                }
            }
            is HttpResult.Error -> {
                // 404: deleted after use or by the expiry policy; 403: the rules refuse an expired code
                if (result.code == 404 || result.code == 403) {
                    TransferResult.Failure(EXPIRED)
                } else {
                    TransferResult.Failure(DOWNLOAD_FAILED)
                }
            }
            HttpResult.NoConnection -> TransferResult.Failure(NO_CONNECTION)
        }
    }

    override suspend fun delete(link: String) {
        if (projectId.isBlank() || !isSteppyLink(link)) {
            return
        }
        // If it fails, the copy is still removed when it expires
        execute(Request.Builder().url(link).delete().build())
    }

    private fun isSteppyLink(link: String): Boolean {
        val prefix = "$collectionUrl/"
        if (!link.startsWith(prefix)) {
            return false
        }
        return ID_PATTERN.matches(link.removePrefix(prefix))
    }

    /** The backup text inside Firestore's document format, or null if the answer looks wrong. */
    private fun readPayload(body: String): String? {
        return try {
            Json.parseToJsonElement(body)
                .jsonObject["fields"]?.jsonObject
                ?.get("payload")?.jsonObject
                ?.get("stringValue")?.jsonPrimitive?.contentOrNull
        } catch (e: IllegalArgumentException) {
            // Not JSON, or not the expected shape (SerializationException is one of these too)
            null
        }
    }

    private sealed interface HttpResult {
        data class Ok(val body: String) : HttpResult
        data class Error(val code: Int) : HttpResult
        data object NoConnection : HttpResult
    }

    /** OkHttp's call blocks, so it runs on the IO threads. */
    private suspend fun execute(request: Request): HttpResult = withContext(Dispatchers.IO) {
        try {
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    HttpResult.Ok(response.body?.string() ?: "")
                } else {
                    HttpResult.Error(response.code)
                }
            }
        } catch (e: IOException) {
            // No connection, airplane mode, timeout...
            HttpResult.NoConnection
        }
    }

    companion object {
        const val NOT_SET_UP = "QR transfer isn't set up yet."
        const val NO_CONNECTION = "No internet connection. Connect to the internet and try again."
        const val UPLOAD_FAILED = "The transfer code couldn't be created. Try again later."
        const val DOWNLOAD_FAILED = "Your progress couldn't be downloaded. Try again later."
        const val EXPIRED = "This transfer code has expired or was already used. Make a new one on the old phone."
        const val NOT_A_TRANSFER_CODE = "This isn't a Steppy transfer code."

        private val JSON = "application/json; charset=utf-8".toMediaType()

        /** URL-safe Base64, so the id can go into the link as it is. */
        private val ID_PATTERN = Regex("[A-Za-z0-9_-]{32,64}")

        /** 24 random bytes = 32 characters, impossible to guess (the rules require at least 32). */
        fun randomTransferId(): String {
            val bytes = ByteArray(24)
            SecureRandom().nextBytes(bytes)
            return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
        }
    }
}
