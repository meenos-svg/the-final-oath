-- Part 157: faster battles and no more resolver deadlocks (found by the stress-test bot war).
--
-- Measured per castle raid before: ~360 ms, of which ~190 ms was cf_sim_buffs building the WHOLE stat
-- snapshot (economy, speeds, beds...) twice just to read its 'battle' part, and ~0.4 ms per cf_rstat call
-- (it ran cf_stat_weight over every research node each time).
--
--   1. cf_battle_buffs: only the battle part of cf_stat_snapshot (same numbers, same caps); cf_sim_buffs uses it.
--   2. research_want_nodes: cf_stat_weight worked out once per (stat wanted, research node); cf_rstat reads it.
--      Rebuilt by a trigger when research_nodes changes. If cf_stat_weight is ever changed, run cf_rebuild_rstat().
--   3. resolve_due_battles: one resolver at a time (advisory lock). The app and the 30 s server tick both call it;
--      two at once deadlocked on castle rows. A caller that finds it busy returns 0 — the running one does the work.
--   4. alliances.member_count may go above 30 (the game allows 50 + alliance tech; the 31st join failed).

-- ===== 1. battle buffs =====
CREATE OR REPLACE FUNCTION cf_battle_buffs(p players, p_target text, p_rally boolean, p_home boolean) RETURNS jsonb
LANGUAGE plpgsql STABLE SECURITY DEFINER SET search_path = public AS $$
DECLARE r jsonb := coalesce(p.research, '{}'::jsonb); g jsonb := coalesce(p.gear_stats, '{}'::jsonb); t jsonb := coalesce(p.talents, '{}'::jsonb);
  b jsonb; cap jsonb; k text; atk0 numeric; turf numeric := 0; def0 numeric; hp0 numeric; heroes numeric := 0; hb jsonb;
  ats jsonb := cf_atech_sheet(p.id);
