package com.example.shared.sync

import com.example.shared.monetization.RemoteAdPolicyConfig
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class RemoteSyncModelsTest {

    @Test
    fun roundTripsLocalRemoteSyncCache() {
        val original = LocalRemoteSyncCache(
            etag = "\"abc123\"",
            versions = RemoteVersions(catalogVersion = 3L, holidaysVersion = 2L, notificationsVersion = 5L),
            adPolicy = RemoteAdPolicyConfig(androidAdsEnabled = true, iosAdsEnabled = false),
            holidays = listOf(
                RemoteHolidayItem(
                    id = "hol_vn_2010",
                    code = "vn_2010",
                    title_vi = "Phụ nữ VN 20/10",
                    title_en = "Vietnamese Women's Day",
                    month = 10,
                    day = 20,
                    countries = listOf("VN"),
                )
            ),
            pendingMutations = listOf(
                PendingServerMutation(
                    mutationId = "mut_1",
                    kind = "COUPLE_SYNC",
                    payloadJson = "{\"startDate\":\"2025-02-14\"}",
                    createdAtMs = 1_700_000_000_000L,
                )
            ),
        )
        val encoded = RemoteSyncJson.encodeCache(original)
        val decoded = RemoteSyncJson.decodeCacheOrDefault(encoded)
        assertEquals(original.etag, decoded.etag)
        assertEquals(1, decoded.holidays.size)
        assertEquals("Vietnamese Women's Day", decoded.holidays.first().localizedTitle(isEnglish = true))
        assertEquals(1, decoded.pendingMutations.size)
    }

    @Test
    fun decodesServerBootstrapPayloadWithUnknownFieldsIgnored() {
        val raw = """
            {
              "serverTimeMs": 1730000000000,
              "versions": {"catalogVersion": 4, "holidaysVersion": 3, "notificationsVersion": 2, "configVersion": 7},
              "adPolicy": {"androidAdsEnabled": true, "iosAdsEnabled": true, "sessionWarmupMs": 60000},
              "minSupportedVersions": {"android": "1.0.0", "ios": "1.0.0"},
              "featureFlags": {},
              "news": [],
              "giftCatalog": null,
              "coupleSnapshot": null,
              "userControls": {},
              "entitlement": {
                "pro": "grant",
                "devicesOk": true,
                "productId": "vip_lifetime",
                "expiresAt": null,
                "entitlementJwt": "x.y.z",
                "isTestUser": true,
                "adsOverride": "force_hide",
                "source": "test_account"
              },
              "extraFutureField": "ignored"
            }
        """.trimIndent()
        val parsed = RemoteSyncJson.decodeBootstrapOrNull(raw)
        assertNotNull(parsed)
        assertEquals(4L, parsed.versions.catalogVersion)
        assertEquals(60_000L, parsed.adPolicy?.sessionWarmupMs)
        assertEquals("grant", parsed.entitlement?.pro)
        assertEquals("vip_lifetime", parsed.entitlement?.productId)
        assertEquals("x.y.z", parsed.entitlement?.entitlementJwt)
        assertEquals(true, parsed.entitlement?.isTestUser)
        assertEquals("force_hide", parsed.entitlement?.adsOverride)
        assertEquals("test_account", parsed.entitlement?.source)
    }

    @Test
    fun vipOverrideFollowsServerPro() {
        val now = 1_800_000_000_000L
        assertEquals(true, RemoteEntitlementSummary(pro = "grant").vipOverride(now))
        assertEquals(false, RemoteEntitlementSummary(pro = "revoked").vipOverride(now))
        assertNull(RemoteEntitlementSummary(pro = "none").vipOverride(now))
        assertNull(RemoteEntitlementSummary(pro = "something_new").vipOverride(now))
        val missing = RemoteSyncJson.codec.decodeFromString(RemoteEntitlementSummary.serializer(), "{}")
        assertNull(missing.vipOverride(now))
    }

    @Test
    fun expiredGrantIsTreatedAsNone() {
        val now = 1_800_000_000_000L // 2027-01-15T08:00:00Z
        val past = "2027-01-01T00:00:00.000Z"
        val future = "2027-02-01T00:00:00.000Z"
        assertNull(RemoteEntitlementSummary(pro = "grant", expiresAt = past).vipOverride(now))
        assertEquals(true, RemoteEntitlementSummary(pro = "grant", expiresAt = future).vipOverride(now))
        assertEquals(true, RemoteEntitlementSummary(pro = "grant", expiresAt = null).vipOverride(now))
        // An unreadable date never takes VIP away: the server stays authoritative.
        assertEquals(true, RemoteEntitlementSummary(pro = "grant", expiresAt = "garbage").vipOverride(now))
        // `revoked` does not depend on a date.
        assertEquals(false, RemoteEntitlementSummary(pro = "revoked", expiresAt = past).vipOverride(now))
    }

    @Test
    fun cacheSavedInOldEntitlementShapeDropsTheEntitlement() {
        val legacy = """
            {"etag":"\"e\"","serverEntitlement":{"isVip":true,"activeProductId":"vip_yearly","revokedByAdmin":true,
             "isTestUser":true,"adsOverride":"default","entitlementSource":"x"},"lastSyncedAtMs":5}
        """.trimIndent()
        val decoded = RemoteSyncJson.decodeCacheOrDefault(legacy)
        assertNull(decoded.serverEntitlement)
        assertEquals(5L, decoded.lastSyncedAtMs)

        val current = RemoteSyncJson.decodeCacheOrDefault(
            RemoteSyncJson.encodeCache(LocalRemoteSyncCache(serverEntitlement = RemoteEntitlementSummary(pro = "revoked"))),
        )
        assertEquals("revoked", current.serverEntitlement?.pro)
        assertNull(RemoteSyncJson.decodeCacheOrDefault("""{"serverEntitlement":null}""").serverEntitlement)
    }

    @Test
    fun claimResultForStatusClassifiesHttpCodes() {
        assertEquals(PurchaseClaimResult.CLAIMED, claimResultForStatus(200))
        assertEquals(PurchaseClaimResult.REJECTED, claimResultForStatus(400))
        assertEquals(PurchaseClaimResult.REJECTED, claimResultForStatus(403))
        for (code in listOf(401, 409, 429, 500, 502, 503)) {
            assertEquals(PurchaseClaimResult.RETRY, claimResultForStatus(code), "status $code")
        }
    }

    @Test
    fun decodesClaimResponseBodyAsEntitlement() {
        val ent = RemoteSyncJson.decodeEntitlementOrNull("""{"pro":"grant","productId":"vip_yearly","extra":true}""")
        assertEquals("grant", ent?.pro)
        assertNull(RemoteSyncJson.decodeEntitlementOrNull("not json"))
    }

    @Test
    fun encodesGooglePurchaseClaim() {
        val json = RemoteSyncJson.encodePurchaseClaim(
            PurchaseClaimPayload(productId = "vip_yearly", purchaseToken = "tok1", deviceHash = "devhash01"),
        )
        val obj = RemoteSyncJson.codec.parseToJsonElement(json).jsonObject
        assertEquals("google", obj["platform"]?.jsonPrimitive?.content)
        assertEquals("vip_yearly", obj["productId"]?.jsonPrimitive?.content)
        assertEquals("tok1", obj["purchaseToken"]?.jsonPrimitive?.content)
        assertEquals("devhash01", obj["deviceHash"]?.jsonPrimitive?.content)
    }
}
