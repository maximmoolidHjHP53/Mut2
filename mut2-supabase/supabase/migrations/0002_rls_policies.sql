-- Anonymous users get no access. Every policy targets the authenticated role.

alter table public.profiles enable row level security;
alter table public.posts enable row level security;
alter table public.likes enable row level security;
alter table public.bookmarks enable row level security;
alter table public.comments enable row level security;
alter table public.follows enable row level security;

-- profiles
create policy profiles_select on public.profiles
    for select to authenticated using (true);
create policy profiles_update_own on public.profiles
    for update to authenticated
    using (id = auth.uid()) with check (id = auth.uid());

-- posts
create policy posts_select on public.posts
    for select to authenticated using (true);
create policy posts_insert_own on public.posts
    for insert to authenticated with check (author_id = auth.uid());
create policy posts_update_own on public.posts
    for update to authenticated
    using (author_id = auth.uid()) with check (author_id = auth.uid());
create policy posts_delete_own on public.posts
    for delete to authenticated using (author_id = auth.uid());

-- likes
create policy likes_select on public.likes
    for select to authenticated using (true);
create policy likes_insert_own on public.likes
    for insert to authenticated with check (user_id = auth.uid());
create policy likes_delete_own on public.likes
    for delete to authenticated using (user_id = auth.uid());

-- bookmarks are private to the user who saved them
create policy bookmarks_select_own on public.bookmarks
    for select to authenticated using (user_id = auth.uid());
create policy bookmarks_insert_own on public.bookmarks
    for insert to authenticated with check (user_id = auth.uid());
create policy bookmarks_delete_own on public.bookmarks
    for delete to authenticated using (user_id = auth.uid());

-- comments
create policy comments_select on public.comments
    for select to authenticated using (true);
create policy comments_insert_own on public.comments
    for insert to authenticated with check (author_id = auth.uid());
create policy comments_delete_own on public.comments
    for delete to authenticated using (author_id = auth.uid());

-- follows
create policy follows_select on public.follows
    for select to authenticated using (true);
create policy follows_insert_own on public.follows
    for insert to authenticated with check (follower_id = auth.uid());
create policy follows_delete_own on public.follows
    for delete to authenticated using (follower_id = auth.uid());
