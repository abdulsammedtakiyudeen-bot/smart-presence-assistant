-- Secure caller spam report submissions. Reports remain private to their submitter pending review.
create table if not exists public.caller_spam_reports (
  id uuid primary key default gen_random_uuid(),
  reporter_id uuid not null references auth.users(id) on delete cascade,
  phone_number text not null,
  category text not null check (category in ('spam','telemarketing','scam_suspected','harassment','other')),
  details text null check (details is null or char_length(details) <= 500),
  status text not null default 'pending' check (status in ('pending','approved','rejected')),
  created_at timestamptz not null default now(),
  reviewed_at timestamptz null,
  constraint caller_spam_reports_unique_reporter_number unique (reporter_id, phone_number),
  constraint caller_spam_reports_phone_format check (phone_number ~ '^\\+[1-9][0-9]{6,14}$')
);
create index if not exists caller_spam_reports_status_created_idx
  on public.caller_spam_reports (status, created_at desc);
alter table public.caller_spam_reports enable row level security;
revoke all on public.caller_spam_reports from anon, authenticated;
grant insert, select on public.caller_spam_reports to authenticated;
create policy "Users submit own caller reports" on public.caller_spam_reports
  for insert to authenticated
  with check ((select auth.uid()) = reporter_id and status = 'pending' and reviewed_at is null);
create policy "Users view own caller reports" on public.caller_spam_reports
  for select to authenticated
  using ((select auth.uid()) = reporter_id);
