package com.example.shared.monetization

import com.example.shared.sync.RemoteBootstrapPayload
import com.example.shared.sync.RemoteSyncJson
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Bộ đọc 6 khoá công tắc mới và adScenario (hợp đồng chung mục 3). */
class RemoteAdScenarioTest {

    private fun policy(json: String) = RemoteSyncJson.codec.decodeFromString(RemoteAdPolicyConfig.serializer(), json)

    private fun scenario(json: String) = RemoteAdScenario.fromJson(Json.parseToJsonElement(json))

    // --- 6 khoá công tắc mới ---

    @Test
    fun emptyPolicyObjectEnablesOnlyBanner() {
        val cfg = policy("{}")
        assertTrue(cfg.bannerEnabled)
        assertFalse(cfg.interstitialEnabled)
        assertFalse(cfg.rewardedEnabled)
        assertFalse(cfg.appOpenEnabled)
        assertFalse(cfg.collapsibleEnabled)
        assertFalse(cfg.rectEnabled)
        assertFalse(cfg.nativeEnabled)
        assertFalse(cfg.rewardedInterstitialEnabled)
    }

    @Test
    fun oldServerPolicyWithoutNewKeysKeepsNewFormatsOff() {
        val cfg = policy(
            """{"androidAdsEnabled":true,"iosAdsEnabled":true,"sessionWarmupMs":60000,"interstitialCooldownMs":120000,"maxInterstitialsPerSession":3,"rewardedAdFreeHours":24,"bannerEnabled":true}""",
        )
        AdFormat.entries.forEach { f -> assertEquals(f == AdFormat.BANNER, cfg.isFormatEnabled(f), "format $f") }
    }

    @Test
    fun sixNewKeysAreReadAndAppOpenKeyStillWorks() {
        val cfg = policy(
            """{"interstitialEnabled":true,"rewardedEnabled":true,"collapsibleEnabled":true,"rectEnabled":true,"nativeEnabled":true,"rewardedInterstitialEnabled":true,"appOpenEnabled":true,"bannerEnabled":false}""",
        )
        assertTrue(cfg.interstitialEnabled)
        assertTrue(cfg.rewardedEnabled)
        assertTrue(cfg.collapsibleEnabled)
        assertTrue(cfg.rectEnabled)
        assertTrue(cfg.nativeEnabled)
        assertTrue(cfg.rewardedInterstitialEnabled)
        assertTrue(cfg.appOpenEnabled)
        assertFalse(cfg.bannerEnabled)
    }

    @Test
    fun nullNewKeysFallBackToOff() {
        val cfg = policy("""{"interstitialEnabled":null,"rectEnabled":null}""")
        assertFalse(cfg.interstitialEnabled)
        assertFalse(cfg.rectEnabled)
    }

    @Test
    fun clampedKeepsTheNewSwitches() {
        val cfg = RemoteAdPolicyConfig(rectEnabled = true, rewardedInterstitialEnabled = true).clamped()
        assertTrue(cfg.rectEnabled)
        assertTrue(cfg.rewardedInterstitialEnabled)
    }

    // --- adScenario ---

    @Test
    fun missingScenarioIsEmpty() {
        assertTrue(RemoteAdScenario.fromJson(null).placements.isEmpty())
        assertTrue(scenario("{}").placements.isEmpty())
        assertTrue(scenario("[]").placements.isEmpty())
        assertTrue(scenario("""{"placements":"x"}""").placements.isEmpty())
    }

    @Test
    fun fullEntryIsRead() {
        val s = scenario(
            """{"placements":{"nt_memories":{"format":"native","enabled":true,"screen":"Danh sách kỷ niệm","position":"inline","showRatePct":80,"everyN":6,"cooldownSec":30,"sessionCap":10,"dailyCap":40}}}""",
        )
        val e = assertNotNull(s.placements["nt_memories"])
        assertEquals(AdFormat.NATIVE, e.format)
        assertTrue(e.enabled)
        assertEquals("Danh sách kỷ niệm", e.screen)
        assertEquals(AdPosition.INLINE, e.position)
        assertEquals(80, e.showRatePct)
        assertEquals(6, e.everyN)
        assertEquals(30, e.cooldownSec)
        assertEquals(10, e.sessionCap)
        assertEquals(40, e.dailyCap)
    }

