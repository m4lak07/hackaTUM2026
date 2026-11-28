import { createClient, type SupabaseClient } from "@supabase/supabase-js";

// Only the publishable (anon/public) key belongs here. Never use a secret / service_role key in this website.
const url = import.meta.env.VITE_SUPABASE_URL as string | undefined;
const anonKey = (import.meta.env.VITE_SUPABASE_PUBLISHABLE_KEY ?? import.meta.env.VITE_SUPABASE_ANON_KEY) as string | undefined;

/** True when the key is a secret/service_role key, which must never be used in a website. */
function isSecretKey(key: string): boolean {
  if (key.startsWith("sb_secret_")) return true;
  try {
    const payload = JSON.parse(atob(key.split(".")[1].replace(/-/g, "+").replace(/_/g, "/")));
    return payload.role === "service_role";
  } catch {
    return false;
  }
}

export const secretKeyRejected = !!anonKey && isSecretKey(anonKey);

export const supabaseConfigured =
  !!url && !!anonKey && !url.includes("your-project") && !anonKey.includes("your-") && !secretKeyRejected;

/** For the lawyer page, which needs its own client with a persisted sign-in session. */
export const supabaseUrl = supabaseConfigured ? url! : null;
export const supabaseKey = supabaseConfigured ? anonKey! : null;

export const supabase: SupabaseClient | null = supabaseConfigured
  ? createClient(url!, anonKey!, { auth: { persistSession: false, autoRefreshToken: false } })
  : null;
