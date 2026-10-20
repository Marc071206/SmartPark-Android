-- Smart Parking Discovery App — Supabase schema
-- NOTE: RLS is left open here (USING (true)) for the assignment prototype
-- since auth is handled manually in-app rather than via supabase.auth.
-- Tighten this before any real deployment.

-- Drop any pre-existing tables first so re-running this script always
-- starts from a clean, matching schema (avoids "column does not exist"
-- errors if an old/partial version of a table already exists).
drop table if exists special_plans cascade;
drop table if exists monthly_passes cascade;
drop table if exists public_holidays cascade;
drop table if exists zone_tariffs cascade;
drop table if exists parking_sessions cascade;
drop table if exists waiting_queue cascade;
drop table if exists reservations cascade;
drop table if exists parking_lots cascade;
drop table if exists users cascade;

create extension if not exists "uuid-ossp";

-- ===== Users (manual auth — NOT supabase.auth) =====
create table if not exists users (
    id uuid primary key default uuid_generate_v4(),
    username text unique not null,
    password_hash text not null,
    email text,
    full_name text,
    user_type text not null default 'resident', -- resident | student | senior | guest | admin
    created_at timestamptz not null default now()
);

-- ===== Module 1: Parking lots =====
create table if not exists parking_lots (
    id uuid primary key default uuid_generate_v4(),
    name text not null,
    zone text not null check (zone in ('A','B','C')),
    latitude double precision not null,
    longitude double precision not null,
    total_slots int not null,
    available_slots int not null,
    opening_time text not null default '00:00',
    closing_time text not null default '23:59',
    is_24_hours boolean not null default true,
    is_active boolean not null default true
);

-- ===== Module 2: Reservations & waiting queue =====
create table if not exists reservations (
    id uuid primary key default uuid_generate_v4(),
    user_id uuid not null references users(id),
    parking_lot_id uuid not null references parking_lots(id),
    status text not null default 'pending', -- pending | confirmed | expired | cancelled | completed
    reserved_at timestamptz not null,
    expires_at timestamptz not null
);

create table if not exists waiting_queue (
    id uuid primary key default uuid_generate_v4(),
    user_id uuid not null references users(id),
    parking_lot_id uuid not null references parking_lots(id),
    position int not null,
    joined_at timestamptz not null,
    status text not null default 'waiting' -- waiting | notified | fulfilled | expired | cancelled
);

-- ===== Module 3: Parking sessions (history) =====
create table if not exists parking_sessions (
    id uuid primary key default uuid_generate_v4(),
    user_id uuid not null references users(id),
    parking_lot_id uuid not null references parking_lots(id),
    lot_number text not null,          -- e.g. "Zone A - Lot 15"
    start_time timestamptz not null,
    end_time timestamptz,
    duration_minutes int,
    fee numeric(10,2),
    used_monthly_pass boolean not null default false,
    special_plan_applied text,
    is_holiday boolean not null default false,
    status text not null default 'active' -- active | completed
);

-- ===== Module 4: Tariff management =====
create table if not exists zone_tariffs (
    id uuid primary key default uuid_generate_v4(),
    zone text unique not null,
    rate numeric(10,2) not null,
    block_hours numeric(4,1) not null,
    holiday_free boolean not null default false
);

create table if not exists monthly_passes (
    id uuid primary key default uuid_generate_v4(),
    user_id uuid not null references users(id),
    zone text not null,
    purchase_date date not null,
    expiry_date date not null,
    amount_paid numeric(10,2) not null,
    is_active boolean not null default true
);

create table if not exists special_plans (
    id uuid primary key default uuid_generate_v4(),
    name text not null,
    eligible_user_type text not null, -- matches users.user_type
    discount_percentage numeric(5,2) not null,
    zone text -- null = all zones
);

create table if not exists public_holidays (
    id uuid primary key default uuid_generate_v4(),
    date date unique not null,
    name text not null
);

-- ===== Seed data matching the assignment's spec =====
insert into zone_tariffs (zone, rate, block_hours, holiday_free) values
    ('A', 1.50, 2.0, false),
    ('B', 1.00, 5.0, false),
    ('C', 0.80, 8.0, true)
on conflict (zone) do nothing;

insert into special_plans (name, eligible_user_type, discount_percentage, zone) values
    ('Student discount', 'student', 20, null),
    ('Long-term resident discount', 'resident', 15, null),
    ('Senior citizen discount', 'senior', 25, null)
