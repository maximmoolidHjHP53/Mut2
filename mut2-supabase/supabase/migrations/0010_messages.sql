-- Mut2 messages schema. Safe to run more than once.
create extension if not exists pgcrypto;

create table if not exists public.conversations (
  id uuid primary key default gen_random_uuid(),
  user_a uuid not null references auth.users(id) on delete cascade,
  user_b uuid not null references auth.users(id) on delete cascade,
  status text not null default 'request' check (status in ('request','accepted')),
  requested_by uuid not null references auth.users(id),
  last_message text,
  last_at timestamptz not null default now(),
  unique (user_a, user_b),
  check (user_a < user_b)
);

create table if not exists public.conversation_messages (
  id uuid primary key default gen_random_uuid(),
  client_id uuid not null,
  conversation_id uuid not null references public.conversations(id) on delete cascade,
  sender_id uuid not null references auth.users(id) on delete cascade,
  kind text not null default 'text' check (kind in ('text','image','video','gif','story_reply')),
  body text,
  media_url text,
  story_thumb_url text,
  created_at timestamptz not null default now(),
  unique (sender_id, client_id)
);
create index if not exists conversation_messages_conv_idx on public.conversation_messages(conversation_id, created_at desc);

create table if not exists public.conversation_flags (
  user_id uuid references auth.users(id) on delete cascade,
  conversation_id uuid references public.conversations(id) on delete cascade,
  pinned boolean not null default false,
  muted boolean not null default false,
  unread boolean not null default false,
  hidden boolean not null default false,
  primary key (user_id, conversation_id)
);

create table if not exists public.user_notes (
  user_id uuid primary key references auth.users(id) on delete cascade,
  body text not null check (char_length(body) <= 60),
  location_name text,
  expires_at timestamptz not null default now() + interval '24 hours'
);

create table if not exists public.barangays (
  id bigserial primary key,
  name text not null,
  city text not null,
  province text,
  lat double precision not null,
  lng double precision not null
);

-- Conversation rule: accepted when both users follow each other, otherwise a request.
create or replace function public.ensure_conversation(p_peer uuid)
returns uuid language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  a uuid; b uuid;
  c public.conversations;
  mutual boolean;
begin
  if me is null then raise exception 'not authenticated' using errcode = '42501'; end if;
  if p_peer = me then raise exception 'cannot message yourself'; end if;
  a := least(me, p_peer); b := greatest(me, p_peer);
  mutual := exists(select 1 from public.followers where follower_id = me and following_id = p_peer)
        and exists(select 1 from public.followers where follower_id = p_peer and following_id = me);
  select * into c from public.conversations where user_a = a and user_b = b;
  if not found then
    insert into public.conversations(user_a, user_b, status, requested_by)
    values (a, b, case when mutual then 'accepted' else 'request' end, me)
    returning * into c;
  elsif c.status = 'request' and mutual then
    update public.conversations set status = 'accepted' where id = c.id returning * into c;
  end if;
  return c.id;
end $$;

-- Idempotent send: a retry with the same client_id returns the original row.
create or replace function public.send_message(
  p_peer uuid, p_client_id uuid, p_kind text, p_body text, p_media_url text, p_story_thumb text
) returns public.conversation_messages language plpgsql security definer set search_path = public as $$
declare
  me uuid := auth.uid();
  cid uuid;
  c public.conversations;
  m public.conversation_messages;
  sent_count int;
begin
  select * into m from public.conversation_messages where sender_id = me and client_id = p_client_id;
  if found then return m; end if;

  select public.ensure_conversation(p_peer) into cid;
  select * into c from public.conversations where id = cid;

  if c.status = 'request' and c.requested_by = me then
    select count(*) into sent_count from public.conversation_messages where conversation_id = cid and sender_id = me;
    if sent_count >= 3 then raise exception 'request_limit' using errcode = 'P0001'; end if;
  end if;

  insert into public.conversation_messages(client_id, conversation_id, sender_id, kind, body, media_url, story_thumb_url)
  values (p_client_id, cid, me, p_kind, p_body, p_media_url, p_story_thumb)
  returning * into m;

  update public.conversations
     set last_message = coalesce(p_body, '[' || p_kind || ']'), last_at = now()
   where id = cid;
  return m;
end $$;

create or replace function public.accept_request(p_conv uuid)
returns void language sql security definer set search_path = public as $$
  update public.conversations set status = 'accepted'
   where id = p_conv and status = 'request' and requested_by <> auth.uid()
     and auth.uid() in (user_a, user_b);
$$;

create or replace function public.get_inbox(p_status text default 'primary')
returns table(
  id uuid, peer_id uuid, peer_username text, peer_avatar_url text,
  peer_followers int, peer_following int, last_message text, last_at timestamptz, status text,
  pinned boolean, muted boolean, unread boolean, note_text text, note_location text, requested_by uuid
) language sql stable security definer set search_path = public as $$
  with base as (
    select c.id,
           case when c.user_a = auth.uid() then c.user_b else c.user_a end as peer,
           c.last_message, c.last_at, c.status, c.requested_by
      from public.conversations c
     where auth.uid() in (c.user_a, c.user_b)
  ),
  rel as (
    select b.*,
      exists(select 1 from public.followers f where f.follower_id = auth.uid() and f.following_id = b.peer) as i_follow,
      exists(select 1 from public.followers f where f.follower_id = b.peer and f.following_id = auth.uid()) as they_follow
    from base b
  )
  select r.id, r.peer, p.username, p.profile_image_url,
         (select count(*)::int from public.followers f where f.following_id = r.peer),
         (select count(*)::int from public.followers f where f.follower_id = r.peer),
         r.last_message, r.last_at, r.status,
         coalesce(fl.pinned, false), coalesce(fl.muted, false), coalesce(fl.unread, false),
         n.body, n.location_name, r.requested_by
    from rel r
    join public.profiles p on p.id = r.peer
    left join public.conversation_flags fl on fl.conversation_id = r.id and fl.user_id = auth.uid()
    left join public.user_notes n on n.user_id = r.peer and n.expires_at > now()
   where coalesce(fl.hidden, false) = false
     and (
       (p_status = 'requests' and r.status = 'request' and r.requested_by <> auth.uid())
    or (p_status = 'primary' and r.status = 'accepted' and (r.i_follow or r.they_follow))
    or (p_status = 'general' and r.status = 'accepted' and not (r.i_follow or r.they_follow))
     )
   order by coalesce(fl.pinned, false) desc, r.last_at desc;
