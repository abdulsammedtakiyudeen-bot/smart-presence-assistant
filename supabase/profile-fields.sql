-- Applied to the Smart Presence Assistant Supabase project.
-- Profile fields used by the Edit Profile screen.
alter table public.profiles
  add column if not exists first_name text,
  add column if not exists second_phone_number text,
  add column if not exists gender text,
  add column if not exists date_of_birth date,
  add column if not exists country text,
  add column if not exists city text,
  add column if not exists contact_email text,
  add column if not exists discoverable_by_phone boolean not null default false,
  add column if not exists show_phone_number boolean not null default false,
  add column if not exists show_country boolean not null default false,
  add column if not exists show_city boolean not null default false,
  add column if not exists show_gender boolean not null default false,
  add column if not exists show_date_of_birth boolean not null default false,
  add column if not exists show_contact_email boolean not null default false;

alter table public.profiles
  drop constraint if exists profiles_gender_check,
  add constraint profiles_gender_check check (gender is null or gender in ('Female','Male','Prefer not to say')),
  drop constraint if exists profiles_first_name_length_check,
  add constraint profiles_first_name_length_check check (first_name is null or char_length(first_name) <= 80),
  drop constraint if exists profiles_display_name_length_check,
  add constraint profiles_display_name_length_check check (display_name is null or char_length(trim(display_name)) between 1 and 80),
  drop constraint if exists profiles_phone_number_length_check,
  add constraint profiles_phone_number_length_check check (phone_number is null or char_length(phone_number) between 5 and 32),
  drop constraint if exists profiles_second_phone_number_length_check,
  add constraint profiles_second_phone_number_length_check check (second_phone_number is null or char_length(second_phone_number) between 5 and 32),
  drop constraint if exists profiles_country_length_check,
  add constraint profiles_country_length_check check (country is null or char_length(country) <= 100),
  drop constraint if exists profiles_city_length_check,
  add constraint profiles_city_length_check check (city is null or char_length(city) <= 100),
  drop constraint if exists profiles_contact_email_length_check,
  add constraint profiles_contact_email_length_check check (contact_email is null or char_length(contact_email) <= 254);

insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values ('avatars', 'avatars', true, 5242880, array['image/jpeg','image/png','image/webp'])
on conflict (id) do update
set public = true, file_size_limit = 5242880,
    allowed_mime_types = array['image/jpeg','image/png','image/webp'];

drop policy if exists "Profile avatar owner read" on storage.objects;
create policy "Profile avatar owner read" on storage.objects for select to authenticated
using (bucket_id = 'avatars' and (storage.foldername(name))[1] = (select auth.uid())::text);

drop policy if exists "Profile avatar owner upload" on storage.objects;
create policy "Profile avatar owner upload" on storage.objects for insert to authenticated
with check (bucket_id = 'avatars' and (storage.foldername(name))[1] = (select auth.uid())::text);

drop policy if exists "Profile avatar owner update" on storage.objects;
create policy "Profile avatar owner update" on storage.objects for update to authenticated
using (bucket_id = 'avatars' and (storage.foldername(name))[1] = (select auth.uid())::text)
with check (bucket_id = 'avatars' and (storage.foldername(name))[1] = (select auth.uid())::text);

drop policy if exists "Profile avatar owner delete" on storage.objects;
create policy "Profile avatar owner delete" on storage.objects for delete to authenticated
using (bucket_id = 'avatars' and (storage.foldername(name))[1] = (select auth.uid())::text);