on conflict do nothing;

-- Malaysia public holidays for 2026 (Kuala Lumpur / Federal Territory calendar,
-- matching where the sample parking lots below are located). Sourced from the
-- official 2026 gazette. Seeded directly here rather than editable in-app,
-- matching how a real app treats holiday reference data as admin-managed.
insert into public_holidays (date, name) values
    ('2026-01-01', 'New Year''s Day'),
    ('2026-02-02', 'Thaipusam'),
    ('2026-02-03', 'Federal Territory Day'),
    ('2026-02-17', 'Chinese New Year'),
    ('2026-02-18', 'Chinese New Year Holiday'),
    ('2026-03-20', 'Hari Raya Aidilfitri Holiday'),
    ('2026-03-21', 'Hari Raya Aidilfitri'),
    ('2026-03-22', 'Hari Raya Aidilfitri Holiday'),
    ('2026-03-23', 'Hari Raya Aidilfitri Holiday'),
    ('2026-05-01', 'Labour Day'),
    ('2026-05-27', 'Hari Raya Haji'),
    ('2026-05-31', 'Wesak Day'),
    ('2026-06-01', 'Agong''s Birthday'),
    ('2026-06-02', 'Wesak Day Holiday'),
    ('2026-06-17', 'Awal Muharram'),
    ('2026-08-25', 'Prophet Muhammad''s Birthday'),
    ('2026-08-31', 'Merdeka Day'),
    ('2026-09-16', 'Malaysia Day'),
    ('2026-11-08', 'Deepavali'),
    ('2026-11-09', 'Deepavali Holiday'),
    ('2026-12-25', 'Christmas Day')
on conflict do nothing;

-- Example parking lots (Kuala Lumpur area) — replace with real data as needed
insert into parking_lots (name, zone, latitude, longitude, total_slots, available_slots, opening_time, closing_time, is_24_hours) values
    ('Suria KLCC Parking', 'A', 3.1578, 101.7114, 800, 210, '00:00', '23:59', true),
    ('Pavilion Kuala Lumpur Parking', 'A', 3.1490, 101.7133, 600, 0, '10:00', '22:00', false),
    ('Bukit Bintang Plaza Parking', 'A', 3.1466, 101.7106, 300, 55, '00:00', '23:59', true),
    ('Fahrenheit88 Parking', 'A', 3.1479, 101.7108, 250, 40, '10:00', '22:30', false),
    ('Lot 10 Shopping Centre Parking', 'A', 3.1462, 101.7104, 220, 12, '10:00', '22:00', false),
    ('TRX City Parking', 'A', 3.1428, 101.7183, 500, 300, '00:00', '23:59', true),
    ('KL Sentral Parking', 'B', 3.1348, 101.6869, 700, 260, '05:00', '23:30', false),
    ('Mid Valley Megamall Parking', 'B', 3.1177, 101.6774, 900, 150, '00:00', '23:59', true),
    ('The Gardens Mall Parking', 'B', 3.1180, 101.6770, 400, 90, '00:00', '23:59', true),
    ('Bangsar Village Parking', 'B', 3.1300, 101.6700, 260, 45, '08:00', '22:00', false),
    ('Brickfields Public Parking', 'B', 3.1290, 101.6860, 180, 20, '00:00', '23:59', true),
    ('Publika Solaris Dutamas Parking', 'B', 3.1690, 101.6570, 350, 130, '00:00', '23:59', true),
    ('Central Market Parking', 'C', 3.1439, 101.6960, 200, 60, '08:00', '22:00', false),
    ('Petaling Street Public Parking', 'C', 3.1430, 101.6960, 150, 0, '07:00', '23:00', false),
    ('Dataran Merdeka Public Parking', 'C', 3.1478, 101.6953, 180, 75, '00:00', '23:59', true),
    ('Chow Kit Public Parking', 'C', 3.1630, 101.6980, 140, 38, '06:00', '23:00', false),
    ('Titiwangsa Public Parking', 'C', 3.1740, 101.7010, 160, 100, '00:00', '23:59', true),
    ('Ampang Park Parking', 'C', 3.1610, 101.7220, 210, 65, '08:00', '22:00', false),
    ('Wangsa Walk Mall Parking', 'C', 3.2050, 101.7350, 300, 140, '00:00', '23:59', true),
    ('Sunway Putra Mall Parking', 'B', 3.1670, 101.6960, 380, 22, '10:00', '22:00', false)
on conflict do nothing;
