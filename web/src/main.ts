import "./style.css";
import { startBackground } from "./background";
import { REGIONS, type Region } from "./regions";
import { AREAS_OF_LAW, collectLanguages, validate, type HelperSignup } from "./form";
import { supabase, supabaseConfigured, secretKeyRejected } from "./supabase";

startBackground();

const form = document.querySelector<HTMLFormElement>("#signup")!;
const formError = document.querySelector<HTMLElement>("#form-error")!;
const configError = document.querySelector<HTMLElement>("#config-error")!;
const submitButton = document.querySelector<HTMLButtonElement>("#submit")!;
const done = document.querySelector<HTMLElement>("#done")!;
const authorityInput = form.elements.namedItem("registering_authority") as HTMLInputElement;
const registrationLabel = document.querySelector<HTMLElement>("#registration-label")!;
const languagesBox = document.querySelector<HTMLElement>("#languages")!;
const languagesHint = document.querySelector<HTMLElement>("#languages-hint")!;
const otherLanguagesInput = form.elements.namedItem("other_languages") as HTMLInputElement;

function el(tag: string, props: Record<string, unknown> = {}, ...children: (Node | string)[]): HTMLElement {
  const node = Object.assign(document.createElement(tag), props);
  node.append(...children);
  return node;
}

// ---- render options -------------------------------------------------------
/** Switches the region-specific wording and language list; keeps languages the person already chose. */
function applyRegion(r: Region) {
  registrationLabel.textContent = r.registrationLabel;
  authorityInput.placeholder = r.authorityExample;

  const chosen = checkedValues("languages");
  languagesBox.replaceChildren(
    ...r.languages.map((l) =>
      el("label", { className: "check" },
        el("input", { type: "checkbox", name: "languages", value: l, checked: chosen.includes(l) }), " " + l)),
  );
  const notOffered = chosen.filter((l) => !r.languages.includes(l));
  if (notOffered.length) otherLanguagesInput.value = collectLanguages(notOffered, otherLanguagesInput.value).join(", ");
  languagesHint.hidden = true;
}

const regionsBox = document.querySelector("#regions")!;
for (const r of REGIONS) {
  const input = el("input", { type: "radio", name: "region", value: r.code, disabled: !r.enabled });
  input.addEventListener("change", () => applyRegion(r));
  regionsBox.append(
    el("label", { className: r.enabled ? "region" : "region disabled" },
      input,
      el("span", { className: "city" }, r.city),
      el("span", { className: "country" }, r.enabled ? r.country : "Coming soon"),
    ),
  );
}
const enabled = REGIONS.filter((r) => r.enabled);
if (enabled.length === 1) {
  form.querySelector<HTMLInputElement>(`input[name=region][value="${enabled[0].code}"]`)!.checked = true;
  applyRegion(enabled[0]);
}

const areasBox = document.querySelector("#areas")!;
for (const a of AREAS_OF_LAW) {
  areasBox.append(el("label", { className: "check" }, el("input", { type: "checkbox", name: "areas_of_law", value: a.value }), " " + a.label));
}

// ---- config check ---------------------------------------------------------
if (!supabaseConfigured) {
  configError.textContent = secretKeyRejected
    ? "web/.env.local contains a secret (service_role) key. Use the anon/public key only."
    : "Supabase is not configured: fill in web/.env.local (see .env.example) and restart the dev server.";
  configError.hidden = false;
  submitButton.disabled = true;
}

// ---- submit ---------------------------------------------------------------
function text(name: string): string {
  return ((form.elements.namedItem(name) as HTMLInputElement | null)?.value ?? "").trim();
}
function checkedValues(name: string): string[] {
  return [...form.querySelectorAll<HTMLInputElement>(`input[name="${name}"]:checked`)].map((i) => i.value);
}
function checked(name: string): boolean {
  return (form.elements.namedItem(name) as HTMLInputElement).checked;
}
function showError(message: string | null) {
  formError.textContent = message ?? "";
  formError.hidden = !message;
}
function showDone() {
  form.hidden = true;
  done.hidden = false;
  done.scrollIntoView();
}

function errorMessage(error: { code?: string; message?: string }): string {
  if (error.code === "23505") return "This email or registration number has already been signed up.";
  if (error.message?.startsWith("rate limit")) return "Too many sign-ups right now. Please try again later.";
  if (error.code === "42501") return "Sign-ups are not open for this region yet.";
  return "Something went wrong. Please check your details and try again.";
}

form.addEventListener("submit", async (event) => {
  event.preventDefault();
  showError(null);

  // Spam trap filled in: pretend it worked, send nothing.
  if (text("website")) return showDone();

  if (!checkedValues("region")[0]) return showError("Choose a region.");
  const proBono = checkedValues("pro_bono")[0];
  if (!proBono) return showError("Answer the pro bono question.");

  const signup: HelperSignup = {
    region: checkedValues("region")[0] ?? "",
    full_name: text("full_name"),
    firm: text("firm") || null,
    email: text("email"),
    phone: text("phone"),
    registration_number: text("registration_number"),
    registering_authority: text("registering_authority"),
    areas_of_law: checkedValues("areas_of_law"),
    pro_bono: proBono === "yes",
    languages: collectLanguages(checkedValues("languages"), text("other_languages")),
    consent_publish: checked("consent_publish"),
    privacy_accepted: checked("privacy_accepted"),
  };
  if (!REGIONS.some((r) => r.code === signup.region && r.enabled)) return showError("Choose a region that is open for sign-ups.");
  const invalid = validate(signup);
  if (invalid) return showError(invalid);
  if (!supabase) return;

  submitButton.disabled = true;
  submitButton.textContent = "Sending…";
  // No .select(): anonymous visitors may insert but never read the table back.
  const { error } = await supabase.from("helpers").insert(signup);
  submitButton.disabled = false;
  submitButton.textContent = "Sign up";
  if (error) return showError(errorMessage(error));
  showDone();
});
