import { createClient } from "npm:@supabase/supabase-js@2";
import { pickLocale, t, type Locale } from "../_shared/i18n.ts";

const MAX_CAPTION_LENGTH = 2200;
const ALLOWED_MEDIA_TYPES: readonly unknown[] = ["image", "video"];

interface CreatePostBody {
  caption?: unknown;
  image_url?: unknown;
  media_type?: unknown;
  audio_label?: unknown;
  is_portrait?: unknown;
}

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

/**
 * Returns the path inside the "posts" bucket, e.g. "{uid}/photo.jpg".
 * Accepts a bare path or this project's public Storage URL. Anything outside the
 * caller's own folder, or any other external URL, returns null.
 */
function normalizeMediaPath(raw: string, userId: string): string | null {
  const publicPrefix = `${Deno.env.get("SUPABASE_URL")}/storage/v1/object/public/posts/`;
  let path: string;
  if (raw.startsWith(publicPrefix)) {
    path = raw.slice(publicPrefix.length);
  } else if (raw.startsWith("http://") || raw.startsWith("https://")) {
    return null;
  } else {
    path = raw;
  }
  path = path.split("?")[0];
  if (!path.startsWith(`${userId}/`) || path.includes("..")) return null;
  return path;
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
  const userId = userData.user.id;

  let body: CreatePostBody;
  try {
    body = (await req.json()) as CreatePostBody;
  } catch {
    return errorResponse(locale, 400, "invalid_json");
  }
  if (typeof body !== "object" || body === null) {
    return errorResponse(locale, 400, "invalid_json");
  }

  const caption = typeof body.caption === "string" ? body.caption.trim() : "";
  if (caption.length > MAX_CAPTION_LENGTH) {
    return errorResponse(locale, 400, "caption_too_long");
  }

  const mediaType = body.media_type ?? null;
  if (mediaType !== null && !ALLOWED_MEDIA_TYPES.includes(mediaType)) {
    return errorResponse(locale, 400, "invalid_media");
  }

  let imagePath: string | null = null;
  if (typeof body.image_url === "string" && body.image_url.trim() !== "") {
    imagePath = normalizeMediaPath(body.image_url.trim(), userId);
    if (imagePath === null) {
      return errorResponse(locale, 400, "invalid_storage_path");
    }
  }

  // Media needs a type, and a type needs media.
  if ((imagePath === null) !== (mediaType === null)) {
    return errorResponse(locale, 400, "invalid_media");
  }
  if (caption === "" && imagePath === null) {
    return errorResponse(locale, 400, "empty_post");
  }

  const row = {
    user_id: userId,
    caption,
    image_url: imagePath,
    media_type: mediaType,
    audio_label: typeof body.audio_label === "string" && body.audio_label.trim() !== ""
      ? body.audio_label.trim()
      : null,
    is_portrait: body.is_portrait === true,
  };

  const { data, error } = await supabase
    .from("posts")
    .insert(row)
    .select("id")
    .single();
  if (error || !data) {
    return errorResponse(locale, 500, "save_failed");
  }

  return respond(locale, 201, { id: data.id });
});
