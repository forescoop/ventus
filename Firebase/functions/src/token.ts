import { createPrivateKey, sign } from "node:crypto";

export const TOKEN_LIFETIME_SECONDS = 3600;
export const REFRESH_MARGIN_SECONDS = 300;

export interface WeatherKitConfig {
  privateKey: string;
  keyId: string;
  teamId: string;
  serviceId: string;
}

export interface WeatherKitToken {
  token: string;
  expiresAt: number;
}

export type Clock = () => number;

export const systemClock: Clock = () => Math.floor(Date.now() / 1000);

export class MissingConfigError extends Error {
  readonly missing: string[];

  constructor(missing: string[]) {
    super(`Missing WeatherKit configuration: ${missing.join(", ")}`);
    this.name = "MissingConfigError";
    this.missing = missing;
  }
}

export function validateConfig(config: WeatherKitConfig): void {
  const names: Record<keyof WeatherKitConfig, string> = {
    privateKey: "WEATHERKIT_PRIVATE_KEY",
    keyId: "WEATHERKIT_KEY_ID",
    teamId: "WEATHERKIT_TEAM_ID",
    serviceId: "WEATHERKIT_SERVICE_ID",
  };
  const missing = (Object.keys(names) as (keyof WeatherKitConfig)[])
    .filter((key) => !config[key] || config[key].trim() === "")
    .map((key) => names[key]);
  if (missing.length > 0) {
    throw new MissingConfigError(missing);
  }
}

function base64url(value: Buffer | string): string {
  return Buffer.from(value).toString("base64url");
}

export function signToken(config: WeatherKitConfig, now: number): WeatherKitToken {
  validateConfig(config);
  const keyId = config.keyId.trim();
  const teamId = config.teamId.trim();
  const serviceId = config.serviceId.trim();
  const header = { alg: "ES256", kid: keyId, id: `${teamId}.${serviceId}` };
  const expiresAt = now + TOKEN_LIFETIME_SECONDS;
  const payload = { iss: teamId, iat: now, exp: expiresAt, sub: serviceId };
  const signingInput = `${base64url(JSON.stringify(header))}.${base64url(JSON.stringify(payload))}`;
  const key = createPrivateKey(config.privateKey.replace(/\\n/g, "\n"));
  const signature = sign("sha256", Buffer.from(signingInput), { key, dsaEncoding: "ieee-p1363" });
  return { token: `${signingInput}.${base64url(signature)}`, expiresAt };
}

export class TokenCache {
  private cached?: { fingerprint: string; value: WeatherKitToken };

  constructor(private readonly clock: Clock = systemClock) {}

  get(config: WeatherKitConfig): WeatherKitToken {
    const now = this.clock();
    const fingerprint = [config.keyId, config.teamId, config.serviceId, config.privateKey].join("\u0000");
    const cached = this.cached;
    if (cached && cached.fingerprint === fingerprint && cached.value.expiresAt - now > REFRESH_MARGIN_SECONDS) {
      return cached.value;
    }
    const value = signToken(config, now);
    this.cached = { fingerprint, value };
    return value;
  }
}
