import { createClient, type SupabaseClient, type User } from "npm:@supabase/supabase-js@2";

export interface AuthedContext {
  client: SupabaseClient;
  user: User;
}

/**
 * Builds a Supabase client that forwards the caller's JWT, so RLS applies to every
 * query. Returns null when the token is missing or invalid.
 */
export async function authenticate(req: Request): Promise<AuthedContext | null> {
  const authorization = req.headers.get("authorization");
  if (!authorization) return null;

  const client = createClient(
    Deno.env.get("SUPABASE_URL")!,
    Deno.env.get("SUPABASE_ANON_KEY")!,
    { global: { headers: { Authorization: authorization } } },
  );

  const { data, error } = await client.auth.getUser();
  if (error || !data.user) return null;
  return { client, user: data.user };
}
