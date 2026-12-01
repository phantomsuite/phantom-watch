-- title votes now store reaction values: -1 dislike, 1 like, 2-8 picker
alter table public.votes drop constraint if exists votes_value_check;
alter table public.votes add constraint votes_value_check check (value = -1 or value between 1 and 8);

create or replace function public.title_stats(p_kind text, p_tmdb integer)
returns table (likes integer, dislikes integer, mine integer)
language sql stable security definer set search_path = public as $$
  select
    (select count(*) from votes v
      where v.kind = p_kind and v.tmdb_id = p_tmdb and v.value > 0)::int,
    (select count(*) from votes v
      where v.kind = p_kind and v.tmdb_id = p_tmdb and v.value < 0)::int,
    coalesce((select v.value from votes v
      where v.user_id = auth.uid() and v.kind = p_kind and v.tmdb_id = p_tmdb), 0)::int;
$$;

create or replace function public.cast_vote(p_kind text, p_tmdb integer, p_value smallint)
returns table (likes integer, dislikes integer, mine integer)
language plpgsql security definer set search_path = public as $$
declare
  uid uuid := auth.uid();
  cur smallint;
begin
  if uid is null then raise exception 'auth required'; end if;
  if p_value not between -1 and 8 then raise exception 'bad vote'; end if;

  select v.value into cur from votes v
    where v.user_id = uid and v.kind = p_kind and v.tmdb_id = p_tmdb;

  if cur = p_value then
    delete from votes where user_id = uid and kind = p_kind and tmdb_id = p_tmdb;
  elsif cur is null then
    insert into votes (user_id, kind, tmdb_id, value) values (uid, p_kind, p_tmdb, p_value);
  else
    update votes set value = p_value
      where user_id = uid and kind = p_kind and tmdb_id = p_tmdb;
  end if;

  return query select * from public.title_stats(p_kind, p_tmdb);
end $$;

revoke all on function public.title_stats(text, integer) from public, anon;
revoke all on function public.cast_vote(text, integer, smallint) from public, anon;
grant execute on function public.title_stats(text, integer) to authenticated;
grant execute on function public.cast_vote(text, integer, smallint) to authenticated;
