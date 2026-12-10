import { type SupabaseClient } from "npm:@supabase/supabase-js@2";
import { authenticate, type AuthedContext } from "../_shared/auth.ts";
import { errorResponse, isUuid, respond } from "../_shared/http.ts";
import { pickLocale, type Locale } from "../_shared/i18n.ts";
import { normalizeMediaPath } from "../_shared/media.ts";

const MAX_COMMENT_LENGTH = 2200;
const DEFAULT_LIMIT = 20;
const MAX_LIMIT = 50;
const COMMENT_COLUMNS =
  "id, post_id, user_id, content, media_url, parent_comment_id, likes_count, created_at";

interface CommentRow {
  id: string;
  post_id: string;
  user_id: string;
  content: string;
  media_url: string | null;
  parent_comment_id: string | null;
  likes_count: number | null;
  created_at: string;
}

interface ProfileRow {
  id: string;
  username: string | null;
  profile_image_url: string | null;
}

interface CreateCommentBody {
  post_id?: unknown;
  content?: unknown;
  media_url?: unknown;
  parent_comment_id?: unknown;
}

function parseLimit(raw: string | null): number {
  const value = raw === null ? NaN : Number(raw);
  if (!Number.isInteger(value) || value < 1) return DEFAULT_LIMIT;
  return Math.min(value, MAX_LIMIT);
}

/**
 * GET ?post_id=&parent_comment_id=&cursor=&limit=
 * Lists one page, newest first. Without parent_comment_id it returns top-level comments.
 * Pass next_cursor back as cursor to read the next page.
 */
async function listComments(url: URL, locale: Locale, client: SupabaseClient): Promise<Response> {
  const postId = url.searchParams.get("post_id") ?? "";
  if (!isUuid(postId)) return errorResponse(locale, 400, "invalid_post_id");

  const cursor = url.searchParams.get("cursor");
  if (cursor !== null && Number.isNaN(Date.parse(cursor))) {
    return errorResponse(locale, 400, "invalid_cursor");
  }

  const parentId = url.searchParams.get("parent_comment_id");
  if (parentId !== null && !isUuid(parentId)) {
    return errorResponse(locale, 400, "invalid_parent");
  }

  const limit = parseLimit(url.searchParams.get("limit"));

  const base = client.from("comments").select(COMMENT_COLUMNS).eq("post_id", postId);
  const scoped = parentId === null
    ? base.is("parent_comment_id", null)
    : base.eq("parent_comment_id", parentId);
  const paged = cursor === null ? scoped : scoped.lt("created_at", cursor);

  // One extra row tells us whether another page exists.
  const { data, error } = await paged
    .order("created_at", { ascending: false })
    .order("id", { ascending: false })
    .limit(limit + 1);
  if (error) return errorResponse(locale, 500, "comments_load_failed");

  const rows = (data ?? []) as CommentRow[];
  const hasMore = rows.length > limit;
  const page = hasMore ? rows.slice(0, limit) : rows;

  const authorIds = [...new Set(page.map((row) => row.user_id))];
  const profiles = new Map<string, ProfileRow>();
  if (authorIds.length > 0) {
    const { data: profileRows, error: profileError } = await client
      .from("profiles")
      .select("id, username, profile_image_url")
      .in("id", authorIds);
    if (profileError) return errorResponse(locale, 500, "comments_load_failed");
    for (const profile of (profileRows ?? []) as ProfileRow[]) {
      profiles.set(profile.id, profile);
    }
  }

  const items = page.map((row) => {
    const author = profiles.get(row.user_id);
    return {
      ...row,
      author: {
        id: row.user_id,
        username: author?.username ?? null,
        profile_image_url: author?.profile_image_url ?? null,
      },
    };
  });

  const nextCursor = hasMore ? page[page.length - 1].created_at : null;
  return respond(locale, 200, { items, next_cursor: nextCursor });
}

/** POST { post_id, content?, media_url?, parent_comment_id? } */
async function createComment(req: Request, locale: Locale, ctx: AuthedContext): Promise<Response> {
  let body: CreateCommentBody;
  try {
    body = (await req.json()) as CreateCommentBody;
  } catch {
    return errorResponse(locale, 400, "invalid_json");
  }
  if (typeof body !== "object" || body === null) {
    return errorResponse(locale, 400, "invalid_json");
  }

  const postId = typeof body.post_id === "string" ? body.post_id : "";
  if (!isUuid(postId)) return errorResponse(locale, 400, "invalid_post_id");

  const content = typeof body.content === "string" ? body.content.trim() : "";
  if (content.length > MAX_COMMENT_LENGTH) return errorResponse(locale, 400, "comment_too_long");

  let parentId: string | null = null;
  if (body.parent_comment_id !== undefined && body.parent_comment_id !== null) {
    if (typeof body.parent_comment_id !== "string" || !isUuid(body.parent_comment_id)) {
      return errorResponse(locale, 400, "invalid_parent");
    }
    parentId = body.parent_comment_id;
  }

  let mediaPath: string | null = null;
  if (typeof body.media_url === "string" && body.media_url.trim() !== "") {
    mediaPath = normalizeMediaPath(body.media_url.trim(), ctx.user.id, "posts");
    if (mediaPath === null) return errorResponse(locale, 400, "invalid_storage_path");
  }

  if (content === "" && mediaPath === null) return errorResponse(locale, 400, "comment_empty");

  const { data, error } = await ctx.client
    .from("comments")
    .insert({
      post_id: postId,
      user_id: ctx.user.id,
      content,
      media_url: mediaPath,
      parent_comment_id: parentId,
    })
    .select(COMMENT_COLUMNS)
    .single();

  if (error || !data) {
    // 23503 is a foreign-key violation: the post (or parent comment) does not exist.
    if (error?.code === "23503") return errorResponse(locale, 404, "post_not_found");
    return errorResponse(locale, 500, "comment_save_failed");
  }
  return respond(locale, 201, data);
}

Deno.serve(async (req: Request): Promise<Response> => {
  const locale = pickLocale(req.headers.get("accept-language"));

  if (req.method !== "GET" && req.method !== "POST") {
    return errorResponse(locale, 405, "method_not_allowed");
  }

  const ctx = await authenticate(req);
  if (!ctx) return errorResponse(locale, 401, "unauthorized");

  if (req.method === "GET") {
    return listComments(new URL(req.url), locale, ctx.client);
  }
  return createComment(req, locale, ctx);
});
