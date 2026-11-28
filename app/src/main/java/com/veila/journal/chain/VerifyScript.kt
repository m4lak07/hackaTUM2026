package com.veila.journal.chain

/**
 * The standalone verification script bundled into every export, as plain text - edit it here,
 * not in the zip. Reimplements canonicalBytes()'s exact byte layout independently in Python so
 * the chain check needs zero trust in this app and zero dependencies to run.
 */
object VerifyScript {
    val PYTHON_SOURCE = """#!/usr/bin/env python3
'''Standalone verification for a Veila tamper-evident journal export.

Run this after extracting the export package (after decrypting it with the
passphrase you were given separately, by a different channel than the file
itself):

    python3 verify.py

With no setup at all, this checks the hash chain: that every record's stored
hash matches its own content, and that each record correctly links to the
one before it. Any break is reported with the exact entry and reason.

For the stronger check too - that each record's ECDSA signature actually
verifies against signing_public_key.pem - install one common library first:

    pip install cryptography

This script does NOT re-verify the RFC 3161 timestamp tokens' own signature
chain (that needs a dedicated ASN.1/CMS library); it only reports whether a
timestamp token is present for each entry. Treat "time confirmed" as resting
on this app's own verification at save time, not re-proven here.

This shows an entry existed at its confirmed time and has not changed since.
It does not prove what happened or who made it. This is legal information,
not legal advice.
'''
import base64
import hashlib
import json
import sys


def canonical_bytes(r):
    lines = [
        r["id"], r["type"], r["source"], r["deviceTimeIso"], r["utcTimeIso"], r["appVersion"],
        r.get("prevRecordHash") or "",
        ",".join(f["sha256"] for f in r["files"]),
        ";".join("%s=%s" % (k, v) for k, v in sorted(r.get("metadata", {}).items())),
        r.get("refersTo") or "",
    ]
    return "\n".join(lines).encode("utf-8")


def verify_chain(records):
    prev_hash = None
    for i, r in enumerate(records):
        recomputed = hashlib.sha256(canonical_bytes(r)).hexdigest()
        if recomputed != r["recordHash"]:
            return False, i, r["id"], "stored hash does not match its own content"
        if r.get("prevRecordHash") != prev_hash:
            return False, i, r["id"], "does not chain from the previous entry - removed, reordered, or inserted"
        prev_hash = r["recordHash"]
    return True, -1, None, None


def verify_signatures(records):
    try:
        from cryptography.exceptions import InvalidSignature
        from cryptography.hazmat.primitives import hashes, serialization
        from cryptography.hazmat.primitives.asymmetric import ec
    except ImportError:
        print("cryptography not installed - skipping signature checks (pip install cryptography)")
        return
    with open("signing_public_key.pem", "rb") as f:
        public_key = serialization.load_pem_public_key(f.read())
    for r in records:
        signature = base64.b64decode(r["signatureBase64"])
        try:
            public_key.verify(signature, r["recordHash"].encode("utf-8"), ec.ECDSA(hashes.SHA256()))
            print("  %s: signature OK" % r["id"])
        except InvalidSignature:
            print("  %s: SIGNATURE DOES NOT VERIFY" % r["id"])


def main():
    with open("manifest.json", "r", encoding="utf-8") as f:
        records = json.load(f)

    ok, index, entry_id, reason = verify_chain(records)
    if ok:
        print("Chain OK: %d records, all hashes and links verify." % len(records))
    else:
        print("CHAIN BROKEN at position %d, entry %s: %s" % (index, entry_id, reason))

    print()
    print("Signature checks:")
    verify_signatures(records)

    print()
    print("Timestamp tokens (presence only - not re-verified here):")
    for r in records:
        has_ts = any(
            x.get("refersTo") == r["id"] and x.get("metadata", {}).get("kind") == "timestamp"
            for x in records
        )
        print("  %s: %s" % (r["id"], "present" if has_ts else "MISSING / still pending"))

    sys.exit(0 if ok else 1)


if __name__ == "__main__":
    main()
"""
}
