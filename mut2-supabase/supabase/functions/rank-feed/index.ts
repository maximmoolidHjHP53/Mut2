import { authenticate } from "../_shared/auth.ts";
import { errorResponse, respond } from "../_shared/http.ts";
import { pickLocale } from "../_shared/i18n.ts";

const DEFAULT_LIMIT = 20;
const MAX_LIMIT = 50;
const AI_TIMEOUT_MS = 1800;

interface FeedRow {
  id: string;
  caption?: string | null;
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
 * Ranks posts using Groq (GROQ_API_KEY) or xAI Grok (XAI_API_KEY).
 * Falls back to MUT2_AI_URL (Python service) or chronological order on timeout/error.
 */
async function requestRanking(rows: FeedRow[]): Promise<string[] | null> {
  const groqKey = Deno.env.get("GROQ_API_KEY");
  const xaiKey = Deno.env.get("XAI_API_KEY");
  const apiKey = groqKey || xaiKey;

  if (apiKey) {
    const endpoint = groqKey
      ? "https://api.groq.com/openai/v1/chat/completions"
      : "https://api.x.ai/v1/chat/completions";
    const model = groqKey ? "llama-3.1-8b-instant" : "grok-2-latest";

    const compactItems = rows.map((r) => ({
      id: r.id,
      age_mins: Math.max(0, Math.round((Date.now() - Date.parse(r.created_at)) / 60000)),
      likes: r.likes_count ?? 0,
      comments: r.comments_count ?? 0,
      shares: r.shares_count ?? 0,
    }));

    try {
      const response = await fetch(endpoint, {
        method: "POST",
        headers: {
          "content-type": "application/json",
          "authorization": `Bearer ${apiKey}`,
        },
        body: JSON.stringify({
          model,
          temperature: 0,
          response_format: { type: "json_object" },
          messages: [
            {
              role: "system",
              content:
                'Rank social media posts by engagement (likes, comments, shares) and freshness (low age_mins). Return ONLY valid JSON: {"order": ["id1", "id2", ...]} containing every input id.',
            },
            {
              role: "user",
              content: JSON.stringify(compactItems),
            },
          ],
        }),
        signal: AbortSignal.timeout(AI_TIMEOUT_MS),
      });

      if (response.ok) {
        const data = await response.json();
        const rawText = data?.choices?.[0]?.message?.content;
        if (typeof rawText === "string") {
          const parsed = JSON.parse(rawText) as { order?: unknown };
          if (Array.isArray(parsed.order) && parsed.order.every((id) => typeof id === "string")) {
            return parsed.order as string[];
          }
        }
      }
    } catch {
      // Fall through to Python ranker or chronological order
    }
  }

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
      signal: AbortSignal.timeout(900),
    });
    if (!response.ok) return null;

    const payload = (await response.json()) as { order?: unknown };
    if (!Array.isArray(payload.order) || !payload.order.every((id) => typeof id === "string")) {
      return null;
    }
    return payload.order as string[];
  } catch {
    return null;
  }
}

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