    @Test
    fun onlyFormatAndEnabledAreRequiredAndDefaultsApply() {
        val s = scenario("""{"placements":{"full_default":{"format":"interstitial","enabled":false}}}""")
        val e = assertNotNull(s.placements["full_default"])
        assertFalse(e.enabled)
        assertEquals(100, e.showRatePct)
        assertNull(e.everyN)
        assertNull(e.position)
        assertEquals(0, e.cooldownSec)
        assertEquals(0, e.sessionCap)
        assertEquals(0, e.dailyCap)
        assertNull(scenario("""{"placements":{"full_default":{"format":"interstitial"}}}""").placements["full_default"])
        assertNull(scenario("""{"placements":{"full_default":{"enabled":true}}}""").placements["full_default"])
    }

    @Test
    fun allEightFormatNamesAreAccepted() {
        val names = listOf("banner", "banner_collapsible", "rect", "native", "interstitial", "rewarded", "rewarded_interstitial", "app_open")
        names.forEachIndexed { i, n ->
            val s = scenario("""{"placements":{"p_$i":{"format":"$n","enabled":true}}}""")
            assertEquals(AdFormat.entries[i], s.placements["p_$i"]?.format, n)
        }
    }

    @Test
    fun unknownFormatOrBadKeyOrOutOfRangeEntriesAreSkippedNotTheWholeScenario() {
        val s = scenario(
            """{"placements":{
              "good":{"format":"rect","enabled":true},
              "bad_format":{"format":"carousel","enabled":true},
              "Bad-Key":{"format":"rect","enabled":true},
              "a":{"format":"rect","enabled":true},
              "rate_high":{"format":"rect","enabled":true,"showRatePct":101},
              "rate_neg":{"format":"rect","enabled":true,"showRatePct":-1},
              "every_zero":{"format":"native","enabled":true,"everyN":0},
              "every_big":{"format":"native","enabled":true,"everyN":51},
              "cool_big":{"format":"rect","enabled":true,"cooldownSec":3601},
              "sess_big":{"format":"rect","enabled":true,"sessionCap":51},
              "day_big":{"format":"rect","enabled":true,"dailyCap":201},
              "pos_bad":{"format":"rect","enabled":true,"position":"left"},
              "pos_on_full":{"format":"interstitial","enabled":true,"position":"bottom"},
              "screen_long":{"format":"rect","enabled":true,"screen":"xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx"},
              "enabled_str":{"format":"rect","enabled":"yes"},
              "rate_str":{"format":"rect","enabled":true,"showRatePct":"50"},
              "rate_frac":{"format":"rect","enabled":true,"showRatePct":50.5}
            }}""",
        )
        assertEquals(setOf("good"), s.placements.keys)
    }

    @Test
    fun boundaryValuesAreAccepted() {
        val s = scenario(
            """{"placements":{
              "lo":{"format":"native","enabled":true,"showRatePct":0,"everyN":1,"cooldownSec":0,"sessionCap":0,"dailyCap":0},
              "hi":{"format":"native","enabled":true,"showRatePct":100,"everyN":50,"cooldownSec":3600,"sessionCap":50,"dailyCap":200,"screen":"xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx"}
            }}""",
        )
        assertEquals(setOf("lo", "hi"), s.placements.keys)
    }

    @Test
    fun atMostFortyEntriesAreKept() {
        val body = (1..45).joinToString(",") { """"p_$it":{"format":"rect","enabled":true}""" }
        val s = scenario("""{"placements":{$body}}""")
        assertEquals(40, s.placements.size)
        assertTrue("p_1" in s.placements)
        assertFalse("p_41" in s.placements)
    }

