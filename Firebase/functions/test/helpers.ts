import { generateKeyPairSync, KeyObject, verify } from "node:crypto";
import { WeatherKitConfig } from "../src/token";

export function throwawayKey(): { privateKey: string; publicKey: KeyObject } {
  const { privateKey, publicKey } = generateKeyPairSync("ec", { namedCurve: "P-256" });
  return { privateKey: privateKey.export({ type: "pkcs8", format: "pem" }).toString(), publicKey };
}

export function config(privateKey: string): WeatherKitConfig {
  return { privateKey, keyId: "KEY1234567", teamId: "TEAM123456", serviceId: "ar.ventus.weatherkit" };
}

export function decode(token: string): { header: Record<string, unknown>; payload: Record<string, unknown> } {
  const [header, payload] = token.split(".");
  return {
    header: JSON.parse(Buffer.from(header, "base64url").toString()),
    payload: JSON.parse(Buffer.from(payload, "base64url").toString()),
  };
}

export function verifies(token: string, publicKey: KeyObject): boolean {
  const [header, payload, signature] = token.split(".");
  return verify(
    "sha256",
    Buffer.from(`${header}.${payload}`),
    { key: publicKey, dsaEncoding: "ieee-p1363" },
    Buffer.from(signature, "base64url"),
  );
}

export async function captureOutput<T>(body: () => T | Promise<T>): Promise<{ result?: T; error?: unknown; output: string }> {
  const chunks: string[] = [];
  const stdout = process.stdout.write.bind(process.stdout);
  const stderr = process.stderr.write.bind(process.stderr);
  const methods = ["log", "info", "warn", "error", "debug"] as const;
  const originals = methods.map((name) => console[name]);
  const record = (chunk: unknown) => {
    chunks.push(String(chunk));
    return true;
  };
  process.stdout.write = record as typeof process.stdout.write;
  process.stderr.write = record as typeof process.stderr.write;
  methods.forEach((name) => {
    console[name] = (...args: unknown[]) => {
      chunks.push(args.map(String).join(" "));
    };
  });
  try {
    const result = await body();
    return { result, output: chunks.join("") };
  } catch (error) {
    return { error, output: chunks.join("") };
  } finally {
    process.stdout.write = stdout;
    process.stderr.write = stderr;
    methods.forEach((name, index) => {
      console[name] = originals[index];
    });
  }
}
