# Firebase functions

`weatherKitToken` signs short-lived Apple WeatherKit REST tokens for the Android app. The `.p8` key stays in Secret Manager; the app only gets a JWT valid for one hour.

## One-time setup (owner)

1. Switch the `ventus-52c5b` Firebase project to the Blaze plan and add a budget alert in Google Cloud Billing.
2. In Apple Developer, Certificates, Identifiers & Profiles:
   - Identifiers: create a Services ID for WeatherKit (for example `ar.ventus.weatherkit`).
   - Keys: create a key with WeatherKit enabled and download the `.p8`. Note the Key ID and your Team ID.
3. Store the key as a secret, in your own terminal:
   ```sh
   cd Firebase
   firebase functions:secrets:set WEATHERKIT_PRIVATE_KEY --data-file <path to .p8>
   ```
   Then delete or lock away the downloaded `.p8`. Never commit it.
4. Create `Firebase/functions/.env.ventus-52c5b` locally (it is gitignored, don't commit it):
   ```
   WEATHERKIT_KEY_ID=<Key ID>
   WEATHERKIT_TEAM_ID=<Team ID>
   WEATHERKIT_SERVICE_ID=<Services ID>
   ```
5. Firebase console, App Check:
   - Register the Android app with the Play Integrity provider (add the app's SHA-256 signing certificates, including the Play App Signing one).
   - Enforce App Check for Cloud Functions.
   - For dev builds, add the debug token printed by the App Check debug provider under Manage debug tokens.
6. Deploy:
   ```sh
   cd Firebase && firebase deploy --only functions
   ```

## Android contract

- Callable `weatherKitToken`, region `us-central1`, via `Firebase.functions("us-central1").getHttpsCallable("weatherKitToken")`.
- Request: no data (`{}`).
- Response: `{ token: string, expiresAt: number }`, `expiresAt` in epoch seconds. Send `Authorization: Bearer <token>` to `https://weatherkit.apple.com/api/v1/...` and request a new token shortly before `expiresAt`.
- Requires a valid App Check token (Play Integrity, or a debug token in dev builds); without one the call fails with `UNAUTHENTICATED`. Missing configuration fails with `FAILED_PRECONDITION`.

## Development

```sh
cd Firebase/functions
npm ci
npm run build
npm test
```

Tests generate a throwaway P-256 key at runtime; no real key is needed.
