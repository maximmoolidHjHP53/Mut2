-- 0009_story_interactions.sql
create table if not exists public.story_views (
  id uuid primary key default gen_random_uuid(),
  story_id uuid not null references public.stories(id) on delete cascade,
  viewer_id uuid not null references public.profiles(id) on delete cascade,
  viewed_at timestamptz not null default now(),
  unique (story_id, viewer_id)
);

create table if not exists public.story_likes (
  id uuid primary key default gen_random_uuid(),
  story_id uuid not null references public.stories(id) on delete cascade,
  user_id uuid not null references public.profiles(id) on delete cascade,
  created_at timestamptz not null default now(),
  unique (story_id, user_id)
);

create table if not exists public.story_replies (
  id uuid primary key default gen_random_uuid(),
  story_id uuid not null references public.stories(id) on delete cascade,
  sender_id uuid not null references public.profiles(id) on delete cascade,
  owner_id uuid not null references public.profiles(id) on delete cascade,
  reply_text text not null default '',
  created_at timestamptz not null default now()
);

alter table public.story_views enable row level security;
alter table public.story_likes enable row level security;
alter table public.story_replies enable row level security;

drop policy if exists "story_views_select_owner_or_self" on public.story_views;
create policy "story_views_select_owner_or_self" on public.story_views
  for select to authenticated using (
    viewer_id = auth.uid() or exists (
      select 1 from public.stories s where s.id = story_views.story_id and s.user_id = auth.uid()
    )
  );

drop policy if exists "story_views_insert_self" on public.story_views;
create policy "story_views_insert_self" on public.story_views
  for insert to authenticated with check (viewer_id = auth.uid());

drop policy if exists "story_likes_select_owner_or_self" on public.story_likes;
create policy "story_likes_select_owner_or_self" on public.story_likes
  for select to authenticated using (
    user_id = auth.uid() or exists (
      select 1 from public.stories s where s.id = story_likes.story_id and s.user_id = auth.uid()
    )
  );

drop policy if exists "story_likes_insert_self" on public.story_likes;
create policy "story_likes_insert_self" on public.story_likes
  for insert to authenticated with check (user_id = auth.uid());

drop policy if exists "story_likes_delete_self" on public.story_likes;
create policy "story_likes_delete_self" on public.story_likes
  for delete to authenticated using (user_id = auth.uid());

drop policy if exists "story_replies_select_owner_or_sender" on public.story_replies;
create policy "story_replies_select_owner_or_sender" on public.story_replies
  for select to authenticated using (sender_id = auth.uid() or owner_id = auth.uid());

drop policy if exists "story_replies_insert_sender" on public.story_replies;
create policy "story_replies_insert_sender" on public.story_replies
  for insert to authenticated with check (sender_id = auth.uid());
