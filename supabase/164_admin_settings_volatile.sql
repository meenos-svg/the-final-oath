-- Part 164: the admin panel's Realm migration and Bots sections failed with
-- "cannot execute SELECT FOR UPDATE in a read-only transaction": both settings readers were STABLE, so PostgREST
-- ran them read-only, but they check the caller with cf_admin_me(), which locks the admin's row.
ALTER FUNCTION admin_migration_settings() VOLATILE;
ALTER FUNCTION admin_bot_settings() VOLATILE;
