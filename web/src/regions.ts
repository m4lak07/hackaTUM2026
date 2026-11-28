// The places shown on the sign-up page. To open sign-ups for another city:
//   1. set enabled: true here, and
//   2. in Supabase run: update public.helper_regions set accepting = true where code = '<CODE>';
// The codes match the Android app (region/Region.kt) and helper_regions in supabase/schema.sql.
export interface Region {
  code: string;
  city: string;
  country: string;
  enabled: boolean;
  authorityExample: string;
}

export const REGIONS: Region[] = [
  { code: "DE", city: "Munich", country: "Germany", enabled: true, authorityExample: "e.g. Rechtsanwaltskammer München" },
  { code: "NL", city: "Amsterdam", country: "Netherlands", enabled: false, authorityExample: "e.g. Nederlandse Orde van Advocaten" },
  { code: "IN", city: "Mumbai", country: "India", enabled: false, authorityExample: "e.g. Bar Council of Maharashtra & Goa" },
  { code: "KR", city: "Seoul", country: "South Korea", enabled: false, authorityExample: "e.g. Korean Bar Association" },
  { code: "US-IL", city: "Chicago", country: "USA (Illinois)", enabled: false, authorityExample: "e.g. ARDC of the Supreme Court of Illinois" },
];
