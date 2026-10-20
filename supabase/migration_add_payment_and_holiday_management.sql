-- Smart Parking — Module 4 extension: payment method management + saved
-- user payment details. Run this in the Supabase SQL editor AFTER schema.sql.
-- (public_holidays already exists in schema.sql; no table changes are needed
-- for it, only the app code around it — see the migration note at the
-- bottom of this file for the one manual step it still needs from you.)

create extension if not exists "uuid-ossp";

-- ===== Admin-managed catalog of payment methods (e.g. FPX, Visa/Mastercard,
-- Touch 'n Go eWallet...). Icons are uploaded by the admin from the app and
-- stored in the "payment-method-icons" Storage bucket created below. =====
create table if not exists payment_methods (
    id uuid primary key default uuid_generate_v4(),
    name text not null,
    -- bank | card | ewallet | qr | other — purely descriptive, not enforced
    type text not null default 'other',
    icon_url text,
    display_order int not null default 0,
    is_active boolean not null default true,
    created_at timestamptz not null default now()
);

-- ===== Per-user saved details for a payment method, so a returning user
-- isn't asked to re-enter them. One row per (user, method) pair — saving
-- again for the same method overwrites the old details instead of adding
-- a duplicate row. =====
create table if not exists user_payment_profiles (
    id uuid primary key default uuid_generate_v4(),
    user_id uuid not null references users(id) on delete cascade,
    payment_method_id uuid not null references payment_methods(id) on delete cascade,
    account_name text,     -- cardholder / account holder name
    account_number text,   -- card no. / phone no. / bank account no., as text so leading zeros survive
    extra_detail text,     -- e.g. card expiry MM/YY, or bank name for FPX
    is_default boolean not null default false,
    updated_at timestamptz not null default now(),
    unique (user_id, payment_method_id)
);

-- Seed data matching the "Select payment method" screenshot. icon_url starts
-- NULL — upload real icons from the admin Tariff screen after this runs;
-- the app shows a plain placeholder icon until then.
insert into payment_methods (name, type, display_order) values
    ('FPX Online Banking', 'bank', 1),
    ('Visa / Mastercard', 'card', 2),
    ('Boost', 'ewallet', 3),
    ('GrabPay', 'ewallet', 4),
    ('Maybank QRPay', 'qr', 5),
    ('Touch ''n Go eWallet', 'ewallet', 6),
    ('RazerPay', 'ewallet', 7)
on conflict do nothing;

-- ===== Storage bucket for payment method icons =====
-- Public so the icons can be displayed without a signed URL / auth round-trip.
insert into storage.buckets (id, name, public)
values ('payment-method-icons', 'payment-method-icons', true)
on conflict (id) do nothing;

-- Matches the rest of this project's "RLS left open, anon key only" approach
-- (see the note at the top of schema.sql) since auth is handled manually
-- in-app rather than via supabase.auth. Tighten before any real deployment.
drop policy if exists "Public read payment method icons" on storage.objects;
create policy "Public read payment method icons"
    on storage.objects for select
    using (bucket_id = 'payment-method-icons');

drop policy if exists "Anon can manage payment method icons" on storage.objects;
create policy "Anon can manage payment method icons"
    on storage.objects for all
    using (bucket_id = 'payment-method-icons')
    with check (bucket_id = 'payment-method-icons');

-- ============================================================================
-- NOTE on public holidays: public_holidays (created in schema.sql) needs no
-- column changes — admins can already add/edit/delete rows in it with the
-- anon key exactly like every other table in this project, since RLS is left
-- open. Nothing to run here for it; the Admin Tariff screen added in the app
-- now reads/writes that table directly.
-- ============================================================================
