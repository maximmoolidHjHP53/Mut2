-- 0007_profile_dob_and_policy.sql
-- Adds the date of birth used by the 18+ gate, and the time the user accepted the
-- Privacy Policy & Terms. Additive only: no existing column, policy, or row changes.
-- Safe to run more than once.

alter table public.profiles add column if not exists birth_date date;
alter table public.profiles add column if not exists accepted_terms_at timestamptz;

-- Not applied here, decide before launch: the live "select public" policy on
-- profiles lets anon and authenticated users read every column, including birth_date.
-- Restricting that needs a column-level REVOKE or a view, and the app's profile reads
-- use select *, so test it on a staging project first.
