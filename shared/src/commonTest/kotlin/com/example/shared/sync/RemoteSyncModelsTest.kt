package com.example.shared.sync

import com.example.shared.monetization.RemoteAdPolicyConfig
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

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
              "versions": {"catalogVersion": 4, "holidaysVersion": 3, "notificationsVersion": 2},
              "adPolicy": {"androidAdsEnabled": true, "iosAdsEnabled": true, "sessionWarmupMs": 60000},
              "entitlement": {
                "isVip": true,
                "activeProductId": "vip_lifetime",
                "revokedByAdmin": false,
                "isTestUser": true,
                "adsOverride": "force_hide",
                "entitlementSource": "test_account"
              },
              "giftAi": {
                "serverEnabled": true,
                "hasServerKey": true,
                "allowByokFallback": true,
                "model": "gemini-2.5-flash",
                "freeDailyLimit": 3,
                "vipDailyLimit": 30
              },
              "coupleSnapshot": {
                "id": "rel-123",
                "status": "ACTIVE",
                "start_date": "2025-02-14",
                "sync_version": 5
              },
              "extraFutureField": "ignored"
            }
        """.trimIndent()
        val parsed = RemoteSyncJson.decodeBootstrapOrNull(raw)
        assertNotNull(parsed)
        assertEquals(4L, parsed.versions.catalogVersion)
        assertEquals(60_000L, parsed.adPolicy?.sessionWarmupMs)
        assertEquals(true, parsed.entitlement?.isTestUser)
        assertEquals("force_hide", parsed.entitlement?.adsOverride)
        assertEquals("test_account", parsed.entitlement?.entitlementSource)
        assertEquals(true, parsed.giftAi?.isServerReady)
        assertEquals("gemini-2.5-flash", parsed.giftAi?.model)
        assertEquals("2025-02-14", parsed.coupleSnapshot?.start_date)
    }
}
