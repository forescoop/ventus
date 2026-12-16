import assert from "node:assert/strict";
import { test } from "node:test";
import {
  MissingConfigError,
  REFRESH_MARGIN_SECONDS,
  TOKEN_LIFETIME_SECONDS,
  TokenCache,
  signToken,
} from "../src/token";
import { config, decode, throwawayKey, verifies } from "./helpers";

const NOW = 1_800_000_000;

test("header and payload follow the WeatherKit REST format", () => {
  const { privateKey } = throwawayKey();
  const { token, expiresAt } = signToken(config(privateKey), NOW);
  const { header, payload } = decode(token);
  assert.deepEqual(header, { alg: "ES256", kid: "KEY1234567", id: "TEAM123456.ar.ventus.weatherkit" });
  assert.deepEqual(payload, { iss: "TEAM123456", iat: NOW, exp: NOW + 3600, sub: "ar.ventus.weatherkit" });
  assert.equal(Number(payload.exp) - Number(payload.iat), 3600);
  assert.equal(TOKEN_LIFETIME_SECONDS, 3600);
  assert.equal(expiresAt, NOW + 3600);
});

test("signature verifies with the public key", () => {
  const { privateKey, publicKey } = throwawayKey();
  const { token } = signToken(config(privateKey), NOW);
  assert.equal(token.split(".").length, 3);
  assert.equal(Buffer.from(token.split(".")[2], "base64url").length, 64);
  assert.ok(verifies(token, publicKey));
  assert.ok(!verifies(token, throwawayKey().publicKey));
});

test("cache reuses the token while more than five minutes remain", () => {
  const { privateKey } = throwawayKey();
  let now = NOW;
  const cache = new TokenCache(() => now);
  const first = cache.get(config(privateKey));
  now = NOW + TOKEN_LIFETIME_SECONDS - REFRESH_MARGIN_SECONDS - 1;
  assert.equal(cache.get(config(privateKey)), first);
});

test("cache refreshes the token near expiry", () => {
  const { privateKey } = throwawayKey();
  let now = NOW;
  const cache = new TokenCache(() => now);
  const first = cache.get(config(privateKey));
  now = NOW + TOKEN_LIFETIME_SECONDS - REFRESH_MARGIN_SECONDS;
  const second = cache.get(config(privateKey));
  assert.notEqual(second.token, first.token);
  assert.equal(second.expiresAt, now + TOKEN_LIFETIME_SECONDS);
  assert.equal(decode(second.token).payload.iat, now);
});

test("cache refreshes when the configuration changes", () => {
  const { privateKey } = throwawayKey();
  const cache = new TokenCache(() => NOW);
  const first = cache.get(config(privateKey));
  const second = cache.get({ ...config(privateKey), keyId: "OTHERKEY00" });
  assert.notEqual(second.token, first.token);
  assert.equal(decode(second.token).header.kid, "OTHERKEY00");
});

test("missing params are reported by name", () => {
  const empty = { privateKey: "", keyId: " ", teamId: "TEAM123456", serviceId: "" };
  assert.throws(
    () => signToken(empty, NOW),
    (error: unknown) =>
      error instanceof MissingConfigError &&
      error.missing.join(",") === "WEATHERKIT_PRIVATE_KEY,WEATHERKIT_KEY_ID,WEATHERKIT_SERVICE_ID",
  );
});
