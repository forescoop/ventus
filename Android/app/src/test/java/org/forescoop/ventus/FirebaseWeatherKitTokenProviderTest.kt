package org.forescoop.ventus

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FirebaseWeatherKitTokenProviderTest {
    private var now = 1_000_000L * 1000
    private var calls = 0
    private val provider = FirebaseWeatherKitTokenProvider(
        fetch = {
            calls += 1
            FirebaseWeatherKitTokenProvider.IssuedToken("token$calls", now / 1000 + 3600)
        },
        clock = { now }
    )

    @Test
    fun reusesTheTokenUntilFiveMinutesBeforeItExpires() = runBlocking {
        assertEquals("token1", provider.token(false))
        now += 54 * 60 * 1000L
        assertEquals("token1", provider.token(false))
        now += 2 * 60 * 1000L
        assertEquals("token2", provider.token(false))
        assertEquals(2, calls)
    }

    @Test
    fun forceRefreshFetchesANewToken() = runBlocking {
        assertEquals("token1", provider.token(false))
        assertEquals("token2", provider.token(true))
        assertEquals("token2", provider.token(false))
    }

    @Test
    fun aMissingTokenIsNotCached() = runBlocking {
        var issued: FirebaseWeatherKitTokenProvider.IssuedToken? = null
        val failing = FirebaseWeatherKitTokenProvider(fetch = { issued }, clock = { now })
        assertNull(failing.token(false))
        issued = FirebaseWeatherKitTokenProvider.IssuedToken("later", now / 1000 + 3600)
        assertEquals("later", failing.token(false))
    }

    @Test
    fun parsesTheCallableResponse() {
        assertEquals(FirebaseWeatherKitTokenProvider.IssuedToken("abc", 1700000000L), FirebaseWeatherKitTokenProvider.parse(mapOf("token" to "abc", "expiresAt" to 1700000000)))
        assertNull(FirebaseWeatherKitTokenProvider.parse(mapOf("token" to "abc")))
        assertNull(FirebaseWeatherKitTokenProvider.parse("abc"))
    }

    @Test
    fun rejectedCallsMeanTheAppWasNotVerified() {
        assertEquals(org.forescoop.ventus.data.provider.ForecastProviderProblem.APP_NOT_VERIFIED, FirebaseWeatherKitTokenProvider.problem("UNAUTHENTICATED"))
        assertEquals(org.forescoop.ventus.data.provider.ForecastProviderProblem.APP_NOT_VERIFIED, FirebaseWeatherKitTokenProvider.problem("PERMISSION_DENIED"))
        assertEquals(org.forescoop.ventus.data.provider.ForecastProviderProblem.NO_CONNECTION, FirebaseWeatherKitTokenProvider.problem("UNAVAILABLE"))
        assertNull(FirebaseWeatherKitTokenProvider.problem("INTERNAL"))
    }
}
