-- 0004_mut2_auth_and_feed_patch.sql
-- Additive patch for the existing Mut2 database. Drops and recreates no tables.
-- Numbered 0004 so it does not collide with 0001_initial_schema.sql.

-- 1. Missing columns on existing tables
alter table public.posts    add column if not exists media_type    text;
alter table public.posts    add column if not exists audio_label   text;
alter table public.posts    add column if not exists is_portrait   boolean not null default false;
alter table public.posts    add column if not exists shares_count  integer not null default 0;
alter table public.comments add column if not exists media_url          text;
alter table public.comments add column if not exists parent_comment_id uuid references public.comments(id) on delete cascade;
alter table public.comments add column if not exists likes_count        integer not null default 0;
alter table public.profiles add column if not exists preferred_locale   text not null default 'en';

-- 2. Create a default profile for every new auth user (Email or Google)
create or replace function public.handle_mut2_new_user()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
begin
  insert into public.profiles (
    id, email, full_name, profile_image_url, profile_setup_completed,
    bio, website, phone, gender,
    followers_count, following_count, posts_count, is_online
  )
  values (
    new.id,
    coalesce(new.email, ''),
    coalesce(new.raw_user_meta_data ->> 'full_name', ''),
    new.raw_user_meta_data ->> 'avatar_url',
    false,
    '', '', '', '',
    0, 0, 0, true
  )
  on conflict (id) do nothing;
  return new;
end;
$$;

drop trigger if exists on_auth_user_created on auth.users;
create trigger on_auth_user_created
  after insert on auth.users
  for each row execute function public.handle_mut2_new_user();

-- 3. Row Level Security on profiles
alter table public.profiles enable row level security;

drop policy if exists "profiles_select_authenticated" on public.profiles;
create policy "profiles_select_authenticated" on public.profiles
  for select to authenticated using (true);

drop policy if exists "profiles_insert_own" on public.profiles;
create policy "profiles_insert_own" on public.profiles
  for insert to authenticated with check (auth.uid() = id);

drop policy if exists "profiles_update_own" on public.profiles;
create policy "profiles_update_own" on public.profiles
  for update to authenticated using (auth.uid() = id) with check (auth.uid() = id);

-- 4. Cursor-paginated feed (keyset on created_at, then id)
drop function if exists public.get_mut2_feed(timestamptz, int, text);

create or replace function public.get_mut2_feed(
  p_cursor     timestamptz default null,
  p_limit      int         default 20,
  p_media_type text        default null
)
returns table (
  id              uuid,
  user_id         uuid,
  caption         text,
  image_url       text,
  media_type      text,
  audio_label     text,
  is_portrait     boolean,
  likes_count     int,
  comments_count  int,
  shares_count    int,
  created_at      timestamptz,
  username        text,
  profile_image_url text
)
language sql
stable
security invoker
set search_path = public
as $$
  select p.id, p.user_id, p.caption, p.image_url, p.media_type, p.audio_label,
         p.is_portrait, p.likes_count, p.comments_count, p.shares_count,
         p.created_at, pr.username, pr.profile_image_url
  from public.posts p
  left join public.profiles pr on pr.id = p.user_id
  where (p_cursor is null or p.created_at < p_cursor)
    and (p_media_type is null or p.media_type = p_media_type)
  order by p.created_at desc, p.id desc
  limit least(greatest(p_limit, 1), 50);
$$;

revoke all on function public.get_mut2_feed(timestamptz, int, text) from public, anon;
grant execute on function public.get_mut2_feed(timestamptz, int, text) to authenticated;
