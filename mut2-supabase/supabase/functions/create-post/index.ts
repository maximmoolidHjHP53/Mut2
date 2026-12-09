import { createClient } from "npm:@supabase/supabase-js@2";
import { pickLocale, t, type Locale } from "../_shared/i18n.ts";

interface CreatePostBody {
  caption?: unknown;
  mediaPath?: unknown;
  isPortrait?: unknown;
  isVideo?: unknown;
  audioLabel?: unknown;
}

const MAX_CAPTION_LENGTH = 2200;

function respond(locale: Locale, status: number, body: unknown): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      "content-type": "application/json",
      "content-language": locale,
    },
  });
}

function errorResponse(locale: Locale, status: number, key: string): Response {
  return respond(locale, status, { error: t(locale, key) });
}

Deno.serve(async (req: Request): Promise<Response> => {
  const locale = pickLocale(req.headers.get("accept-language"));

  if (req.method !== "POST") {
    return errorResponse(locale, 405, "method_not_allowed");
  }

  const authorization = req.headers.get("authorization");
  if (!authorization) {
    return errorResponse(locale, 401, "unauthorized");
  }

  // The user's JWT is forwarded, so RLS applies to every query below.
  const supabase = createClient(
    Deno.env.get("SUPABASE_URL")!,
    Deno.env.get("SUPABASE_ANON_KEY")!,
    { global: { headers: { Authorization: authorization } } },
  );

  const { data: userData, error: userError } = await supabase.auth.getUser();
  if (userError || !userData.user) {
    return errorResponse(locale, 401, "unauthorized");
  }

  let body: CreatePostBody;
  try {
    body = await req.json();
  } catch {
    return errorResponse(locale, 400, "invalid_json");
  }

  const caption = typeof body.caption === "string" ? body.caption.trim() : "";
  if (caption.length > MAX_CAPTION_LENGTH) {
    return errorResponse(locale, 422, "caption_too_long");
  }

  const { data, error } = await supabase
    .from("posts")
    .insert({
      author_id: userData.user.id,
      caption,
      media_path: typeof body.mediaPath === "string" ? body.mediaPath : null,
      is_portrait: body.isPortrait === true,
      is_video: body.isVideo === true,
      audio_label: typeof body.audioLabel === "string" ? body.audioLabel : null,
    })
    .select("id, created_at")
    .single();

  if (error) {
    console.error("create-post insert failed", error.message);
    return errorResponse(locale, 500, "save_failed");
  }

  return respond(locale, 201, data);
});
