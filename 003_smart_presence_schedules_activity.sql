-- Optional cloud tables for future sync. Local schedule/history still work offline.
create table if not exists public.presence_schedules (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  title text not null,
  mode text not null,
  weekdays integer[] not null default '{}',
  start_time time not null,
  end_time time not null,
  enabled boolean not null default true,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);
create table if not exists public.presence_activity (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  event_type text not null,
  title text not null,
  detail text,
  created_at timestamptz not null default now()
);
alter table public.presence_schedules enable row level security;
alter table public.presence_activity enable row level security;
drop policy if exists "Users manage own schedules" on public.presence_schedules;
create policy "Users manage own schedules" on public.presence_schedules
  for all using (auth.uid() = user_id) with check (auth.uid() = user_id);
drop policy if exists "Users read own activity" on public.presence_activity;
create policy "Users read own activity" on public.presence_activity
  for select using (auth.uid() = user_id);
drop policy if exists "Users add own activity" on public.presence_activity;
create policy "Users add own activity" on public.presence_activity
  for insert with check (auth.uid() = user_id);
