-- 0006_reconcile_live_rls.sql
-- The live database already has RLS policies on every table and bucket
-- (see SCHEMA_AUDIT.md). The policies created in 0004 and 0005 duplicate some of
-- them under new names. Remove only the duplicates I created. Live policies are
-- kept, including posts_select_authenticated and post_likes_select_authenticated,
-- which share names with the policies in 0005.
--
-- Safe to run whether or not 0004 and 0005 were applied: every drop is "if exists".

drop policy if exists "profiles_select_authenticated" on public.profiles;
drop policy if exists "profiles_insert_own" on public.profiles;
drop policy if exists "profiles_update_own" on public.profiles;
drop policy if exists "posts_insert_own" on public.posts;
drop policy if exists "post_likes_insert_own" on public.post_likes;
drop policy if exists "post_likes_delete_own" on public.post_likes;

-- Confirm that the live policies the app depends on still exist.
-- Each of these should return one row when this migration finishes.
do $$
begin
  if not exists (select 1 from pg_policies where schemaname = 'public' and tablename = 'posts'
                 and policyname = 'posts_select_authenticated') then
    raise exception 'Missing live policy posts_select_authenticated';
  end if;
  if not exists (select 1 from pg_policies where schemaname = 'public' and tablename = 'post_likes'
                 and policyname = 'post_likes_insert_self') then
    raise exception 'Missing live policy post_likes_insert_self';
  end if;
  if not exists (select 1 from pg_policies where schemaname = 'public' and tablename = 'profiles'
                 and policyname = 'profiles_update_self') then
    raise exception 'Missing live policy profiles_update_self';
  end if;
end $$;