$$;

create or replace function public.get_messages(p_peer uuid, p_limit int default 40, p_before timestamptz default null)
returns setof public.conversation_messages language sql stable security definer set search_path = public as $$
  select m.* from public.conversation_messages m
    join public.conversations c on c.id = m.conversation_id
   where c.user_a = least(auth.uid(), p_peer) and c.user_b = greatest(auth.uid(), p_peer)
     and auth.uid() in (c.user_a, c.user_b)
     and (p_before is null or m.created_at < p_before)
   order by m.created_at desc
   limit least(greatest(p_limit, 1), 100);
$$;

create or replace function public.peer_header(p_peer uuid)
returns table(peer_id uuid, peer_username text, peer_avatar_url text, peer_followers int, peer_following int)
language sql stable security definer set search_path = public as $$
  select p.id, p.username, p.profile_image_url,
         (select count(*)::int from public.followers f where f.following_id = p.id),
         (select count(*)::int from public.followers f where f.follower_id = p.id)
    from public.profiles p where p.id = p_peer;
$$;

create or replace function public.set_conversation_flags(
  p_conv uuid, p_pinned boolean default null, p_muted boolean default null,
  p_unread boolean default null, p_hidden boolean default null
) returns void language sql security definer set search_path = public as $$
  insert into public.conversation_flags(user_id, conversation_id, pinned, muted, unread, hidden)
  select auth.uid(), p_conv, coalesce(p_pinned, false), coalesce(p_muted, false),
         coalesce(p_unread, false), coalesce(p_hidden, false)
   where exists (select 1 from public.conversations c
                  where c.id = p_conv and auth.uid() in (c.user_a, c.user_b))
  on conflict (user_id, conversation_id) do update set
    pinned = coalesce(p_pinned, conversation_flags.pinned),
    muted = coalesce(p_muted, conversation_flags.muted),
    unread = coalesce(p_unread, conversation_flags.unread),
    hidden = coalesce(p_hidden, conversation_flags.hidden);
$$;

create or replace function public.set_note(p_body text, p_location text default null)
returns void language sql security definer set search_path = public as $$
  insert into public.user_notes(user_id, body, location_name, expires_at)
  values (auth.uid(), left(p_body, 60), p_location, now() + interval '24 hours')
  on conflict (user_id) do update set
    body = excluded.body, location_name = excluded.location_name, expires_at = excluded.expires_at;
$$;

create or replace function public.get_my_note()
returns setof public.user_notes language sql stable security definer set search_path = public as $$
  select * from public.user_notes where user_id = auth.uid() and expires_at > now();
$$;

create or replace function public.nearby_barangays(p_lat double precision, p_lng double precision, p_limit int default 10)
returns table(name text, city text, km double precision)
language sql stable as $$
  select b.name, b.city,
         2 * 6371 * asin(sqrt(
           power(sin(radians(b.lat - p_lat) / 2), 2) +
           cos(radians(p_lat)) * cos(radians(b.lat)) * power(sin(radians(b.lng - p_lng) / 2), 2)
         )) as distance_km
    from public.barangays b
   order by distance_km asc
   limit p_limit;
$$;

-- Row Level Security
alter table public.conversations enable row level security;
alter table public.conversation_messages enable row level security;
alter table public.conversation_flags enable row level security;
alter table public.user_notes enable row level security;
alter table public.barangays enable row level security;

drop policy if exists "read own conversations" on public.conversations;
create policy "read own conversations" on public.conversations for select
  using (auth.uid() in (user_a, user_b));

drop policy if exists "read own messages" on public.conversation_messages;
create policy "read own messages" on public.conversation_messages for select
  using (exists (select 1 from public.conversations c
                  where c.id = conversation_messages.conversation_id and auth.uid() in (c.user_a, c.user_b)));

drop policy if exists "read own flags" on public.conversation_flags;
create policy "read own flags" on public.conversation_flags for select
  using (user_id = auth.uid());

drop policy if exists "read notes of self or followed" on public.user_notes;
create policy "read notes of self or followed" on public.user_notes for select
  using (auth.uid() = user_id
      or exists (select 1 from public.followers f where f.follower_id = auth.uid() and f.following_id = user_id));

drop policy if exists "read barangays" on public.barangays;
create policy "read barangays" on public.barangays for select to authenticated using (true);

-- Realtime streams new messages (RLS still applies).
do $$ begin
  alter publication supabase_realtime add table public.conversation_messages;
exception when duplicate_object then null;
end $$;

-- Chat media bucket: public read, upload only into your own folder.
insert into storage.buckets (id, name, public) values ('dm-media', 'dm-media', true)
on conflict (id) do nothing;

drop policy if exists "chat media upload" on storage.objects;
create policy "chat media upload" on storage.objects for insert to authenticated
  with check (bucket_id = 'dm-media' and (storage.foldername(name))[1] = auth.uid()::text);

drop policy if exists "chat media read" on storage.objects;
create policy "chat media read" on storage.objects for select
  using (bucket_id = 'dm-media');
