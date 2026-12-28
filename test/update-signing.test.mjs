import test from "node:test";
import assert from "node:assert/strict";
import { canonicalUpdate } from "../scripts/update-signing.mjs";

const manifest = {
  appId: "com.fractalarena.app",
  channel: "production",
  version: "386.1",
  url: "https://github.com/Arthefacte/fractal-arena-mobile/releases/download/v386/bundle-386.1.zip",
  size: 41943040,
  checksum: "8057b337a2ec0d4915853f4668883cda570f43499e3fdf17e0a64fe0e83a685a",
};

test("publisher and Android use the same canonical statement", () => {
  assert.equal(canonicalUpdate(manifest), [
    "appId=com.fractalarena.app",
    "channel=production",
    "version=386.1",
    "url=https://github.com/Arthefacte/fractal-arena-mobile/releases/download/v386/bundle-386.1.zip",
    "size=41943040",
    "sha256=8057b337a2ec0d4915853f4668883cda570f43499e3fdf17e0a64fe0e83a685a",
    "",
  ].join("\n"));
});

test("publisher refuses metadata outside the production release boundary", () => {
  for (const changed of [
    { ...manifest, appId: "com.attacker.app" },
    { ...manifest, channel: "preview" },
    { ...manifest, url: "https://attacker.invalid/bundle-386.1.zip" },
    { ...manifest, url: "http://github.com/Arthefacte/fractal-arena-mobile/releases/download/v386/bundle-386.1.zip" },
    { ...manifest, size: 0 },
    { ...manifest, checksum: "a".repeat(64).toUpperCase() },
  ]) assert.throws(() => canonicalUpdate(changed));
});
