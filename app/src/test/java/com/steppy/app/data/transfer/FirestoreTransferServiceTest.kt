package com.steppy.app.data.transfer

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.util.concurrent.TimeUnit

class FirestoreTransferServiceTest {

    private lateinit var server: MockWebServer
    private lateinit var service: FirestoreTransferService

    private val id = "abcdefghijklmnopqrstuvwxyz012345" // 32 characters, like a real id
    private val backupJson = """{"format":"steppy-backup","version":1}"""
    private val now: Instant = Instant.parse("2026-12-16T10:00:00Z")

    private val client = OkHttpClient.Builder().callTimeout(5, TimeUnit.SECONDS).build()

    private fun service(projectId: String = "steppy-test"): FirestoreTransferService =
        FirestoreTransferService(
            client = client,
            projectId = projectId,
            baseUrl = server.url("/v1/").toString(),
            now = { now },
            newId = { id }
        )

    private fun linkFor(transferId: String): String =
        server.url("/v1/").toString() +
            "projects/steppy-test/databases/(default)/documents/transfers/$transferId"

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        service = service()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun upload_createsTheDocumentAndReturnsItsLink() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody("{}"))

        val result = service.upload(backupJson)

        assertEquals(TransferResult.Success(linkFor(id)), result)
        val request: RecordedRequest = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals(
            "/v1/projects/steppy-test/databases/(default)/documents/transfers?documentId=$id",
            request.path
        )
        val fields = Json.parseToJsonElement(request.body.readUtf8()).jsonObject["fields"]!!.jsonObject
        assertEquals(backupJson, fields["payload"]!!.jsonObject["stringValue"]!!.jsonPrimitive.content)
        // Valid for 24 hours
        assertEquals(
            "2026-12-17T10:00:00Z",
            fields["expiresAt"]!!.jsonObject["timestampValue"]!!.jsonPrimitive.content
        )
    }

    @Test
    fun download_returnsTheBackupText() = runTest {
        val document = """{"name":"x","fields":{"payload":{"stringValue":${JsonPrimitive(backupJson)}}}}"""
        server.enqueue(MockResponse().setResponseCode(200).setBody(document))

        val result = service.download(linkFor(id))

        assertEquals(TransferResult.Success(backupJson), result)
        assertEquals("GET", server.takeRequest().method)
    }

    @Test
    fun download_ofAnExpiredOrUsedCode_saysSo() = runTest {
        server.enqueue(MockResponse().setResponseCode(404))
        assertEquals(
            TransferResult.Failure(FirestoreTransferService.EXPIRED),
            service.download(linkFor(id))
        )

        // The rules refuse an expired code with 403
        server.enqueue(MockResponse().setResponseCode(403))
        assertEquals(
            TransferResult.Failure(FirestoreTransferService.EXPIRED),
            service.download(linkFor(id))
        )
    }

    @Test
    fun download_ofAnotherQrCode_makesNoRequest() = runTest {
        val result = service.download("https://example.com/something")

        assertEquals(TransferResult.Failure(FirestoreTransferService.NOT_A_TRANSFER_CODE), result)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun download_withAShortId_isRefused() = runTest {
        val result = service.download(linkFor("short"))

        assertEquals(TransferResult.Failure(FirestoreTransferService.NOT_A_TRANSFER_CODE), result)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun download_withAnUnexpectedAnswer_fails() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody("not json"))

        val result = service.download(linkFor(id))

        assertEquals(TransferResult.Failure(FirestoreTransferService.DOWNLOAD_FAILED), result)
    }

    @Test
    fun noConnection_saysSo() = runTest {
        val link = linkFor(id)
        server.shutdown() // like airplane mode: nothing answers

        assertEquals(TransferResult.Failure(FirestoreTransferService.NO_CONNECTION), service.upload(backupJson))
        assertEquals(TransferResult.Failure(FirestoreTransferService.NO_CONNECTION), service.download(link))
    }

    @Test
    fun serverError_onUpload_saysTryLater() = runTest {
        server.enqueue(MockResponse().setResponseCode(500))

        assertEquals(TransferResult.Failure(FirestoreTransferService.UPLOAD_FAILED), service.upload(backupJson))
    }

    @Test
    fun delete_sendsADeleteForTheLink() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody("{}"))

        service.delete(linkFor(id))

        val request = server.takeRequest()
        assertEquals("DELETE", request.method)
        assertTrue(request.path!!.endsWith("/transfers/$id"))
    }

    @Test
    fun withoutAProjectId_nothingIsSent() = runTest {
        val notSetUp = service(projectId = "")

        assertEquals(TransferResult.Failure(FirestoreTransferService.NOT_SET_UP), notSetUp.upload(backupJson))
        assertEquals(0, server.requestCount)
    }

    @Test
    fun randomIds_areLongEnoughAndDifferent() {
        val first = FirestoreTransferService.randomTransferId()
        val second = FirestoreTransferService.randomTransferId()

        assertEquals(32, first.length)
        assertTrue(first != second)
        assertTrue(first.all { it.isLetterOrDigit() || it == '-' || it == '_' })
    }
}
