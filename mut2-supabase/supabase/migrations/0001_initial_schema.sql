create extension if not exists pgcrypto;

create table public.profiles (
    id uuid primary key references auth.users (id) on delete cascade,
    username text not null unique check (char_length(username) between 3 and 30),
    display_name text,
    avatar_path text,
    locale text not null default 'en' check (locale in ('en', 'es', 'ar', 'tl', 'fr', 'ja')),
    created_at timestamptz not null default now()
);

create table public.posts (
    id uuid primary key default gen_random_uuid(),
    author_id uuid not null references public.profiles (id) on delete cascade,
    caption text not null default '' check (char_length(caption) <= 2200),
    media_path text,
    is_portrait boolean not null default false,
    is_video boolean not null default false,
    audio_label text,
    like_count integer not null default 0 check (like_count >= 0),
    comment_count integer not null default 0 check (comment_count >= 0),
    share_count integer not null default 0 check (share_count >= 0),
    created_at timestamptz not null default now()
);

-- Feed pagination reads newest-first by (created_at, id).
create index posts_feed_idx on public.posts (created_at desc, id desc);

create table public.likes (
    post_id uuid not null references public.posts (id) on delete cascade,
    user_id uuid not null references public.profiles (id) on delete cascade,
    created_at timestamptz not null default now(),
    primary key (post_id, user_id)
);

create table public.bookmarks (
    post_id uuid not null references public.posts (id) on delete cascade,
    user_id uuid not null references public.profiles (id) on delete cascade,
    created_at timestamptz not null default now(),
    primary key (post_id, user_id)
);

create table public.comments (
    id uuid primary key default gen_random_uuid(),
    post_id uuid not null references public.posts (id) on delete cascade,
    author_id uuid not null references public.profiles (id) on delete cascade,
    body text not null check (char_length(body) between 1 and 500),
    created_at timestamptz not null default now()
);

create index comments_post_idx on public.comments (post_id, created_at);

create table public.follows (
    follower_id uuid not null references public.profiles (id) on delete cascade,
    followee_id uuid not null references public.profiles (id) on delete cascade,
    created_at timestamptz not null default now(),
    primary key (follower_id, followee_id),
    check (follower_id <> followee_id)
);

-- Denormalized counters, kept in sync by triggers so the feed never counts rows.
create or replace function public.sync_like_count()
returns trigger language plpgsql security definer set search_path = public as $$
begin
    if tg_op = 'INSERT' then
        update public.posts set like_count = like_count + 1 where id = new.post_id;
    elsif tg_op = 'DELETE' then
        update public.posts set like_count = greatest(like_count - 1, 0) where id = old.post_id;
    end if;
    return null;
end $$;

create trigger likes_count_trg
    after insert or delete on public.likes
    for each row execute function public.sync_like_count();

create or replace function public.sync_comment_count()
returns trigger language plpgsql security definer set search_path = public as $$
begin
    if tg_op = 'INSERT' then
        update public.posts set comment_count = comment_count + 1 where id = new.post_id;
    elsif tg_op = 'DELETE' then
        update public.posts set comment_count = greatest(comment_count - 1, 0) where id = old.post_id;
    end if;
    return null;
end $$;

create trigger comments_count_trg
    after insert or delete on public.comments
    for each row execute function public.sync_comment_count();

-- Creates a profile row for each new sign-up.
create or replace function public.handle_new_user()
returns trigger language plpgsql security definer set search_path = public as $$
begin
    insert into public.profiles (id, username, display_name)
    values (
        new.id,
        coalesce(
            new.raw_user_meta_data ->> 'username',
            'user_' || substr(replace(new.id::text, '-', ''), 1, 10)
        ),
        new.raw_user_meta_data ->> 'display_name'
    );
    return new;
end $$;

create trigger on_auth_user_created
    after insert on auth.users
    for each row execute function public.handle_new_user();
