// Browser side of the app's LegalAdviceEnvelope (app/.../journal/legaladvice/LegalAdviceEnvelope.kt).
// Format, from the Kotlin code:
//   wrappedKey = RSA-OAEP(SHA-256, MGF1-SHA-256) of a random 32-byte AES key, base64
//   ciphertext = 12-byte IV || AES-256-GCM ciphertext || 16-byte tag, base64
// Uses only WebCrypto (browsers and Node have the same API), no libraries.

const RSA = { name: "RSA-OAEP", hash: "SHA-256" } as const;
const IV_BYTES = 12;

export interface Sealed {
  ciphertextBase64: string;
  wrappedKeyBase64: string;
}

export function fromBase64(b64: string): Uint8Array<ArrayBuffer> {
  const bin = atob(b64);
  const out = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i++) out[i] = bin.charCodeAt(i);
  return out;
}

export function toBase64(bytes: ArrayBuffer | Uint8Array): string {
  const u8 = bytes instanceof Uint8Array ? bytes : new Uint8Array(bytes);
  let bin = "";
  for (let i = 0; i < u8.length; i += 0x8000) bin += String.fromCharCode(...u8.subarray(i, i + 0x8000));
  return btoa(bin);
}

/** A new lawyer key pair. The private key is not extractable: it can be stored (IndexedDB) and
 *  used, but its bytes can never be read out of the browser. */
export async function generateLawyerKeyPair(extractablePrivate = false): Promise<CryptoKeyPair> {
  return crypto.subtle.generateKey(
    { ...RSA, modulusLength: 2048, publicExponent: new Uint8Array([1, 0, 1]) },
    extractablePrivate,
    ["encrypt", "decrypt"],
  ) as Promise<CryptoKeyPair>;
}

/** The public key as base64 SPKI (X.509 SubjectPublicKeyInfo), which Kotlin reads with
 *  KeyFactory.getInstance("RSA").generatePublic(X509EncodedKeySpec(bytes)). */
export async function exportPublicKey(key: CryptoKey): Promise<string> {
  return toBase64(await crypto.subtle.exportKey("spki", key));
}

/** AES-256-GCM with the Kotlin AesGcmCrypto layout: IV || ciphertext || tag. */
export async function aesGcmDecrypt(rawKey: Uint8Array<ArrayBuffer>, data: Uint8Array<ArrayBuffer>): Promise<Uint8Array> {
  const key = await crypto.subtle.importKey("raw", rawKey, "AES-GCM", false, ["decrypt"]);
  const plain = await crypto.subtle.decrypt(
    { name: "AES-GCM", iv: data.subarray(0, IV_BYTES), tagLength: 128 },
    key,
    data.subarray(IV_BYTES),
  );
  return new Uint8Array(plain);
}

export async function aesGcmEncrypt(rawKey: Uint8Array<ArrayBuffer>, plain: Uint8Array<ArrayBuffer>): Promise<Uint8Array> {
  const key = await crypto.subtle.importKey("raw", rawKey, "AES-GCM", false, ["encrypt"]);
  const iv = crypto.getRandomValues(new Uint8Array(IV_BYTES));
  const ct = new Uint8Array(await crypto.subtle.encrypt({ name: "AES-GCM", iv, tagLength: 128 }, key, plain));
  const out = new Uint8Array(IV_BYTES + ct.length);
  out.set(iv, 0);
  out.set(ct, IV_BYTES);
  return out;
}

/** Opens what LegalAdviceEnvelope.seal() produced, with the lawyer's private key. */
export async function openEnvelope(sealed: Sealed, privateKey: CryptoKey): Promise<string> {
  const aesKey = new Uint8Array(
    await crypto.subtle.decrypt(RSA, privateKey, fromBase64(sealed.wrappedKeyBase64)),
  );
  const plain = await aesGcmDecrypt(aesKey, fromBase64(sealed.ciphertextBase64));
  return new TextDecoder().decode(plain);
}
