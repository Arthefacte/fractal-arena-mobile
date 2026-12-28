import { execFileSync } from "node:child_process";
import { existsSync } from "node:fs";
import { homedir } from "node:os";
import { basename, join } from "node:path";

export const UPDATE_APP_ID = "com.fractalarena.app";
export const UPDATE_CHANNEL = "production";
const RELEASE_PREFIX = "/Arthefacte/fractal-arena-mobile/releases/download/";

function requireText(value, name) {
  if (typeof value !== "string" || value.length === 0) {
    throw new Error(name + " absent du manifeste de mise à jour");
  }
  return value;
}

export function canonicalUpdate(update) {
  const appId = requireText(update.appId, "appId");
  const channel = requireText(update.channel, "channel");
  const version = requireText(String(update.version), "version");
  const url = requireText(update.url, "url");
  const size = requireText(String(update.size), "size");
  const checksum = requireText(update.checksum, "checksum");

  if (appId !== UPDATE_APP_ID || channel !== UPDATE_CHANNEL) throw new Error("cible de mise à jour inconnue");
  if (!/^\d+(?:\.\d+)*$/.test(version)) throw new Error("version de mise à jour invalide");
  if (!/^[1-9]\d*$/.test(size) || !Number.isSafeInteger(Number(size))) throw new Error("taille de mise à jour invalide");
  if (!/^[a-f0-9]{64}$/.test(checksum)) throw new Error("SHA-256 de mise à jour invalide");

  const parsed = new URL(url);
  const expectedPath = RELEASE_PREFIX + "v" + version.split(".")[0] + "/bundle-" + version + ".zip";
  if (parsed.protocol !== "https:" || parsed.hostname !== "github.com" || parsed.port ||
      parsed.username || parsed.password || parsed.search || parsed.hash || parsed.pathname !== expectedPath ||
      basename(parsed.pathname) !== "bundle-" + version + ".zip") {
    throw new Error("URL de mise à jour non approuvée");
  }

  return [
    "appId=" + appId,
    "channel=" + channel,
    "version=" + version,
    "url=" + url,
    "size=" + size,
    "sha256=" + checksum,
    "",
  ].join("\n");
}

export function signCanonicalUpdate(statement) {
  const properties = process.env.FA_KEYSTORE_PROPS || join(homedir(), ".fa-secrets", "android", "keystore.properties");
  if (!existsSync(properties)) {
    throw new Error("Clé de publication absente : " + properties + " — signer le manifeste exige la clé de release Android");
  }
  const signature = execFileSync("java", [join(import.meta.dirname, "SignUpdate.java"), properties], {
    input: statement,
    encoding: "utf8",
    stdio: ["pipe", "pipe", "inherit"],
  }).trim();
  if (!/^[A-Za-z0-9+/]+={0,2}$/.test(signature)) throw new Error("signature de mise à jour invalide produite par Java");
  return signature;
}
