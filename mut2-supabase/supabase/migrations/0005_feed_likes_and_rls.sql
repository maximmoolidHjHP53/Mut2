-- 0005: the feed reads liked_by_me, and likes and posts get the RLS they need.
-- Additive: no tables are dropped or recreated.

-- 1. Feed function with liked_by_me. Return types are cast so they match the
--    Android DTO whatever the underlying column types are.
drop function if exists public.get_mut2_feed(timestamptz, int, text);

create or replace function public.get_mut2_feed(
  p_cursor     timestamptz default null,
  p_limit      int         default 20,
  p_media_type text        default null
)
returns table (
  id                uuid,
  user_id           uuid,
  caption           text,
  image_url         text,
  media_type        text,
  audio_label       text,
  is_portrait       boolean,
  likes_count       int,
  comments_count    int,
  shares_count      int,
  created_at        timestamptz,
  username          text,
  profile_image_url text,
  liked_by_me       boolean
)
language sql
stable
security invoker
set search_path = public
as $$
  select
    p.id,
    p.user_id,
    p.caption::text,
    p.image_url::text,
    p.media_type::text,
    p.audio_label::text,
    coalesce(p.is_portrait, false),
    coalesce(p.likes_count, 0)::int,
    coalesce(p.comments_count, 0)::int,
    coalesce(p.shares_count, 0)::int,
    p.created_at,
    pr.username::text,
    pr.profile_image_url::text,
    exists (
      select 1 from public.post_likes l
      where l.post_id = p.id and l.user_id = auth.uid()
    )
  from public.posts p
  left join public.profiles pr on pr.id = p.user_id
  where (p_cursor is null or p.created_at < p_cursor)
    and (p_media_type is null or p.media_type = p_media_type)
  order by p.created_at desc, p.id desc
  limit least(greatest(p_limit, 1), 50);
$$;

revoke all on function public.get_mut2_feed(timestamptz, int, text) from public, anon;
grant execute on function public.get_mut2_feed(timestamptz, int, text) to authenticated;

-- 2. RLS on posts: signed-in users read all posts and insert only their own.
alter table public.posts enable row level security;

drop policy if exists "posts_select_authenticated" on public.posts;
create policy "posts_select_authenticated" on public.posts
  for select to authenticated using (true);

drop policy if exists "posts_insert_own" on public.posts;
create policy "posts_insert_own" on public.posts
  for insert to authenticated with check (auth.uid() = user_id);

-- 3. RLS on post_likes: anyone signed in can read counts; users manage only their own likes.
alter table public.post_likes enable row level security;

drop policy if exists "post_likes_select_authenticated" on public.post_likes;
create policy "post_likes_select_authenticated" on public.post_likes
  for select to authenticated using (true);

drop policy if exists "post_likes_insert_own" on public.post_likes;
create policy "post_likes_insert_own" on public.post_likes
  for insert to authenticated with check (auth.uid() = user_id);

drop policy if exists "post_likes_delete_own" on public.post_likes;
create policy "post_likes_delete_own" on public.post_likes
  for delete to authenticated using (auth.uid() = user_id);
