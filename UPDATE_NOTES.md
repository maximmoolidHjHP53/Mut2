# Mut2 update: comments, feed ranking, and the ranking service

## What this update contains

- `mut2-supabase/supabase/functions/comments/index.ts`: GET one page of comments (top-level by default, or replies with `parent_comment_id`), and POST a new comment or reply. Authors are joined from `profiles` in one extra query.
- `mut2-supabase/supabase/functions/rank-feed/index.ts`: POST a feed page. It reads the page with `get_mut2_feed` under the caller's JWT, then asks the Python service to reorder it. If the service is missing, slow (900 ms limit), or errors, the page stays chronological and the response says `"ranked": false`.
- `mut2-supabase/supabase/functions/_shared/`: `i18n.ts` (all six locales, with the new comment and feed messages added), `http.ts`, `auth.ts`, `media.ts`.
- `mut2-ai-python/app/main.py`: `/rank-feed` and `/rank-comments`, with Pydantic models and a service-token check.
- `mut2-ai-python/app/scoring.py`: the ranking logic. It has no third-party imports, and an ONNX model plugs in later through the `Ranker` protocol.
- `mut2-ai-python/tests/test_scoring.py`: unit tests for the ranking logic.

There are no Android or Gradle changes in this update. The Gradle merge lines (`settings.gradle.kts`, `build.gradle.kts`, `APP_BUILD_CHANGES.txt`) belong to the Android batch, not this one.

## Deploy

1. Set the secrets (use a long random token, and the same value in both places):

       supabase secrets set MUT2_AI_URL=https://your-ai-host.example.com
       supabase secrets set MUT2_SERVICE_TOKEN=replace-with-a-long-random-string

2. Deploy the two functions. `create-post` is not touched:

       supabase functions deploy comments
       supabase functions deploy rank-feed

3. Run the Python service from the `mut2-ai-python` folder. This skips `onnxruntime`, which the service does not need yet:

       pip install "fastapi>=0.115" "pydantic>=2.8" "uvicorn>=0.30"
       MUT2_SERVICE_TOKEN=replace-with-a-long-random-string uvicorn app.main:app --host 0.0.0.0 --port 8000

## Test

From the `mut2-ai-python` folder:

    python3 -m unittest tests.test_scoring -v

## Open items to check before launch

- Comment counts: the `comments` table needs a trigger that keeps `posts.comments_count` correct, or the count on the feed goes stale. Check with:

      select tgname from pg_trigger
      where tgrelid = 'public.comments'::regclass and not tgisinternal;

- Comment media bucket: comment media paths are stored in the `posts` bucket under `{uid}/`. Confirm this, or name the bucket to use.
- Ranking is per page: the cursor stays chronological, so ranking reorders each page but never skips or repeats posts. A full-feed ranking would need a server-side candidate pool, which is a later change.
- Untested here: the Deno functions and `main.py` were not run in this environment, because Deno and FastAPI are not installed. The scoring tests were run. Run `supabase functions serve` and `uvicorn` once to confirm.
