# Remote Config

Firebase project `ventus-52c5b`. Android and Apple read the same typed settings; missing,
invalid or out-of-range values fall back to local defaults. Remote values are
cached and normally apply on the next launch, except `minimum_version`,
`message_banner` and `features.providers`, which apply after fetch completes.
The apps fetch on launch and when they come back to the front, at most once an
hour (debug builds fetch every time). User preferences take
precedence over remote defaults.

| Parameter | Type | Example | Default |
|---|---|---|---|
| `minimum_version` | JSON | `{"android":"1.0.0","ios":"1.0.0"}` | none; older app versions show an update notice |
| `message_banner` | JSON | `{"id":"service-status","title":"Forecast service","text":"Forecasts may be delayed.","link":"https://open-meteo.com/","severity":"warning","platforms":["android"],"minVersion":"1.0.0"}` | none |
| `forecast_models` | JSON | `{"default":"9001","mix":["9001"],"hidden":[]}` | default `9001` on Android and `3` on Apple, each provider's own models in the mix, no hidden models |
| `features` | JSON | `{"ventusMix":true,"providers":{"accuweather":true}}` | Ventus Mix and every provider on |
| `tuning` | JSON | `{"forecastFreshnessMinutes":30,"storedMaxAgeHours":24,"recentForecastsKept":20}` | as shown |
| `links` | JSON | `{"help":"https://ventus.ar/support/","models":"https://open-meteo.com/en/docs","playStore":"https://play.google.com/store/apps/details?id=org.forescoop.ventus","appStore":"https://apps.apple.com/app/id6799129931","website":"https://ventus.ar"}` | as shown |

Rules:
- `features.providers` turns a provider off with `false`; missing ones stay on.
  IDs: `metno`, `accuweather`, `weatherkit`, `pirateweather`, `stormglass`.
  `open-meteo` can't be turned off. The provider leaves Settings and the model
  list and gets no more requests. Its saved key and the person's choice stay.
  People who were using it see a short note once. Limit a flag to a platform,
  an app version or a share of people with Remote Config conditions.
- `forecast_models.mix` lists the models used until the person picks their own.
- `minimum_version` and `message_banner.platforms` use `android`, `ios` (also
  iPad), `macos`, `tvos` and `visionos`. Apple Watch shows no notices.
- `severity` is `info`, `warning` or `critical`. A banner needs a `title` or
  `text`; omitting `platforms` shows it on every platform.
- `forecast_models.default` uses the numeric model
  IDs in `OpenMeteoModel.kt` (for example, `9001` for GFS). Unknown default IDs
  fall back to the first available model. `skip` is parsed for compatibility
  but does not filter the current Open-Meteo requests.
- Versions are dotted numbers such as `1.0.0`. Links must use `https://`;
  `appStore` must be on `apps.apple.com`. `website` must not contain a username
  or password. The Wear OS app shows the built-in website address.
- Apple reads `models`, `appStore` and `website` from `links`.
- `forecastFreshnessMinutes` must be 5–240, `storedMaxAgeHours` 1–168, and
  `recentForecastsKept` 1–100.

The Android app no longer reads `windguru_api` or `windguru_fine_tune`; these
legacy parameters do not configure Open-Meteo requests. Do not put provider API
keys or credentials in Remote Config. See [Google Play release](play-store.md)
for the provider-terms and release checks.

`Android/app/google-services.json` is not committed. When it is absent, the app
uses bundled defaults and does not initialize Firebase Remote Config. CI may
restore it from `GOOGLE_SERVICES_JSON_BASE64` for a release build.
