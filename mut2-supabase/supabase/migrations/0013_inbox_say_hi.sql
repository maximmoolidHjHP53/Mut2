-- Mutual follows appear in Primary even before any message ("Say hi").
drop function if exists public.get_inbox(text);

create function public.get_inbox(p_status text default 'primary')
returns table(
  id text, peer_id uuid, peer_username text, peer_avatar_url text,
  peer_followers int, peer_following int, last_message text, last_at timestamptz, status text,
  pinned boolean, muted boolean, unread boolean, note_text text, note_location text, requested_by uuid
) language sql stable security definer set search_path = public as $$
with me as (select auth.uid() as uid),
existing as (
  select c.id as conv_id,
         case when c.user_a = me.uid then c.user_b else c.user_a end as peer,
         c.last_message, c.last_at, c.status, c.requested_by
    from public.conversations c cross join me
   where me.uid in (c.user_a, c.user_b)
),
mutual_without_chat as (
  select null::uuid as conv_id, f1.following_id as peer,
         null::text as last_message, null::timestamptz as last_at,
         'accepted'::text as status, null::uuid as requested_by
    from public.followers f1 cross join me
   where f1.follower_id = me.uid
     and exists (select 1 from public.followers f2
                  where f2.follower_id = f1.following_id and f2.following_id = me.uid)
     and not exists (select 1 from public.conversations c
                      where c.user_a = least(me.uid, f1.following_id)
                        and c.user_b = greatest(me.uid, f1.following_id))
),
base as (
  select * from existing
  union all
  select * from mutual_without_chat
),
rel as (
  select b.*, me.uid as me_uid,
    exists(select 1 from public.followers f where f.follower_id = me.uid and f.following_id = b.peer) as i_follow,
    exists(select 1 from public.followers f where f.follower_id = b.peer and f.following_id = me.uid) as they_follow
  from base b cross join me
)
select coalesce(r.conv_id::text, 'peer-' || r.peer::text) as id,
       r.peer, p.username, p.profile_image_url,
       (select count(*)::int from public.followers f where f.following_id = r.peer),
       (select count(*)::int from public.followers f where f.follower_id = r.peer),
       r.last_message, r.last_at, r.status,
       coalesce(fl.pinned, false), coalesce(fl.muted, false), coalesce(fl.unread, false),
       n.body, n.location_name, r.requested_by
  from rel r
  join public.profiles p on p.id = r.peer
  left join public.conversation_flags fl on fl.conversation_id = r.conv_id and fl.user_id = r.me_uid
  left join public.user_notes n on n.user_id = r.peer and n.expires_at > now()
 where coalesce(fl.hidden, false) = false
   and (
        (p_status = 'requests' and r.status = 'request' and r.requested_by <> r.me_uid)
     or (p_status = 'primary' and r.status = 'accepted' and (r.i_follow or r.they_follow))
     or (p_status = 'general' and r.status = 'accepted' and not (r.i_follow or r.they_follow))
   )
 order by coalesce(fl.pinned, false) desc, r.last_at desc nulls last;
$$;
