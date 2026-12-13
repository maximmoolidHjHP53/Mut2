-- Idempotent backfill. Safe to run more than once.

-- 1. Every auth account gets a profiles row if it is missing one.
insert into public.profiles (id, username, username_lower, email, profile_setup_completed)
select u.id,
       nullif(split_part(u.email, '@', 1), ''),
       lower(nullif(split_part(u.email, '@', 1), '')),
       u.email,
       false
  from auth.users u
 where not exists (select 1 from public.profiles p where p.id = u.id)
on conflict do nothing;

-- 2. Counters match the real rows.
update public.profiles p set
  followers_count = (select count(*) from public.followers f where f.following_id = p.id),
  following_count = (select count(*) from public.followers f where f.follower_id = p.id),
  posts_count     = (select count(*) from public.posts po where po.user_id = p.id)
where p.followers_count is distinct from (select count(*) from public.followers f where f.following_id = p.id)
   or p.following_count is distinct from (select count(*) from public.followers f where f.follower_id = p.id)
   or p.posts_count     is distinct from (select count(*) from public.posts po where po.user_id = p.id);