BEGIN
  -- kept line for line with cf_stat_snapshot's battle section
  hb := cf_stats_add(cf_stats_add(cf_hero_bonus(p, p_home), cf_talent_battle(t)), cf_skill_battle(p, p_home));
  turf := CASE WHEN p_home AND cf_in_own_turf(p) THEN cf_ats(ats, 'territory_combat_atk_pct') ELSE 0 END;
  cap := jsonb_build_object(
    'def_archers', 1.5 * cf_plots_at(p, 'LUMBER', 25), 'def_siege', 1.5 * cf_plots_at(p, 'LUMBER', 25),
    'hp_infantry', 1.5 * cf_plots_at(p, 'QUARRY', 25), 'trap_hp', 1.5 * cf_plots_at(p, 'QUARRY', 25),
    'atk_cavalry', 1.5 * cf_plots_at(p, 'MINT', 25), 'atk_mages', 1.5 * cf_plots_at(p, 'MINT', 25));
  atk0 := cf_parts_sum(cf_atk_parts(p, p_target)) + cf_rstat(r, 'atk_global')
        + CASE WHEN p.frenzy_until > now() THEN 5 ELSE 0 END + CASE WHEN p.horn_until > now() THEN 10 ELSE 0 END
        + turf + CASE WHEN p_home THEN cf_ats(ats, 'garrison_atk_pct') ELSE 0 END;
  def0 := cf_parts_sum(cf_def_parts(p)) + cf_rstat(r, 'def_global') + CASE WHEN p.ward_until > now() THEN 10 ELSE 0 END
        + turf + CASE WHEN p_home THEN cf_ats(ats, 'garrison_atk_pct') ELSE 0 END;
  hp0 := cf_lord_level(p.honor) + CASE WHEN p_home THEN p.keep_level ELSE 0 END
       + cf_rstat(r, 'hp_global') + cf_gear_stat(g, 'hp_all') + cf_talent_pct(t, 'VITALITY') + heroes + cf_title_pct(p.id, 'hp')
       + cf_ats(ats, 'all_troop_hp_pct') + CASE WHEN p_home THEN cf_ats(ats, 'garrison_hp_pct') ELSE 0 END
       + CASE WHEN p.starter_skin THEN 2 ELSE 0 END;
  b := jsonb_build_object('atk', atk0 + heroes, 'def', def0 + heroes, 'hp', hp0,
    'dealt', CASE WHEN p_rally THEN 18 ELSE 0 END + cf_rstat(r, 'dealt'),
    'red', cf_rstat(r, 'red') + coalesce((hb->>'red')::numeric, 0),
    'flank', coalesce((hb->>'flank')::numeric, 0), 'vs_infantry', coalesce((hb->>'vs_infantry')::numeric, 0),
    'pierce', cf_rstat(r, 'pierce') + cf_gear_stat(g, 'lethality') + coalesce((hb->>'lethality')::numeric, 0),
    'charge', cf_rstat(r, 'charge'), 'breach', cf_rstat(r, 'breach'),
    'trap_hp', cf_rstat(r, 'trap_hp') + (cap->>'trap_hp')::numeric + coalesce((hb->>'trap_hp')::numeric, 0),
    'hp_infantry', (cap->>'hp_infantry')::numeric, 'wall_buff', p.wall_level * 3,
    'hp_mages', cf_rstat(r, 'hp_mages'), 'pierce_mages', cf_rstat(r, 'pierce_mages') + coalesce((hb->>'pierce_mages')::numeric, 0),
    'dealt_mages', cf_rstat(r, 'spell'), 'siege_walls', cf_tstat(t, 'siege_vs_walls'),
    'skill_names', coalesce(hb->'names', '[]'::jsonb));
  FOREACH k IN ARRAY cf_troop_keys() LOOP
    b := b || jsonb_build_object(
      'atk_' || k, cf_ats(ats, cf_atech_class(k) || '_atk_pct') + cf_rstat(r, 'atk_' || k) + cf_gear_stat(g, 'atk_' || k)
                   + coalesce((cap->>('atk_' || k))::numeric, 0) + coalesce((hb->>('atk_' || k))::numeric, 0),
      'def_' || k, cf_ats(ats, cf_atech_class(k) || '_def_pct') + cf_rstat(r, 'def_' || k) + cf_gear_stat(g, 'def_' || k)
                   + coalesce((cap->>('def_' || k))::numeric, 0) + coalesce((hb->>('def_' || k))::numeric, 0),
      'hp_' || k, cf_ats(ats, cf_atech_class(k) || '_hp_pct') + coalesce((b->>('hp_' || k))::numeric, 0)
                  + coalesce((hb->>('hp_' || k))::numeric, 0) + CASE WHEN k <> 'mages' THEN cf_rstat(r, 'hp_' || k) ELSE 0 END,
      'dealt_' || k, coalesce((b->>('dealt_' || k))::numeric, 0) + coalesce((hb->>('dealt_' || k))::numeric, 0),
      'skill_' || k, coalesce((hb->>('skill_' || k))::numeric, 0));
  END LOOP;
  RETURN b || jsonb_build_object('red', LEAST((b->>'red')::numeric, cf_cap('red')),
    'pierce', LEAST((b->>'pierce')::numeric, cf_cap('pierce')),
    'pierce_mages', LEAST((b->>'pierce_mages')::numeric, cf_cap('pierce_mages') - LEAST((b->>'pierce')::numeric, cf_cap('pierce'))));
END $$;
REVOKE ALL ON FUNCTION cf_battle_buffs(players, text, boolean, boolean) FROM PUBLIC, anon, authenticated;

CREATE OR REPLACE FUNCTION cf_sim_buffs(p players, p_target text, p_rally boolean, p_home boolean) RETURNS jsonb
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  SELECT cf_battle_buffs(p, p_target, p_rally, p_home)
$$;

-- ===== 2. research stat lookup =====
CREATE TABLE IF NOT EXISTS research_want_nodes (
  want      text NOT NULL,
  node_key  text NOT NULL,
  per_level numeric NOT NULL,
  max_level int NOT NULL,
  weight    numeric NOT NULL,
  PRIMARY KEY (want, node_key)
);
ALTER TABLE research_want_nodes ENABLE ROW LEVEL SECURITY;   -- read only through cf_rstat

