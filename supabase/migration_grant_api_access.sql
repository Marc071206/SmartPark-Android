-- Newer Supabase projects no longer give the API roles (anon, authenticated)
-- access to tables created in the SQL editor. The app talks to the database
-- with the anon key, so without these grants every request fails with
-- "permission denied for table ...". Run this after the other SQL files.

grant usage on schema public to anon, authenticated;

grant select, insert, update, delete on all tables in schema public to anon, authenticated;
grant usage, select on all sequences in schema public to anon, authenticated;

-- Tables added by future migrations get the same access automatically.
alter default privileges in schema public
    grant select, insert, update, delete on tables to anon, authenticated;
alter default privileges in schema public
    grant usage, select on sequences to anon, authenticated;
