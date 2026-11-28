// Milestone 0, Node half (WebCrypto, same API as the browser).
//   node crypto-check/node-check.mjs keygen   -> writes out/public.json (+ test-only private key)
//   node crypto-check/node-check.mjs decrypt  -> opens out/sealed.json written by the Kotlin test
//   node crypto-check/node-check.mjs reply    -> encrypts a reply for the Kotlin test to open
// Test keys only; out/ is git-ignored.
import { mkdirSync, readFileSync, writeFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";
import { aesGcmEncrypt, exportPublicKey, fromBase64, generateLawyerKeyPair, openEnvelope, toBase64 } from "../src/lawyer/envelope.ts";

const out = join(dirname(fileURLToPath(import.meta.url)), "out");
mkdirSync(out, { recursive: true });
const mode = process.argv[2];

if (mode === "keygen") {
  const pair = await generateLawyerKeyPair(true); // extractable only so the browser check can reuse it
  writeFileSync(join(out, "public.json"), JSON.stringify({ spkiBase64: await exportPublicKey(pair.publicKey) }));
  const pkcs8 = await crypto.subtle.exportKey("pkcs8", pair.privateKey);
  writeFileSync(join(out, "test-private.json"), JSON.stringify({ pkcs8Base64: toBase64(pkcs8) }));
  console.log("keygen: wrote out/public.json");
} else if (mode === "decrypt") {
  const sealed = JSON.parse(readFileSync(join(out, "sealed.json"), "utf8"));
  const { pkcs8Base64 } = JSON.parse(readFileSync(join(out, "test-private.json"), "utf8"));
  const priv = await crypto.subtle.importKey("pkcs8", Buffer.from(pkcs8Base64, "base64"), { name: "RSA-OAEP", hash: "SHA-256" }, false, ["decrypt"]);
  const text = await openEnvelope(sealed, priv);
  const ok = text === sealed.expectedPlaintext;
  console.log(`decrypt: ${ok ? "MATCH" : "MISMATCH"} -> ${JSON.stringify(text)}`);
  process.exit(ok ? 0 : 1);
} else if (mode === "reply") {
  // browser -> Kotlin: encrypt a reply with the reply key the Kotlin test put in sealed.json
  const { replyKeyBase64 } = JSON.parse(readFileSync(join(out, "sealed.json"), "utf8"));
  const reply = { documentsWell: "Fake reply: the dates are clear. Ümlaut 🌸" };
  const ct = await aesGcmEncrypt(fromBase64(replyKeyBase64), new TextEncoder().encode(JSON.stringify(reply)));
  writeFileSync(join(out, "reply.json"), JSON.stringify({ replyKeyBase64, replyCiphertextBase64: toBase64(ct), expectedDocumentsWell: reply.documentsWell }));
  console.log("reply: wrote out/reply.json");
} else {
  console.error("usage: keygen | decrypt | reply");
  process.exit(2);
}
