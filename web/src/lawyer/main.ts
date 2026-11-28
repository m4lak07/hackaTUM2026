// The lawyer's case page: sign in (Supabase Auth, account created by the Veila team), keep a
// private key in this browser only, read cases encrypted for it, and save an encrypted reply.
// Everything from a case is shown with textContent only, never as HTML.
import "../style.css";
import "./lawyer.css";
import { createClient, type Session } from "@supabase/supabase-js";
import { supabaseKey, supabaseUrl, secretKeyRejected } from "../supabase";
import { aesGcmEncrypt, exportPublicKey, fromBase64, generateLawyerKeyPair, openEnvelope, toBase64 } from "./envelope";
import { loadKey, saveKey } from "./keystore";

interface CaseRow {
  id: string;
  case_code: string;
  key_id: string;
  ciphertext: string;
  wrapped_key: string;
  created_at: string;
  reply_ciphertext: string | null;
  replied_at: string | null;
}
interface EntryPayload {
  type: string;
  deviceTimeIso: string;
  metadata: Record<string, string>;
  text?: string | null;
  filesLeftOut?: number;
}
interface CasePayload {
  entries: EntryPayload[];
  question: string | null;
  conflictNames: string | null;
  senderName?: string | null;
  replyKeyBase64?: string | null;
}

const $ = <T extends HTMLElement>(sel: string) => document.querySelector<T>(sel)!;
const status = $("#status");
const sections = { signin: $("#signin"), setup: $("#setup"), cases: $("#cases"), case: $("#case") };
const signoutButton = $<HTMLButtonElement>("#signout");

function show(name: keyof typeof sections | null) {
  for (const [k, el] of Object.entries(sections)) el.hidden = k !== name;
  signoutButton.hidden = name === "signin" || name === null;
}
function say(message: string | null) {
  status.textContent = message ?? "";
  status.hidden = !message;
}
function el(tag: string, text?: string, className?: string): HTMLElement {
  const node = document.createElement(tag);
  if (text != null) node.textContent = text;
  if (className) node.className = className;
  return node;
}
const when = (iso: string) => new Date(iso).toLocaleString(undefined, { dateStyle: "medium", timeStyle: "short" });

if (!supabaseUrl || !supabaseKey) {
  say(secretKeyRejected ? "web/.env.local contains a secret key. Use the publishable key only." : "Supabase is not configured (web/.env.local).");
  throw new Error("not configured");
}
// Own client: unlike the sign-up page, the lawyer stays signed in on this browser.
const db = createClient(supabaseUrl, supabaseKey, { auth: { persistSession: true, storageKey: "veila-lawyer-auth" } });

let session: Session | null = null;
let myKey: Awaited<ReturnType<typeof loadKey>> = null;
let openCase: { row: CaseRow; payload: CasePayload } | null = null;

// ---- sign in --------------------------------------------------------------
$("#signin").addEventListener("submit", async (e) => {
  e.preventDefault();
  say(null);
  const form = e.target as HTMLFormElement;
  const email = (form.elements.namedItem("email") as HTMLInputElement).value.trim();
  const passwordInput = form.elements.namedItem("password") as HTMLInputElement;
  const { data, error } = await db.auth.signInWithPassword({ email, password: passwordInput.value });
  passwordInput.value = "";
  if (error || !data.session) return say("Sign-in failed. Check the email and password.");
  session = data.session;
  await afterSignIn();
});

signoutButton.addEventListener("click", async () => {
  await db.auth.signOut();
  session = null;
  myKey = null;
  openCase = null;
  say(null);
  show("signin");
});

async function afterSignIn() {
  myKey = await loadKey(session!.user.id);
  if (!myKey) return show("setup");
  await loadCases();
}

// ---- key for this browser ---------------------------------------------------
$("#create-key").addEventListener("click", async () => {
  say(null);
  const pair = await generateLawyerKeyPair(false); // private key not extractable
  const spki = await exportPublicKey(pair.publicKey);
  const { data, error } = await db
    .from("lawyer_keys")
    .insert({ lawyer_id: session!.user.id, spki })
    .select("id")
    .single();
  if (error || !data) return say("Couldn't publish the key. Is this account listed as a lawyer?");
  myKey = { userId: session!.user.id, keyId: data.id as string, spkiBase64: spki, privateKey: pair.privateKey };
  await saveKey(myKey);
  await loadCases();
});

