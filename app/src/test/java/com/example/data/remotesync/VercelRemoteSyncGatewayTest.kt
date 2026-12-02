package com.example.data.remotesync

import com.example.shared.sync.DeviceRegistrationPayload
import com.example.shared.sync.PurchaseClaimResult
import com.example.shared.sync.RemoteBootstrapResult
import com.example.shared.sync.StorePurchase
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** No network: an application interceptor records the request and answers with a hand-built response. */
class VercelRemoteSyncGatewayTest {

    private class Recorder(var code: Int = 200, var body: String = "{}") : Interceptor {
        val requests = mutableListOf<Request>()
        val bodies = mutableListOf<String>()
        override fun intercept(chain: Interceptor.Chain): Response {
            val req = chain.request()
            requests += req
            bodies += req.body?.let { b -> Buffer().also { b.writeTo(it) }.readUtf8() } ?: ""
            return Response.Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(code)
                .message("test")
                .body(body.toResponseBody("application/json".toMediaType()))
                .build()
        }
    }

    private fun gateway(
        rec: Recorder,
        token: String? = "t",
        baseUrl: String = "https://api.test",
    ) = VercelRemoteSyncGateway(
        baseUrlProvider = { baseUrl },
        idTokenProvider = { token },
        httpClient = OkHttpClient.Builder().addInterceptor(rec).build(),
    )

    private val purchase = StorePurchase("vip_yearly", "tok1")
    private val device = DeviceRegistrationPayload(
        deviceHash = "devhash01", platform = "android", ianaTimezone = "Asia/Ho_Chi_Minh", countryCode = "VN", locale = "vi",
    )

    @Test
    fun everyCallSendsAppIdHeader() = runBlocking {
        val rec = Recorder()
        gateway(rec, token = null).fetchBootstrap("VN", "vi", null)
        gateway(rec).registerDevice(device)
        gateway(rec).claimPurchase(purchase, "devhash01")
        assertEquals(3, rec.requests.size)
        rec.requests.forEach { assertEquals("inlove", it.header("x-app-id")) }
    }

    @Test
    fun claimPostsGoogleBodyWithBearer() = runBlocking {
        val rec = Recorder()
        gateway(rec).claimPurchase(purchase, "devhash01")
        val req = rec.requests.single()
        assertEquals("POST", req.method)
        assertEquals("https://api.test/api/v1/entitlements/claim", req.url.toString())
        assertEquals("Bearer t", req.header("Authorization"))
        val body = rec.bodies.single()
        assertTrue(body, body.contains("\"platform\":\"google\""))
        assertTrue(body, body.contains("\"productId\":\"vip_yearly\""))
        assertTrue(body, body.contains("\"purchaseToken\":\"tok1\""))
        assertTrue(body, body.contains("\"deviceHash\":\"devhash01\""))
    }

    @Test
    fun claimMapsStatus() = runBlocking {
        val rec = Recorder()
        val g = gateway(rec)
        rec.code = 200
        assertEquals(PurchaseClaimResult.CLAIMED, g.claimPurchase(purchase, "devhash01").result)
        rec.code = 403
        assertEquals(PurchaseClaimResult.REJECTED, g.claimPurchase(purchase, "devhash01").result)
        rec.code = 503
        assertEquals(PurchaseClaimResult.RETRY, g.claimPurchase(purchase, "devhash01").result)
    }

    @Test
    fun claimSuccessCarriesEntitlementFromBody() = runBlocking {
        val rec = Recorder(body = """{"pro":"grant","devicesOk":true,"productId":"vip_yearly","source":"google_play","extra":1}""")
        val outcome = gateway(rec).claimPurchase(purchase, "devhash01")
        assertEquals(PurchaseClaimResult.CLAIMED, outcome.result)
        assertEquals("grant", outcome.entitlement?.pro)
        rec.code = 403
        assertNull(gateway(rec).claimPurchase(purchase, "devhash01").entitlement)
    }

    @Test
    fun claimWithoutTokenOrUrlIsRetryAndSendsNothing() = runBlocking {
        val rec = Recorder()
        assertEquals(PurchaseClaimResult.RETRY, gateway(rec, token = null).claimPurchase(purchase, "devhash01").result)
        assertEquals(PurchaseClaimResult.RETRY, gateway(rec, baseUrl = "").claimPurchase(purchase, "devhash01").result)
        assertTrue(rec.requests.isEmpty())
    }

    @Test
    fun bootstrapDecodesAppBackendEntitlement() = runBlocking {
        val rec = Recorder(
            body = """{"serverTimeMs":1,"entitlement":{"pro":"revoked","devicesOk":true,"productId":null,"source":"admin"}}""",
        )
        val res = gateway(rec).fetchBootstrap("VN", "vi", null)
        assertTrue(res is RemoteBootstrapResult.Success)
        assertEquals("revoked", (res as RemoteBootstrapResult.Success).payload.entitlement?.pro)
    }
}
