alter table public.user_notes add column if not exists gif_url text;
alter table public.user_notes add column if not exists audience text not null default 'friends';
drop policy if exists "update own note" on public.user_notes;
create policy "update own note" on public.user_notes for all to authenticated using (auth.uid() = user_id) with check (auth.uid() = user_id);
