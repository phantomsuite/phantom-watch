-- comment rows show author avatars, any authenticated reader can look
-- up keys; rows only carry user_id and the preset name
drop policy if exists profiles_select_avatar on public.profiles;
create policy profiles_select_avatar on public.profiles for select to authenticated
  using (true);