import { authenticate } from "../_shared/auth.ts";
import { errorResponse, respond } from "../_shared/http.ts";
import { pickLocale } from "../_shared/i18n.ts";

const DEFAULT_LIMIT = 20;
const MAX_LIMIT = 50;
const AI_TIMEOUT_MS = 900;

interface FeedRow {
  id: string;
  created_at: string;
  likes_count: number | null;
  comments_count: number | null;
  shares_count: number | null;
  liked_by_me: boolean | null;
  [column: string]: unknown;
}

interface RankFeedBody {
  cursor?: unknown;
  limit?: unknown;
}

function parseLimit(value: unknown): number {
  if (typeof value !== "number" || !Number.isInteger(value) || value < 1) return DEFAULT_LIMIT;
  return Math.min(value, MAX_LIMIT);
}

/**
 * Asks the Python ranker for an order of post ids. Returns null when the ranker is not
 * configured, times out, errors, or returns something malformed. The caller then keeps
 * chronological order, so the feed never breaks because of ranking.
 */
async function requestRanking(rows: FeedRow[]): Promise<string[] | null> {
  const baseUrl = Deno.env.get("MUT2_AI_URL");
  if (!baseUrl) return null;

  try {
    const response = await fetch(`${baseUrl.replace(/\/$/, "")}/rank-feed`, {
      method: "POST",
      headers: {
        "content-type": "application/json",
        "x-mut2-service-token": Deno.env.get("MUT2_SERVICE_TOKEN") ?? "",
      },
      body: JSON.stringify({
        items: rows.map((row) => ({
          id: row.id,
          created_at: row.created_at,
          likes_count: row.likes_count ?? 0,
          comments_count: row.comments_count ?? 0,
          shares_count: row.shares_count ?? 0,
          liked_by_me: row.liked_by_me === true,
        })),
      }),
      signal: AbortSignal.timeout(AI_TIMEOUT_MS),
    });
    if (!response.ok) return null;

    const payload = (await response.json()) as { order?: unknown };
    if (!Array.isArray(payload.order)) return null;
    if (!payload.order.every((id) => typeof id === "string")) return null;
    return payload.order as string[];
  } catch {
    return null;
  }
}

/** Reorders rows by the ranked ids. Unknown ids are ignored; rows the ranker missed keep their chronological place at the end. */
function applyOrder(rows: FeedRow[], order: string[]): FeedRow[] {
  const byId = new Map<string, FeedRow>();
  for (const row of rows) byId.set(row.id, row);

  const ranked: FeedRow[] = [];
  const placed = new Set<string>();
  for (const id of order) {
    const row = byId.get(id);
    if (row && !placed.has(id)) {
      ranked.push(row);
      placed.add(id);
    }
  }
  for (const row of rows) {
    if (!placed.has(row.id)) ranked.push(row);
  }
  return ranked;
}

/**
 * POST { cursor?, limit? }
 * The cursor stays chronological (created_at of the last row in the page), so paging
 * never skips or repeats posts. Ranking only reorders the posts inside one page.
 */
Deno.serve(async (req: Request): Promise<Response> => {
  const locale = pickLocale(req.headers.get("accept-language"));

  if (req.method !== "POST") return errorResponse(locale, 405, "method_not_allowed");

  const ctx = await authenticate(req);
  if (!ctx) return errorResponse(locale, 401, "unauthorized");

  let body: RankFeedBody = {};
  try {
    const text = await req.text();
    if (text.trim() !== "") body = JSON.parse(text) as RankFeedBody;
  } catch {
    return errorResponse(locale, 400, "invalid_json");
  }
  if (typeof body !== "object" || body === null) {
    return errorResponse(locale, 400, "invalid_json");
  }

  const limit = parseLimit(body.limit);
  const cursor = typeof body.cursor === "string" ? body.cursor : null;
  if (cursor !== null && Number.isNaN(Date.parse(cursor))) {
    return errorResponse(locale, 400, "invalid_cursor");
  }

  // The RPC runs with the caller's JWT, so the same RLS rules as the app apply.
  const { data, error } = await ctx.client.rpc("get_mut2_feed", {
    p_cursor: cursor,
    p_limit: limit,
    p_media_type: null,
  });
  if (error) return errorResponse(locale, 500, "feed_load_failed");

  const rows = (data ?? []) as FeedRow[];
  const order = rows.length > 1 ? await requestRanking(rows) : null;
  const items = order === null ? rows : applyOrder(rows, order);
  const nextCursor = rows.length === limit ? rows[rows.length - 1].created_at : null;

  return respond(locale, 200, { items, ranked: order !== null, next_cursor: nextCursor });
});
