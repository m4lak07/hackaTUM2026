// Field options and limits. Keep in sync with the check constraints in supabase/schema.sql.
export const AREAS_OF_LAW: { value: string; label: string }[] = [
  { value: "family", label: "Family law (divorce, custody)" },
  { value: "criminal", label: "Criminal law" },
  { value: "protection_orders", label: "Protection orders" },
  { value: "victim_support", label: "Representing victims in criminal cases" },
  { value: "immigration", label: "Immigration and residence" },
  { value: "tenancy", label: "Tenancy and housing" },
  { value: "employment", label: "Employment law" },
  { value: "social_benefits", label: "Social benefits" },
];

export const LANGUAGES = ["German", "English", "Turkish", "Arabic", "Russian", "Ukrainian", "Polish", "French", "Spanish", "Italian"];

export const LIMITS = {
  fullName: 120,
  firm: 160,
  email: 254,
  phone: 40,
  registrationNumber: 60,
  registeringAuthority: 160,
  language: 40,
  maxLanguages: 10,
};

export interface HelperSignup {
  region: string;
  full_name: string;
  firm: string | null;
  email: string;
  phone: string;
  registration_number: string;
  registering_authority: string;
  areas_of_law: string[];
  pro_bono: boolean;
  languages: string[];
  consent_publish: boolean;
  privacy_accepted: boolean;
}

export const PHONE_PATTERN = /^[0-9 +()./-]+$/;

/** Turns the checked languages plus the free-text "other" field into a clean, de-duplicated list. */
export function collectLanguages(checked: string[], other: string): string[] {
  const extra = other.split(",").map((s) => s.trim()).filter(Boolean);
  const seen = new Set<string>();
  return [...checked, ...extra].filter((l) => {
    const key = l.toLowerCase();
    if (seen.has(key)) return false;
    seen.add(key);
    return true;
  });
}

/** Returns an error message for the first problem, or null when the sign-up is valid. */
export function validate(s: HelperSignup): string | null {
  if (!s.region) return "Choose a region.";
  if (s.full_name.length < 2 || s.full_name.length > LIMITS.fullName) return "Enter your full name.";
  if (s.firm && s.firm.length > LIMITS.firm) return "Firm name is too long.";
  if (!/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(s.email) || s.email.length > LIMITS.email) return "Enter a valid email address.";
  if (s.phone.length < 5 || s.phone.length > LIMITS.phone || !PHONE_PATTERN.test(s.phone))
    return "Enter a phone number using digits, spaces and + ( ) . / - only.";
  if (s.registration_number.length < 2) return "Enter your bar or registration number.";
  if (s.registering_authority.length < 2) return "Enter the registering authority.";
  if (s.areas_of_law.length === 0) return "Choose at least one area of law.";
  if (s.languages.length === 0) return "Choose at least one language.";
  if (s.languages.length > LIMITS.maxLanguages) return `Choose at most ${LIMITS.maxLanguages} languages.`;
  if (s.languages.some((l) => l.length > LIMITS.language)) return "One of the languages is too long.";
  if (!s.consent_publish) return "Please agree to your contact details being published once you are verified.";
  if (!s.privacy_accepted) return "Please confirm you have read the privacy notice.";
  return null;
}
