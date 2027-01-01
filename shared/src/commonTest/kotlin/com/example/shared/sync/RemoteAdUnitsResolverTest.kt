package com.example.shared.sync

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RemoteAdUnitsResolverTest {

    @Test
    fun `debug build accepts Google test IDs while release strictly rejects 3940256099942544`() {
        val testBanner = "ca-app-pub-3940256099942544/6300978111"
        assertTrue(RemoteAdUnitsResolver.isValidUnitId(testBanner, isDebugBuild = true))
        assertFalse(RemoteAdUnitsResolver.isValidUnitId(testBanner, isDebugBuild = false))

        val prodBanner = "ca-app-pub-1234567890123456/1111111111"
        assertTrue(RemoteAdUnitsResolver.isValidUnitId(prodBanner, isDebugBuild = true))
        assertTrue(RemoteAdUnitsResolver.isValidUnitId(prodBanner, isDebugBuild = false))
    }

    @Test
    fun `resolveAndroid prefers valid remote unit and falls back safely`() {
        val bundle = RemoteAdUnitsBundle(
            android = RemoteAdUnitsPlatform(
                banner = "ca-app-pub-3940256099942544/6300978111",
                interstitial = "ca-app-pub-1234567890123456/2222222222",
                rewarded = "invalid-format",
            )
        )
        val fallback = RemoteAdUnitsPlatform(
            banner = "ca-app-pub-1234567890123456/1111111111",
            interstitial = "ca-app-pub-3940256099942544/1033173712",
            rewarded = "ca-app-pub-3940256099942544/5224354917",
        )

        val releaseResolved = RemoteAdUnitsResolver.resolveAndroid(bundle, fallback, isDebugBuild = false)
        assertEquals("ca-app-pub-1234567890123456/1111111111", releaseResolved.banner)
        assertEquals("ca-app-pub-1234567890123456/2222222222", releaseResolved.interstitial)
        assertNull(releaseResolved.rewarded)

        val debugResolved = RemoteAdUnitsResolver.resolveAndroid(bundle, fallback, isDebugBuild = true)
        assertEquals("ca-app-pub-3940256099942544/6300978111", debugResolved.banner)
        assertEquals("ca-app-pub-1234567890123456/2222222222", debugResolved.interstitial)
        assertEquals("ca-app-pub-3940256099942544/5224354917", debugResolved.rewarded)
    }
}
