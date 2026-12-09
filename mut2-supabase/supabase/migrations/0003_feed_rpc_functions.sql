-- Keyset-paginated feed. Pass the created_at and id of the last row you received
-- to get the next page. Pass nulls for the first page.
create or replace function public.feed_page(
    p_cursor_created_at timestamptz default null,
    p_cursor_id uuid default null,
    p_limit integer default 20
)
returns table (
    id uuid,
    author_id uuid,
    username text,
    avatar_path text,
    caption text,
    media_path text,
    is_portrait boolean,
    is_video boolean,
    audio_label text,
    like_count integer,
    comment_count integer,
    share_count integer,
    created_at timestamptz,
    liked_by_me boolean,
    bookmarked_by_me boolean
)
language sql
stable
security invoker
set search_path = public
as $$
    select
        p.id,
        p.author_id,
        pr.username,
        pr.avatar_path,
        p.caption,
        p.media_path,
        p.is_portrait,
        p.is_video,
        p.audio_label,
        p.like_count,
        p.comment_count,
        p.share_count,
        p.created_at,
        exists (
            select 1 from public.likes l
            where l.post_id = p.id and l.user_id = auth.uid()
        ) as liked_by_me,
        exists (
            select 1 from public.bookmarks b
            where b.post_id = p.id and b.user_id = auth.uid()
        ) as bookmarked_by_me
    from public.posts p
    join public.profiles pr on pr.id = p.author_id
    where p_cursor_created_at is null
        or (p.created_at, p.id) < (
            p_cursor_created_at,
            coalesce(p_cursor_id, 'ffffffff-ffff-ffff-ffff-ffffffffffff'::uuid)
        )
    order by p.created_at desc, p.id desc
    limit least(greatest(p_limit, 1), 50)
$$;

revoke execute on function public.feed_page(timestamptz, uuid, integer) from anon;
grant execute on function public.feed_page(timestamptz, uuid, integer) to authenticated;
