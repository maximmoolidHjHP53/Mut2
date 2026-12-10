# Mut2 live schema audit

Source: Supabase policy export (`pg_policies`), 65 rows. Tables and buckets are below.
The policy export does not include column types or triggers. Those need the query in
section 4.

## 1. Tables and live policies

| Table | Policies (live) | App status |
| --- | --- | --- |
| `profiles` | select public (anon + auth), insert/update/delete self | **Used**: auth gate, profile setup |
| `posts` | select authenticated, insert/update/delete self | **Used**: live feed via `get_mut2_feed` |
| `post_likes` | select authenticated, insert/delete self, update self | **Used**: likes |
| `comments` | select authenticated, insert/update/delete self | Next batch: comments sheet |
| `stories` | select only where `expires_at > now()`, insert/update/delete self | Next batch: stories tray (mock now) |
| `followers` | select authenticated, insert/update/delete self (`follower_id`) | Next batch: Reels follow button |
| `chats` | select/insert/update/delete if you are `user1_id` or `user2_id` | Next batch: messages list |
| `messages` | select if in the chat, insert as sender to a chat participant | Next batch: messaging |
| `highlights`, `highlight_items` | select authenticated, owner writes | Later batch |
| `recent_activity` | select/update/delete recipient, insert as actor | Later batch: notifications |

Tables in the repo migrations that do **not** exist in your live schema: `follows`,
`likes`, `bookmarks`. The repo's `0001_initial_schema.sql`, `0002_rls_policies.sql`, and
`0003_feed_rpc_functions.sql` describe that older design. Do not run them against this
database.

## 2. Storage buckets

| Bucket | Public read | Writes |
| --- | --- | --- |
| `avatars`, `posts`, `stories` | yes (anon + authenticated) | owner only: the first folder must equal `auth.uid()`, e.g. `{uid}/avatar.jpg` |
| `chat_media` | yes (anon + authenticated) | participants only: the first folder must be a chat id the user belongs to |

Upload paths must therefore start with the user's id: `{uid}/...` for avatars, posts,
and stories.

## 3. Cleanup to do in the repo

Run in Termux from `~/mut2`:

```bash
git rm mut2-supabase/supabase/migrations/0001_initial_schema.sql \
       mut2-supabase/supabase/migrations/0002_rls_policies.sql \
       mut2-supabase/supabase/migrations/0003_feed_rpc_functions.sql
```

Check that the remote history matches before pushing:

```bash
supabase migration list
```

## 4. Query to paste back for the rest of the audit

Run in the Supabase SQL editor and paste the output:

```sql
select table_name, column_name, data_type, is_nullable
from information_schema.columns
where table_schema = 'public'
order by table_name, ordinal_position;

select event_object_table, trigger_name, action_timing, event_manipulation
from information_schema.triggers
where trigger_schema in ('public', 'auth')
order by event_object_table, trigger_name;
```

With that output, I can check the column names used by the app and whether the
new-user trigger from migration 0004 would duplicate an existing one.

## 5. Known mismatches to fix in the next batch

- `create-post` Edge Function writes `media_path` and `is_video`. Your `posts` table uses
  `image_url` and `media_type`. The function also has to set `user_id` from the JWT,
  because `posts_insert_self` requires `user_id = auth.uid()`.
