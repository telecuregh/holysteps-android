#!/usr/bin/env node
// Encrypts a plaintext premium-content file into the format EncryptedAsset.kt reads:
//   [12-byte random nonce][AES-256-GCM ciphertext][16-byte tag]
// Key: CONTENT_KEY (64 hex chars, or 32 bytes base64) — the SAME value set on the server (content.ts).
//
//   CONTENT_KEY=<hex|base64> node scripts/encrypt-premium.mjs <in-plaintext> <out.enc>
//
// Run it for each premium file and write the .enc into app/src/main/assets/premium/. Re-run whenever the
// content changes. Keep CONTENT_KEY out of git (local.properties / a secret store), same as the signing key.
import { readFileSync, writeFileSync } from "node:fs";
import crypto from "node:crypto";

function parseKey(v) {
  const t = (v || "").trim();
  if (/^[0-9a-fA-F]{64}$/.test(t)) return Buffer.from(t, "hex");
  const b = Buffer.from(t, "base64");
  if (b.length === 32) return b;
  throw new Error("CONTENT_KEY must be 64 hex characters or 32 bytes base64.");
}

const [, , inPath, outPath] = process.argv;
if (!inPath || !outPath) { console.error("usage: CONTENT_KEY=... node encrypt-premium.mjs <in> <out.enc>"); process.exit(2); }
const key = parseKey(process.env.CONTENT_KEY);
const nonce = crypto.randomBytes(12);
const c = crypto.createCipheriv("aes-256-gcm", key, nonce);
const ct = Buffer.concat([c.update(readFileSync(inPath)), c.final()]);
writeFileSync(outPath, Buffer.concat([nonce, ct, c.getAuthTag()]));
console.log(`encrypted ${inPath} -> ${outPath} (${12 + ct.length + 16} bytes)`);