CREATE OR REPLACE FUNCTION cf_rebuild_rstat() RETURNS int
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE n int;
BEGIN
  DELETE FROM research_want_nodes;
  INSERT INTO research_want_nodes (want, node_key, per_level, max_level, weight)
  SELECT w.want, n.key, n.per_level, n.max_level, cf_stat_weight(w.want, n.stat)
    FROM (SELECT DISTINCT stat AS want FROM research_nodes
          UNION SELECT unnest(ARRAY['build_speed','research_speed','heal_speed','heal_cost','food_yield','timber_yield','stone_yield',
            'gold_yield','gather_food','gather_timber','gather_stone','gather_gold','load','atk_infantry','atk_pikemen','atk_cavalry',
            'atk_archers','atk_mages','spell','def_mages','hp_mages','pierce_mages','atk_siege','def_infantry','def_pikemen','hp_infantry',
            'hp_pikemen','def_cavalry','hp_cavalry','def_archers','def_siege','hp_archers','hp_siege','atk_global','def_global','hp_global',
            'trap_atk','trap_hp','trap_cap','trap_build_speed','trap_repair_speed','trap_repair_cost','trap_recover','dealt','red','pierce'])) w
    CROSS JOIN research_nodes n
   WHERE cf_stat_weight(w.want, n.stat) <> 0;
  GET DIAGNOSTICS n = ROW_COUNT;
  RETURN n;
END $$;
REVOKE ALL ON FUNCTION cf_rebuild_rstat() FROM PUBLIC, anon, authenticated;

CREATE OR REPLACE FUNCTION cf_rstat_rebuild_trg() RETURNS trigger
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$ BEGIN PERFORM cf_rebuild_rstat(); RETURN NULL; END $$;
DROP TRIGGER IF EXISTS trg_research_nodes_rstat ON research_nodes;
CREATE TRIGGER trg_research_nodes_rstat AFTER INSERT OR UPDATE OR DELETE OR TRUNCATE ON research_nodes
  FOR EACH STATEMENT EXECUTE FUNCTION cf_rstat_rebuild_trg();

SELECT cf_rebuild_rstat();

-- same result as before: only the (want, node) pairs with a weight are stored, so a missing want sums to 0
CREATE OR REPLACE FUNCTION cf_rstat(p_research jsonb, p_want text) RETURNS numeric
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  SELECT coalesce(sum(LEAST(GREATEST(coalesce((p_research->>w.node_key)::int, 0), 0), w.max_level) * w.per_level * w.weight), 0)
    FROM research_want_nodes w WHERE w.want = p_want
$$;

-- ===== 3. one resolver at a time =====
DO $$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_proc WHERE proname = 'cf_resolve_due_battles_work' AND pronamespace = 'public'::regnamespace) THEN
    ALTER FUNCTION resolve_due_battles() RENAME TO cf_resolve_due_battles_work;
  END IF;
END $$;
REVOKE ALL ON FUNCTION cf_resolve_due_battles_work() FROM PUBLIC, anon, authenticated;

CREATE OR REPLACE FUNCTION resolve_due_battles() RETURNS integer
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
BEGIN
  IF auth.uid() IS NULL THEN RAISE EXCEPTION 'Not signed in'; END IF;
  -- the app polls this and the server tick runs it every 30 s; only one may work at a time (held until commit)
  IF NOT pg_try_advisory_xact_lock(hashtext('cf_resolve_due_battles')) THEN RETURN 0; END IF;
  RETURN cf_resolve_due_battles_work();
END $$;
REVOKE ALL ON FUNCTION resolve_due_battles() FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION resolve_due_battles() TO authenticated;

-- ===== 4. alliance size =====
ALTER TABLE alliances DROP CONSTRAINT IF EXISTS alliances_member_count_check;
ALTER TABLE alliances ADD CONSTRAINT alliances_member_count_check CHECK (member_count >= 0 AND member_count <= 200);
