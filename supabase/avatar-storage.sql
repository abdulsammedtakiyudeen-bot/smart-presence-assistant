-- Smart Presence Assistant profile photo storage.
-- The bucket remains public so an explicitly shared avatar URL can render.
-- Storage object listing and writes are scoped to the signed-in owner's folder.
insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values ('avatars', 'avatars', true, 5242880, array['image/jpeg', 'image/png', 'image/webp'])
on conflict (id) do update
set public = true,
    file_size_limit = 5242880,
    allowed_mime_types = array['image/jpeg', 'image/png', 'image/webp'];

drop policy if exists "Avatar images are publicly readable" on storage.objects;
drop policy if exists "Users upload their own avatar" on storage.objects;
drop policy if exists "Users update their own avatar" on storage.objects;
drop policy if exists "Users delete their own avatar" on storage.objects;
drop policy if exists "Profile avatar owner read" on storage.objects;
drop policy if exists "Profile avatar owner upload" on storage.objects;
drop policy if exists "Profile avatar owner update" on storage.objects;
drop policy if exists "Profile avatar owner delete" on storage.objects;

create policy "Profile avatar owner read"
on storage.objects for select to authenticated
using (bucket_id = 'avatars' and (storage.foldername(name))[1] = (select auth.uid())::text);

create policy "Profile avatar owner upload"
on storage.objects for insert to authenticated
with check (bucket_id = 'avatars' and (storage.foldername(name))[1] = (select auth.uid())::text);

create policy "Profile avatar owner update"
on storage.objects for update to authenticated
using (bucket_id = 'avatars' and (storage.foldername(name))[1] = (select auth.uid())::text)
with check (bucket_id = 'avatars' and (storage.foldername(name))[1] = (select auth.uid())::text);

create policy "Profile avatar owner delete"
on storage.objects for delete to authenticated
using (bucket_id = 'avatars' and (storage.foldername(name))[1] = (select auth.uid())::text);
