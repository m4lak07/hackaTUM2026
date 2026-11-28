// Keeps the lawyer's private key in this browser only (IndexedDB). The key is a non-extractable
// CryptoKey: the browser can use it to decrypt, but its bytes can never be read or exported.
// Clearing this site's data deletes it, and then cases encrypted for it can't be opened any more.

const DB = "veila-lawyer";
const STORE = "keys";

interface StoredKey {
  userId: string;
  keyId: string;
  spkiBase64: string;
  privateKey: CryptoKey;
}

function open(): Promise<IDBDatabase> {
  return new Promise((resolveDb, reject) => {
    const req = indexedDB.open(DB, 1);
    req.onupgradeneeded = () => req.result.createObjectStore(STORE, { keyPath: "userId" });
    req.onsuccess = () => resolveDb(req.result);
    req.onerror = () => reject(req.error);
  });
}

export async function loadKey(userId: string): Promise<StoredKey | null> {
  const db = await open();
  return new Promise((resolveKey, reject) => {
    const req = db.transaction(STORE).objectStore(STORE).get(userId);
    req.onsuccess = () => resolveKey((req.result as StoredKey | undefined) ?? null);
    req.onerror = () => reject(req.error);
  });
}

export async function saveKey(key: StoredKey): Promise<void> {
  const db = await open();
  return new Promise((done, reject) => {
    const tx = db.transaction(STORE, "readwrite");
    tx.objectStore(STORE).put(key);
    tx.oncomplete = () => done();
    tx.onerror = () => reject(tx.error);
  });
}
