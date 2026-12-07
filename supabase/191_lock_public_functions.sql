-- 191: Supabase advisor "Public Can Execute SECURITY DEFINER Function" (15 functions).
--   Trigger functions (run by their triggers, never called directly): no API access at all.
--   cf_realm_visible (used inside read policies) and the Discord bot lookups: signed-in callers only.
--   If the Discord bot calls bot_alliance / bot_leaderboard / bot_player with the anon key it now needs a
--   signed-in key (or a grant back to anon).

REVOKE ALL ON FUNCTION cf_build_release_trg(), cf_rally_card(), cf_rally_defaults(), cf_rally_join_rules(), cf_rally_pool(),
  cf_rally_stragglers(), cf_rstat_rebuild_trg(), cf_turf_banner_trg(), cf_turf_gate_trg(), cf_turf_tribute_trg(), cf_turf_war_trg()
  FROM PUBLIC, anon, authenticated;

REVOKE ALL ON FUNCTION cf_realm_visible(text), bot_alliance(text), bot_leaderboard(), bot_player(text) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION cf_realm_visible(text), bot_alliance(text), bot_leaderboard(), bot_player(text) TO authenticated, service_role;
