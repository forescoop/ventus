import assert from "node:assert/strict";
import { afterEach, test } from "node:test";
import { HttpsError } from "firebase-functions/v2/https";
import { issueToken, weatherKitToken } from "../src/index";
import { TokenCache } from "../src/token";
import { captureOutput, config, decode, throwawayKey, verifies } from "./helpers";

const NAMES = ["WEATHERKIT_PRIVATE_KEY", "WEATHERKIT_KEY_ID", "WEATHERKIT_TEAM_ID", "WEATHERKIT_SERVICE_ID"];

function setEnv(values: Record<string, string>): void {
  NAMES.forEach((name) => delete process.env[name]);
  Object.assign(process.env, values);
}

function call(): ReturnType<typeof captureOutput> {
  const request = { data: {}, rawRequest: {}, acceptsStreaming: false } as unknown as Parameters<typeof weatherKitToken.run>[0];
  return captureOutput(() => weatherKitToken.run(request));
}

afterEach(() => setEnv({}));

test("callable returns a verifiable token and its expiry", async () => {
  const { privateKey, publicKey } = throwawayKey();
  setEnv({
    WEATHERKIT_PRIVATE_KEY: privateKey,
    WEATHERKIT_KEY_ID: "KEY1234567",
    WEATHERKIT_TEAM_ID: "TEAM123456",
    WEATHERKIT_SERVICE_ID: "ar.ventus.weatherkit",
  });
  const { result, error } = await call();
  assert.equal(error, undefined);
  const { token, expiresAt } = result as { token: string; expiresAt: number };
  assert.deepEqual(Object.keys(result as object).sort(), ["expiresAt", "token"]);
  assert.ok(verifies(token, publicKey));
  assert.equal(decode(token).payload.exp, expiresAt);
  assert.ok(Math.abs(expiresAt - Math.floor(Date.now() / 1000) - 3600) <= 5);
});

test("callable throws failed-precondition when params are missing", async () => {
  setEnv({ WEATHERKIT_KEY_ID: "KEY1234567" });
  const { error, output } = await call();
  assert.ok(error instanceof HttpsError);
  assert.equal((error as HttpsError).code, "failed-precondition");
  assert.match(output, /WEATHERKIT_PRIVATE_KEY/);
  assert.doesNotMatch(output, /KEY1234567/);
});

test("the key and the token never appear in logs", async () => {
  const { privateKey } = throwawayKey();
  const cache = new TokenCache(() => 1_800_000_000);
  const ok = await captureOutput(() => issueToken(cache, config(privateKey)));
  const token = (ok.result as { token: string }).token;
  const broken = await captureOutput(() =>
    issueToken(new TokenCache(), { ...config(privateKey), privateKey: privateKey.replace(/[A-Za-z]/, "!") }),
  );
  assert.ok(broken.error instanceof HttpsError);
  assert.equal((broken.error as HttpsError).code, "internal");
  assert.match(broken.output, /signing failed/);
  const logs = ok.output + broken.output;
  const body = privateKey.split("\n").slice(1, -2).join("");
  for (const secret of [token, ...token.split("."), body, ...privateKey.split("\n").slice(1, -2)]) {
    assert.ok(!logs.includes(secret));
  }
});

test("requests without an App Check token are rejected", async () => {
  const { privateKey } = throwawayKey();
  setEnv({
    WEATHERKIT_PRIVATE_KEY: privateKey,
    WEATHERKIT_KEY_ID: "KEY1234567",
    WEATHERKIT_TEAM_ID: "TEAM123456",
    WEATHERKIT_SERVICE_ID: "ar.ventus.weatherkit",
  });
  const headers: Record<string, string> = { "content-type": "application/json" };
  const sent: { status?: number; body?: unknown } = {};
  const req = {
    method: "POST",
    headers,
    body: { data: {} },
    header: (name: string) => headers[name.toLowerCase()],
    get: (name: string) => headers[name.toLowerCase()],
  };
  const res = {
    statusCode: 200,
    status(code: number) {
      this.statusCode = code;
      return this;
    },
    setHeader() {},
    getHeader() {
      return undefined;
    },
    set() {
      return this;
    },
    on() {},
    end() {},
    send(body: unknown) {
      sent.status = this.statusCode;
      sent.body = body;
    },
  };
  const { output } = await captureOutput(() =>
    (weatherKitToken as unknown as (req: unknown, res: unknown) => Promise<void>)(req, res),
  );
  assert.equal(sent.status, 401);
  assert.deepEqual(sent.body, { error: { message: "Unauthenticated", status: "UNAUTHENTICATED" } });
  assert.doesNotMatch(output, /eyJ/);
});
