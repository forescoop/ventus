package org.forescoop.ventus

import com.google.firebase.FirebaseApp
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import org.forescoop.ventus.data.provider.ForecastProviderProblem
import org.forescoop.ventus.data.provider.ForecastProviderProblemException
import org.forescoop.ventus.weatherkit.WeatherKitForecastProvider
import org.forescoop.ventus.weatherkit.WeatherKitTokenProvider

class FirebaseWeatherKitTokenProvider(
    private val fetch: suspend () -> IssuedToken?,
    private val clock: () -> Long = System::currentTimeMillis
) : WeatherKitTokenProvider {
    data class IssuedToken(val token: String, val expiresAt: Long)

    private val mutex = Mutex()
    private var cached: IssuedToken? = null

    override suspend fun token(forceRefresh: Boolean): String? = mutex.withLock {
        val current = cached
        if (!forceRefresh && current != null && clock() / 1000 < current.expiresAt - REFRESH_MARGIN_SECONDS) {
            return@withLock current.token
        }
        val issued = fetch()?.takeIf { it.token.isNotBlank() }
        cached = issued
        issued?.token
    }

    companion object {
        const val FUNCTION = "weatherKitToken"
        const val REGION = "us-central1"
        const val REFRESH_MARGIN_SECONDS = 5 * 60L

        fun create(app: FirebaseApp): FirebaseWeatherKitTokenProvider {
            val callable = FirebaseFunctions.getInstance(app, REGION).getHttpsCallable(FUNCTION)
            return FirebaseWeatherKitTokenProvider(fetch = {
                try {
                    parse(callable.call().await().getData())
                } catch (e: FirebaseFunctionsException) {
                    throw problem(e.code.name)?.let { ForecastProviderProblemException(WeatherKitForecastProvider.ID, "Apple Weather", it, e) } ?: e
                }
            })
        }

        fun problem(code: String): ForecastProviderProblem? = when (code) {
            "UNAUTHENTICATED", "PERMISSION_DENIED" -> ForecastProviderProblem.APP_NOT_VERIFIED
            "UNAVAILABLE", "DEADLINE_EXCEEDED" -> ForecastProviderProblem.NO_CONNECTION
            else -> null
        }

        fun parse(data: Any?): IssuedToken? {
            val map = data as? Map<*, *> ?: return null
            val token = map["token"] as? String ?: return null
            val expiresAt = (map["expiresAt"] as? Number)?.toLong() ?: return null
            return IssuedToken(token, expiresAt)
        }
    }
}
