-- 193: Tighten access (Supabase advisor). The Discord bot's bot_* lookups are left as they are (192).
--   1. 21 internal cf_* SECURITY DEFINER helpers: no direct API calls by signed-in users (only other server
--      functions use them). Kept callable: cf_in_room and cf_realm_visible (read policies use them) and
--      cf_title_pct (called by two SECURITY INVOKER helpers).
--   2. The 8 read policies that applied to everyone (role "public", so also the anon key without signing in)
--      now apply to signed-in players only.
--   3. The two plpgsql functions without a fixed search_path get one. The 283 small SQL helpers keep none on
--      purpose (part 150): a fixed path stops Postgres inlining them, which would slow battles and the map.

REVOKE ALL ON FUNCTION
  cf_alliance_chat_mute(), cf_boost_pct(uuid, text), cf_chat_sender_frame(), cf_cit_level(uuid, text),
  cf_citadel_bonus(uuid, text), cf_decor_has(uuid, text), cf_decor_pct(uuid, text), cf_direct_chat_line(),
  cf_district_humans(text, integer), cf_district_launched(text), cf_district_pct(uuid, text), cf_emptiest_district(text),
  cf_march_units(integer, integer, integer, integer, uuid), cf_origin_realm(uuid), cf_realm_war_of(text),
  cf_route_units_s(text, uuid, boolean, integer, integer, integer, integer, integer, integer),
  cf_route_units(text, uuid, boolean, integer, integer, integer, integer), cf_siege_open_for(text, uuid),
  cf_structure_slots(text), cf_tag(uuid), cf_war_truce(players, players)
  FROM PUBLIC, anon, authenticated;

ALTER POLICY castle_reinforcements_read ON castle_reinforcements TO authenticated;
ALTER POLICY decor_items_read ON decor_items TO authenticated;
ALTER POLICY gear_items_read ON gear_items TO authenticated;
ALTER POLICY player_decor_own ON player_decor TO authenticated;
ALTER POLICY "read realms" ON realms TO authenticated;
ALTER POLICY research_nodes_read ON research_nodes TO authenticated;
ALTER POLICY talent_nodes_read ON talent_nodes TO authenticated;
ALTER POLICY trade_log_read ON trade_log TO authenticated;

DO $p$
DECLARE f record;
BEGIN
  FOR f IN SELECT p.oid::regprocedure AS sig FROM pg_proc p JOIN pg_language l ON l.oid = p.prolang
            WHERE p.pronamespace = 'public'::regnamespace AND p.prokind = 'f' AND l.lanname = 'plpgsql'
              AND (p.proconfig IS NULL OR NOT EXISTS (SELECT 1 FROM unnest(p.proconfig) c WHERE c LIKE 'search_path=%')) LOOP
    EXECUTE format('ALTER FUNCTION %s SET search_path = public, extensions', f.sig);
  END LOOP;
END $p$;
