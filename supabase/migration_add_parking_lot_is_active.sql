-- Run this ONCE in Supabase SQL Editor for an existing SmartPark database.
-- It enables soft deletion of parking lots while preserving reservations and history.

alter table public.parking_lots
    add column if not exists is_active boolean not null default true;

-- Existing parking lots remain visible/active.
update public.parking_lots
set is_active = true
where is_active is null;