// ---- cases ------------------------------------------------------------------
async function loadCases() {
  say(null);
  const { data, error } = await db
    .from("cases")
    .select("id, case_code, key_id, ciphertext, wrapped_key, created_at, reply_ciphertext, replied_at")
    .order("created_at", { ascending: false });
  if (error) return say("Couldn't load cases.");
  const rows = (data ?? []) as CaseRow[];
  const list = $("#case-list");
  list.replaceChildren();
  $("#cases-hint").textContent = rows.length ? "" : "No cases yet.";
  for (const row of rows) {
    const mine = row.key_id === myKey!.keyId;
    const item = el("button", undefined, "case-item");
    (item as HTMLButtonElement).type = "button";
    item.append(
      el("span", row.case_code, "case-code"),
      el("span", `${when(row.created_at)} · ${row.replied_at ? "replied" : "no reply yet"}`, "case-meta"),
    );
    if (!mine) {
      item.append(el("span", "Encrypted for a key from another browser; it can't be opened here.", "case-meta"));
      (item as HTMLButtonElement).disabled = true;
    } else {
      item.addEventListener("click", () => openOne(row));
    }
    list.append(item);
  }
  show("cases");
}
$("#refresh").addEventListener("click", loadCases);

const TYPE_LABEL: Record<string, string> = { NOTE: "Note", IMPORT: "Imported message", PHOTO: "Photo", AUDIO: "Audio recording", MEDICAL: "Medical exam" };
const META_LABEL: Record<string, string> = { where: "Where", who: "Who was there", examWhen: "Exam when", examPlace: "Exam where", region: "Place" };

async function openOne(row: CaseRow) {
  say(null);
  let payload: CasePayload;
  try {
    payload = JSON.parse(await openEnvelope({ ciphertextBase64: row.ciphertext, wrappedKeyBase64: row.wrapped_key }, myKey!.privateKey));
  } catch {
    return say("This case couldn't be decrypted with this browser's key.");
  }
  openCase = { row, payload };
  $("#case-title").textContent = `Case ${row.case_code}`;
  const body = $("#case-body");
  body.replaceChildren(
    el("p", `Received ${when(row.created_at)}`, "hint"),
    el("p", payload.senderName ? `Name given: ${payload.senderName}` : "No name given."),
  );
  if (payload.question) body.append(el("h3", "Question"), el("p", payload.question, "case-text"));
  if (payload.conflictNames) body.append(el("h3", "Names for the conflict check"), el("p", payload.conflictNames, "case-text"));
  body.append(el("h3", `Entries (${payload.entries.length})`));
  for (const entry of payload.entries) {
    const box = el("div", undefined, "entry");
    box.append(el("p", `${TYPE_LABEL[entry.type] ?? entry.type} · ${when(entry.deviceTimeIso)}`, "entry-head"));
    for (const [k, v] of Object.entries(entry.metadata ?? {})) box.append(el("p", `${META_LABEL[k] ?? k}: ${v}`, "hint"));
    if (entry.text) box.append(el("p", entry.text, "case-text"));
    if (entry.filesLeftOut) box.append(el("p", `${entry.filesLeftOut} photo(s), recording(s) or file(s) not included (text-only case).`, "hint"));
    body.append(box);
  }
  const form = $<HTMLFormElement>("#reply");
  form.reset();
  $("#reply-state").textContent = row.replied_at ? `A reply was saved ${when(row.replied_at)}. Saving again replaces it.` : "";
  $<HTMLButtonElement>("#send-reply").disabled = !payload.replyKeyBase64;
  if (!payload.replyKeyBase64) $("#reply-state").textContent = "This case has no reply key, so no reply can be sent.";
  show("case");
  window.scrollTo(0, 0);
}

$("#back").addEventListener("click", () => { openCase = null; loadCases(); });

$("#reply").addEventListener("submit", async (e) => {
  e.preventDefault();
  if (!openCase?.payload.replyKeyBase64) return;
  const form = e.target as HTMLFormElement;
  const field = (n: string) => (form.elements.namedItem(n) as HTMLTextAreaElement).value.trim();
  const reply = {
    documentsWell: field("documentsWell"),
    missingOrUnclear: field("missingOrUnclear"),
    nextSteps: field("nextSteps"),
    expectedOutcome: field("expectedOutcome"),
    furtherHelp: field("furtherHelp"),
  };
  if (!Object.values(reply).some(Boolean)) return say("Write at least one part of the reply.");
  say(null);
  const ct = await aesGcmEncrypt(fromBase64(openCase.payload.replyKeyBase64), new TextEncoder().encode(JSON.stringify(reply)));
  const { error } = await db.from("cases").update({ reply_ciphertext: toBase64(ct) }).eq("id", openCase.row.id);
  if (error) return say("Couldn't save the reply.");
  $("#reply-state").textContent = "Encrypted reply saved. The person can now fetch it with “Check for reply”.";
});

// ---- start ------------------------------------------------------------------
show(null);
db.auth.getSession().then(async ({ data }) => {
  session = data.session;
  if (session) await afterSignIn();
  else show("signin");
});
