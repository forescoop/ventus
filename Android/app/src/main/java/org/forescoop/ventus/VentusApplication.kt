//
//  VentusApplication.kt
//  Ventus
//
//  Created by Javier Fuchs on 2026-08-20.
//  Copyright © 2026 Mobile Patagonia. All rights reserved.
//
package org.forescoop.ventus

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.forescoop.ventus.analytics.AnalyticsLogging
import org.forescoop.ventus.analytics.DebugAnalyticsLogger
import org.forescoop.ventus.data.local.PreferenceStore
import org.forescoop.ventus.data.model.ForecastPrecipitationSettings
import org.forescoop.ventus.data.model.PrecipitationMixMode
import org.forescoop.ventus.data.remote.RemoteConfigSync
import org.forescoop.ventus.data.provider.ForecastProvider
import org.forescoop.ventus.data.provider.ForecastProviderRegistry
import org.forescoop.ventus.ui.widget.ForecastWidgetUpdater
import org.forescoop.ventus.openmeteo.OpenMeteoForecastProvider
import org.forescoop.ventus.metno.MetNorwayForecastProvider
import org.forescoop.ventus.accuweather.AccuWeatherForecastProvider
import org.forescoop.ventus.pirateweather.PirateWeatherForecastProvider
import org.forescoop.ventus.stormglass.StormglassForecastProvider
import org.forescoop.ventus.data.provider.KeystoreProviderApiKeyStore
import org.forescoop.ventus.data.provider.ProviderApiKeys
import org.forescoop.ventus.weatherkit.WeatherKitForecastProvider
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import java.io.File

class VentusApplication : Application() {
    val analytics: AnalyticsLogging by lazy { DebugAnalyticsLogger() }
    val forecastProvider: ForecastProvider get() = EnabledForecastProviders.provider

    override fun onCreate() {
        super.onCreate()
        kotlinx.coroutines.runBlocking {
            PreferenceStore(this@VentusApplication).keepUnitsOfExistingInstall(hasSavedForecasts = File(filesDir, "recent_forecasts").exists())
        }
        ProviderApiKeys.store = KeystoreProviderApiKeyStore(this)
        ForecastProviderRegistry.register(OpenMeteoForecastProvider())
        ForecastProviderRegistry.register(MetNorwayForecastProvider.withAppVersion(BuildConfig.VERSION_NAME.substringBefore(" ")))
        ForecastProviderRegistry.register(AccuWeatherForecastProvider.create(this))
        ForecastProviderRegistry.register(PirateWeatherForecastProvider.create(this))
        ForecastProviderRegistry.register(StormglassForecastProvider.create(this))
        firebaseApp()?.let { app ->
            FirebaseAppCheck.getInstance(app).installAppCheckProviderFactory(AppCheckProviders.factory())
            ForecastProviderRegistry.register(WeatherKitForecastProvider(FirebaseWeatherKitTokenProvider.create(app)))
        }
        DevProviders.register(this)
        RemoteConfigSync.start(this)
        val providerPrefs = PreferenceStore(this)
        val storedDisabled = EnabledForecastProviders.decode(kotlinx.coroutines.runBlocking { providerPrefs.getString(EnabledForecastProviders.KEY_DISABLED).first() })
        val appliedDefaultsOff = EnabledForecastProviders.decode(kotlinx.coroutines.runBlocking { providerPrefs.getString(EnabledForecastProviders.KEY_DEFAULT_OFF_APPLIED).first() })
        val (disabledIds, appliedIds) = EnabledForecastProviders.withDefaultsOff(storedDisabled, appliedDefaultsOff)
        EnabledForecastProviders.setDisabled(disabledIds)
        if (appliedIds != appliedDefaultsOff) {
            MainScope().launch {
                providerPrefs.saveString(EnabledForecastProviders.KEY_DISABLED, EnabledForecastProviders.encode(disabledIds))
                providerPrefs.saveString(EnabledForecastProviders.KEY_DEFAULT_OFF_APPLIED, EnabledForecastProviders.encode(appliedIds))
            }
        }
        EnabledForecastProviders.setOptedIn(EnabledForecastProviders.decode(kotlinx.coroutines.runBlocking { providerPrefs.getString(EnabledForecastProviders.KEY_ENABLED).first() }))
        
        // Apply settings on startup
        val prefs = PreferenceStore(this)
        MainScope().launch {
            launch { org.forescoop.ventus.sync.LegacyAccountCleanup.run(this@VentusApplication) }
            val mode = prefs.getString(PreferenceStore.KEY_APPEARANCE_MODE).first()
            when(mode) {
                "Light" -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
                "Dark" -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
                else -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
            }
            
            launch {
                prefs.getBoolean(ForecastPrecipitationSettings.KEY_SHOWS_RAIN_AGREEMENT, false).collect {
                    ForecastPrecipitationSettings.showsRainAgreement.value = it
                }
            }
            launch {
                prefs.getString(ForecastPrecipitationSettings.KEY_MIX_MODE).collect {
                    ForecastPrecipitationSettings.mixMode.value = PrecipitationMixMode.from(it)
                }
            }
            launch {
                prefs.getBoolean(PreferenceStore.KEY_MOON_PHASES, true).collect {
                    org.forescoop.ventus.data.model.ForecastMoonCalendar.isEnabled = it
                }
            }
            launch {
                combine(
                    listOf(
                        PreferenceStore.KEY_WIND_UNIT,
                        PreferenceStore.KEY_TEMP_UNIT,
                        PreferenceStore.KEY_PRECIP_UNIT,
                        PreferenceStore.KEY_FREEZING_LEVEL_UNIT,
                        PreferenceStore.KEY_PRESSURE_UNIT,
                        PreferenceStore.KEY_WAVE_HEIGHT_UNIT,
                        PreferenceStore.KEY_THEME_TYPE
                    ).map { prefs.getString(it) }
                ) { it.toList() }
                    .distinctUntilChanged()
                    .drop(1)
                    .collect { runCatching { ForecastWidgetUpdater.refresh(this@VentusApplication) } }
            }
            val lang = prefs.getString(PreferenceStore.KEY_LANGUAGE_CODE).first()
            if (lang != null && lang != "System") {
                AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(lang))
            }
        }
    }

    private fun firebaseApp(): FirebaseApp? =
        runCatching { FirebaseApp.getApps(this).firstOrNull() ?: FirebaseApp.initializeApp(this) }.getOrNull()
}
