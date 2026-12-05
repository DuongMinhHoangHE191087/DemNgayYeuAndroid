package com.example.data.remotesync

import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class VercelRemoteSyncGatewayTest {

    @Test
    fun validateBackendBaseUrlEnforcesHttpsExceptDebugLocalhost() {
        assertEquals(
            "https://api.example.com",
            VercelRemoteSyncGateway.validateBackendBaseUrl("https://api.example.com/", allowDebugHttp = false),
        )
        assertEquals(
            "http://10.0.2.2:8787",
            VercelRemoteSyncGateway.validateBackendBaseUrl("http://10.0.2.2:8787/", allowDebugHttp = true),
        )
        assertNull(VercelRemoteSyncGateway.validateBackendBaseUrl("http://api.example.com", allowDebugHttp = false))
        assertNull(VercelRemoteSyncGateway.validateBackendBaseUrl("http://api.example.com", allowDebugHttp = true))
    }

    @Test
    fun fetchGiftAiStatusSendsAppAndDeviceHeadersAndParsesCapability() = runBlocking {
        var capturedAppId: String? = null
        var capturedDeviceHash: String? = null
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val req = chain.request()
                capturedAppId = req.header("x-app-id")
                capturedDeviceHash = req.header("x-device-hash")
                val payload = """
                    {
                      "appId": "inlove",
                      "serverEnabled": true,
                      "hasServerKey": true,
                      "allowByokFallback": true,
                      "model": "gemini-2.5-flash",
                      "limits": {
                        "dailyFree": 3,
                        "dailyPro": 40
                      }
                    }
                """.trimIndent()
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(payload.toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        val gateway = VercelRemoteSyncGateway(
            baseUrlProvider = { "https://api.example.com" },
            idTokenProvider = { null },
            deviceHashProvider = { "dev-hash-001" },
            allowDebugHttp = false,
            httpClient = client,
        )

        val capability = gateway.fetchGiftAiStatus()
        assertEquals("inlove", capturedAppId)
        assertEquals("dev-hash-001", capturedDeviceHash)
        assertNotNull(capability)
        assertTrue(capability!!.serverEnabled)
        assertTrue(capability.isServerReady)
        assertTrue(capability.allowByokFallback)
        assertEquals("gemini-2.5-flash", capability.model)
        assertEquals(3, capability.freeDailyLimit)
        assertEquals(40, capability.vipDailyLimit)

        val offlineCap = VercelRemoteSyncGateway(
            baseUrlProvider = { "" },
            idTokenProvider = { null },
        ).fetchGiftAiStatus()
        assertNull(offlineCap)
    }
}