    @Test
    fun unknownFieldsInsideAnEntryAreIgnored() {
        val s = scenario("""{"placements":{"rect_settings":{"format":"rect","enabled":true,"futureField":123}}}""")
        assertTrue("rect_settings" in s.placements)
    }

    @Test
    fun forPlacementIgnoresEntryOfAnotherFormat() {
        val s = scenario("""{"placements":{"rect_settings":{"format":"native","enabled":false}}}""")
        assertNull(s.forPlacement("rect_settings", AdFormat.RECT))
        assertNotNull(s.forPlacement("rect_settings", AdFormat.NATIVE))
    }

    @Test
    fun bootstrapPayloadCarriesAdScenarioAndOldPayloadHasNone() {
        val withScenario = RemoteSyncJson.codec.decodeFromString(
            RemoteBootstrapPayload.serializer(),
            """{"adPolicy":{"rectEnabled":true},"adScenario":{"placements":{"rect_settings":{"format":"rect","enabled":false}}}}""",
        )
        assertTrue(withScenario.adPolicy!!.rectEnabled)
        assertFalse(withScenario.scenario().placements.getValue("rect_settings").enabled)

        val old = RemoteSyncJson.codec.decodeFromString(RemoteBootstrapPayload.serializer(), """{"adPolicy":{"bannerEnabled":true}}""")
        assertTrue(old.scenario().placements.isEmpty())
    }

    // --- danh mục vị trí của inlove (mục 4 hợp đồng) ---

    @Test
    fun catalogMatchesInLovePlacementList() {
        assertEquals(AdFormat.BANNER, AdPlacementCatalog.formatOf("bn_default"))
        assertEquals(AdFormat.BANNER_COLLAPSIBLE, AdPlacementCatalog.formatOf("bn_collapsible"))
        assertEquals(AdFormat.RECT, AdPlacementCatalog.formatOf("rect_settings"))
        assertEquals(AdFormat.NATIVE, AdPlacementCatalog.formatOf("nt_memories"))
        assertEquals(AdFormat.INTERSTITIAL, AdPlacementCatalog.formatOf("full_default"))
        assertEquals(AdFormat.REWARDED, AdPlacementCatalog.formatOf("gift_adfree"))
        assertEquals(AdFormat.REWARDED_INTERSTITIAL, AdPlacementCatalog.formatOf("rwi_default"))
        assertEquals(AdFormat.APP_OPEN, AdPlacementCatalog.formatOf("full_splash"))
        assertEquals(AdFormat.APP_OPEN, AdPlacementCatalog.formatOf("full_resume"))
        assertNull(AdPlacementCatalog.formatOf("bn_pose_library"))
        assertEquals(9, AdPlacementCatalog.ALL.size)
        assertTrue(AdPlacementCatalog.skipsWarmup("full_splash"))
        assertFalse(AdPlacementCatalog.skipsWarmup("full_resume"))
    }

    @Test
    fun nativeEveryNDefaultsToEightAndFollowsScenario() {
        assertEquals(8, AdPlacementCatalog.nativeEveryN(RemoteAdScenario(), "nt_memories"))
        val s = scenario("""{"placements":{"nt_memories":{"format":"native","enabled":true,"everyN":5}}}""")
        assertEquals(5, AdPlacementCatalog.nativeEveryN(s, "nt_memories"))
    }

    @Test
    fun scenarioJsonRoundTripsThroughTheCache() {
        val s = scenario("""{"placements":{"rect_settings":{"format":"rect","enabled":true,"position":"inline","showRatePct":50}}}""")
        val text = RemoteSyncJson.codec.encodeToString(RemoteAdScenario.serializer(), s)
        assertEquals(s, RemoteSyncJson.codec.decodeFromString(RemoteAdScenario.serializer(), text))
    }

}
