// The places shown on the sign-up page. To open sign-ups for another city:
//   1. set enabled: true here (and check its wording below), and
//   2. in Supabase run: update public.helper_regions set accepting = true where code = '<CODE>';
// The codes match the Android app (region/Region.kt) and helper_regions in supabase/schema.sql.
export interface Region {
  code: string;
  city: string;
  country: string;
  enabled: boolean;
  /** Label for the registration number field. */
  registrationLabel: string;
  /** Placeholder for the registering authority field. */
  authorityExample: string;
  /** Languages offered as checkboxes; anything else goes in "Other languages". */
  languages: string[];
}

export const DEFAULT_REGISTRATION_LABEL = "Bar or registration number";

export const REGIONS: Region[] = [
  {
    code: "DE", city: "Munich", country: "Germany", enabled: true,
    registrationLabel: DEFAULT_REGISTRATION_LABEL,
    authorityExample: "e.g. Rechtsanwaltskammer München",
    languages: ["German", "English", "Turkish", "Arabic", "Russian", "Ukrainian", "Polish", "French", "Spanish", "Italian"],
  },
  {
    code: "NL", city: "Amsterdam", country: "Netherlands", enabled: false,
    registrationLabel: DEFAULT_REGISTRATION_LABEL,
    authorityExample: "e.g. Nederlandse Orde van Advocaten",
    languages: ["Dutch", "English"],
  },
  {
    code: "IN", city: "Mumbai", country: "India", enabled: true,
    registrationLabel: "Bar Council enrolment number",
    authorityExample: "e.g. Bar Council of Maharashtra & Goa",
    languages: ["English", "Hindi", "Marathi", "Gujarati", "Urdu", "Tamil", "Telugu", "Kannada", "Bengali", "Malayalam"],
  },
  {
    code: "KR", city: "Seoul", country: "South Korea", enabled: false,
    registrationLabel: DEFAULT_REGISTRATION_LABEL,
    authorityExample: "e.g. Korean Bar Association",
    languages: ["Korean", "English"],
  },
  {
    code: "US-IL", city: "Chicago", country: "USA (Illinois)", enabled: false,
    registrationLabel: DEFAULT_REGISTRATION_LABEL,
    authorityExample: "e.g. ARDC of the Supreme Court of Illinois",
    languages: ["English", "Spanish"],
  },
];
