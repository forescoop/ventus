import { HttpsError, onCall } from "firebase-functions/v2/https";
import { defineSecret, defineString } from "firebase-functions/params";
import * as logger from "firebase-functions/logger";
import { MissingConfigError, TokenCache, WeatherKitConfig, WeatherKitToken } from "./token";

const WEATHERKIT_PRIVATE_KEY = defineSecret("WEATHERKIT_PRIVATE_KEY");
const WEATHERKIT_KEY_ID = defineString("WEATHERKIT_KEY_ID");
const WEATHERKIT_TEAM_ID = defineString("WEATHERKIT_TEAM_ID");
const WEATHERKIT_SERVICE_ID = defineString("WEATHERKIT_SERVICE_ID");

const cache = new TokenCache();

function readConfig(): WeatherKitConfig {
  return {
    privateKey: WEATHERKIT_PRIVATE_KEY.value() ?? "",
    keyId: WEATHERKIT_KEY_ID.value() ?? "",
    teamId: WEATHERKIT_TEAM_ID.value() ?? "",
    serviceId: WEATHERKIT_SERVICE_ID.value() ?? "",
  };
}

export function issueToken(tokens: TokenCache, config: WeatherKitConfig): WeatherKitToken {
  try {
    const { token, expiresAt } = tokens.get(config);
    return { token, expiresAt };
  } catch (error) {
    if (error instanceof MissingConfigError) {
      logger.error("WeatherKit token not configured", { missing: error.missing });
      throw new HttpsError("failed-precondition", "WeatherKit is not configured.");
    }
    const code = error instanceof Error && "code" in error ? String((error as { code: unknown }).code) : "unknown";
    logger.error("WeatherKit token signing failed", { code });
    throw new HttpsError("internal", "Could not issue a WeatherKit token.");
  }
}

export const weatherKitToken = onCall(
  {
    enforceAppCheck: true,
    consumeAppCheckToken: false,
    region: "us-central1",
    maxInstances: 3,
    secrets: [WEATHERKIT_PRIVATE_KEY],
  },
  () => issueToken(cache, readConfig()),
);
