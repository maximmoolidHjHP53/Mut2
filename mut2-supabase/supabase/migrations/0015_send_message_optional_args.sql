-- The app sends only the arguments it has, so media and story arguments are optional.
create or replace function public.send_message(
  p_peer uuid,
  p_client_id uuid,
  p_kind text,
  p_body text default null,
  p_media_url text default null,
  p_story_thumb text default null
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

notify pgrst, 'reload schema';
