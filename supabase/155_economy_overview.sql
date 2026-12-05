-- Part 155: estate production overview and bonus stats, read from the same functions the game uses.
--   * cf_prod_parts: a resource's production bonus split by source (research, talents, VIP, title & looks, boosts,
--     alliance citadel and turf). The total is exactly what cf_accrue_player uses; any part not itemised shows as
--     'other', so the parts always add up to the real total.
--   * my_economy: per resource: plots and levels, base /h, bonus %, gross /h (the real tick formula), Food upkeep
--     (raw, cut %, effective), net /h, stock, protected (Storehouse) vs lootable, what a raid can take (30%), the
--     production boost timer, and the 10-hour store.
--   * my_bonus_stats: Economy, Development and Military stats with totals from cf_stat_snapshot (the battle and
--     speed numbers the game uses) and, where the parts are known, a breakdown by source.

CREATE OR REPLACE FUNCTION cf_prod_parts(p players, p_res text) RETURNS jsonb
LANGUAGE plpgsql STABLE SECURITY DEFINER SET search_path = public AS $$
DECLARE k text := upper(p_res) || '_YIELD'; turf numeric; tot numeric; parts jsonb; s numeric;
BEGIN
  turf := CASE WHEN cf_in_own_turf(p) THEN 15 ELSE 0 END;
  tot := turf + cf_research_bonus(p.id, k);
  parts := jsonb_build_object(
    'research', coalesce((p.research ->> k)::int, 0) * coalesce((SELECT per_level FROM research_nodes rn WHERE rn.key = k), (cf_research_def(k)).per_level)
                + cf_rstat(p.research, lower(p_res) || '_yield'),
    'talents', cf_talent_pct(p.talents, 'YIELD_' || upper(p_res)),
    'vip', cf_vip_pct(p.id, 'yield'),
    'title', cf_title_pct(p.id, 'prod'),
    'boost', coalesce(cf_boost_pct(p.id, 'prod'), 0),
    'alliance', coalesce(cf_citadel_bonus(p.id, k), 0) + turf);
  SELECT coalesce(sum(value::numeric), 0) INTO s FROM jsonb_each_text(parts);
  IF abs(tot - s) > 0.05 THEN parts := parts || jsonb_build_object('other', round(tot - s, 2)); END IF;
  RETURN jsonb_build_object('total', tot, 'parts', parts);
END $$;
REVOKE ALL ON FUNCTION cf_prod_parts(players, text) FROM PUBLIC, anon, authenticated;

CREATE OR REPLACE FUNCTION my_economy() RETURNS jsonb
LANGUAGE plpgsql STABLE SECURITY DEFINER SET search_path = public AS $$
DECLARE p players; res text; b text; works boolean; base bigint; pp jsonb; tot numeric; gross bigint; bal bigint; safe bigint;
        upk numeric; cut numeric; lv int[]; out jsonb := '[]'::jsonb; since timestamptz;
BEGIN
  SELECT * INTO p FROM players WHERE id = auth.uid();
  IF NOT FOUND THEN RETURN '{}'::jsonb; END IF;
  upk := cf_upkeep_hour(p); cut := cf_upkeep_cut(p);
  FOREACH res IN ARRAY ARRAY['food', 'timber', 'stone', 'gold'] LOOP
    b := CASE res WHEN 'food' THEN 'FARM' WHEN 'timber' THEN 'LUMBER' WHEN 'stone' THEN 'QUARRY' ELSE 'MINT' END;
    works := CASE res WHEN 'stone' THEN p.keep_level >= 5 WHEN 'gold' THEN p.keep_level >= 12 ELSE true END;
    base := cf_plot_yield(p, upper(res)) * works::int;
    pp := cf_prod_parts(p, res);
    tot := (pp ->> 'total')::numeric;
    gross := round(base * (1 + tot / 100.0));
    bal := (to_jsonb(p) ->> res)::bigint;
    safe := cf_vault_safe(p, res);
    lv := cf_plot_levels(p, b);
    since := (to_jsonb(p) ->> ('harvest_' || res || '_at'))::timestamptz;
    out := out || jsonb_build_object(
      'res', res, 'works', works, 'unlock_keep', CASE res WHEN 'stone' THEN 5 WHEN 'gold' THEN 12 ELSE 1 END,
      'plots', (SELECT coalesce(jsonb_agg(l), '[]'::jsonb) FROM unnest(lv) l WHERE l >= 1),
      'base', base, 'bonus_pct', tot, 'parts', pp -> 'parts',
      'bonus', gross - base, 'gross', gross,
      'upkeep', CASE WHEN res = 'food' THEN round(upk) ELSE 0 END,
      'net', gross - CASE WHEN res = 'food' THEN round(upk) ELSE 0 END,
      'stock', bal, 'protected', LEAST(bal, safe), 'safe_cap', safe, 'lootable', GREATEST(bal - safe, 0),
      'raid_takes', floor(GREATEST(bal - safe, 0) * 0.30),
      'since', since);
  END LOOP;
  RETURN jsonb_build_object('resources', out,
    'upkeep_raw', CASE WHEN cut < 100 THEN round(upk / (1 - cut / 100.0)) ELSE 0 END, 'upkeep_cut', cut, 'upkeep', round(upk),
    'boost_until', p.prod_boost_until, 'boost_pct', 25, 'in_turf', cf_in_own_turf(p), 'store_hours', 10, 'raid_pct', 30,
    'vault_bonus_pct', cf_rstat(p.research, 'vault'));
END $$;
REVOKE ALL ON FUNCTION my_economy() FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION my_economy() TO authenticated;

-- One stat row: total plus parts; anything not itemised shows as 'other'.
CREATE OR REPLACE FUNCTION cf_stat_row(p_key text, p_label text, p_total numeric, p_parts jsonb, p_unit text DEFAULT '%') RETURNS jsonb
LANGUAGE plpgsql IMMUTABLE AS $$
DECLARE s numeric; parts jsonb := coalesce(p_parts, '{}'::jsonb);
BEGIN
  SELECT coalesce(sum(value::numeric), 0) INTO s FROM jsonb_each_text(parts);
  IF jsonb_typeof(p_parts) = 'object' AND abs(coalesce(p_total, 0) - s) > 0.05 THEN
    parts := parts || jsonb_build_object('other', round(coalesce(p_total, 0) - s, 2));
  END IF;
  RETURN jsonb_build_object('key', p_key, 'label', p_label, 'total', round(coalesce(p_total, 0), 2), 'unit', p_unit,
                            'parts', CASE WHEN p_parts IS NULL THEN '{}'::jsonb ELSE parts END);
END $$;

CREATE OR REPLACE FUNCTION my_bonus_stats() RETURNS jsonb
LANGUAGE plpgsql STABLE SECURITY DEFINER SET search_path = public AS $$
DECLARE p players; snap jsonb; r jsonb; t jsonb; g jsonb; ats jsonb; hb jsonb; eco jsonb := '[]'; dev jsonb := '[]'; mil jsonb := '[]';
        res text; ak text; skill numeric; k text; a jsonb; d jsonb;
BEGIN
  SELECT * INTO p FROM players WHERE id = auth.uid();
  IF NOT FOUND THEN RETURN '{}'::jsonb; END IF;
  snap := cf_stat_snapshot(p, 'KINGDOM', false, false);
  r := coalesce(p.research, '{}'::jsonb); t := coalesce(p.talents, '{}'::jsonb); g := coalesce(p.gear_stats, '{}'::jsonb);
  ats := cf_atech_sheet(p.id);
  hb := cf_stats_add(cf_stats_add(cf_hero_bonus(p, false), cf_talent_battle(t)), cf_skill_battle(p, false));

  -- Economy & production
  FOREACH res IN ARRAY ARRAY['food', 'timber', 'stone', 'gold'] LOOP
    a := cf_prod_parts(p, res);
    eco := eco || cf_stat_row('prod_' || res, initcap(CASE res WHEN 'timber' THEN 'wood' ELSE res END) || ' production', (a ->> 'total')::numeric, a -> 'parts');
  END LOOP;
  skill := CASE WHEN cf_skill_live(p.skill_state, 'ACT_E02') THEN 100 ELSE 0 END;
  FOREACH res IN ARRAY ARRAY['food', 'timber', 'stone', 'gold'] LOOP
    ak := CASE res WHEN 'timber' THEN 'wood' ELSE res END;
    eco := eco || cf_stat_row('gather_' || res, 'Gathering speed: ' || initcap(ak), (snap ->> ('gather_' || res))::numeric,
      jsonb_build_object('research', cf_rstat(r, 'gather_' || res), 'talents', cf_talent_pct(t, 'STEWARDS'), 'gear', cf_gear_stat(g, 'gather_speed'),
        'heroes', coalesce((hb ->> ('gather_' || res))::numeric, 0), 'title', cf_title_pct(p.id, 'gather') - cf_vip_pct(p.id, 'gather'),
        'vip', cf_vip_pct(p.id, 'gather'), 'boost', skill, 'alliance', cf_ats(ats, 'gather_' || ak || '_speed_pct')));
  END LOOP;
  eco := eco || cf_stat_row('upkeep_cut', 'Troop upkeep reduction', cf_upkeep_cut(p),
    jsonb_build_object('buildings', 2 * cf_plots_at(p, 'FARM', 25), 'talents', LEAST(GREATEST(coalesce((t ->> 'STEWARDS')::int, 0), 0), 30) * 0.5,
      'vip', (ARRAY[0, 0, 0, 0, 0, 2, 3, 4, 5, 6, 8, 10])[LEAST(GREATEST(cf_vip_level(p.vip_points), 1), 12)] * (cf_vip_level(p.vip_points) >= 1)::int,
      'boost', CASE WHEN p.ration_until > now() THEN 10 ELSE 0 END,
      'alliance', CASE WHEN cf_in_own_turf(p) THEN 7 ELSE 0 END + cf_atech(p.id, 'upkeep_reduction_pct')));
  eco := eco || cf_stat_row('vault', 'Storehouse protection', cf_rstat(r, 'vault') + CASE WHEN cf_skill_live(p.skill_state, 'ACT_B03') THEN 100 ELSE 0 END,
    jsonb_build_object('research', cf_rstat(r, 'vault'), 'boost', CASE WHEN cf_skill_live(p.skill_state, 'ACT_B03') THEN 100 ELSE 0 END));

  -- Estate development
  dev := dev || cf_stat_row('build_speed', 'Construction speed', (snap ->> 'build_speed')::numeric,
    jsonb_build_object('research', coalesce((r ->> 'MASONRY')::int, 0) * coalesce((SELECT per_level FROM research_nodes WHERE key = 'MASONRY'), (cf_research_def('MASONRY')).per_level) + cf_rstat(r, 'build_speed'),
      'talents', cf_talent_pct(t, 'MASONS'), 'gear', cf_gear_stat(g, 'build_speed'), 'buildings', LEAST(GREATEST(p.academy_level, 1), 5),
      'title', cf_title_pct(p.id, 'eco') - cf_vip_pct(p.id, 'build_speed'), 'vip', cf_vip_pct(p.id, 'build_speed'),
      'alliance', cf_atech(p.id, 'construction_speed_pct')));
  dev := dev || cf_stat_row('research_speed', 'Research speed', (snap ->> 'research_speed')::numeric,
    jsonb_build_object('research', cf_rstat(r, 'research_speed'), 'buildings', GREATEST(p.academy_level, 1), 'talents', cf_talent_pct(t, 'SCHOLARS'),
      'gear', cf_gear_stat(g, 'research_speed'), 'title', cf_title_pct(p.id, 'research') - cf_vip_pct(p.id, 'research'),
      'vip', cf_vip_pct(p.id, 'research'), 'alliance', cf_ats(ats, 'research_speed_pct')));
  dev := dev || cf_stat_row('train_speed', 'Troop training speed', (snap ->> 'train_speed')::numeric,
    jsonb_build_object('research', coalesce((r ->> 'DRILL_DOCTRINE')::int, 0) * coalesce((SELECT per_level FROM research_nodes WHERE key = 'DRILL_DOCTRINE'), (cf_research_def('DRILL_DOCTRINE')).per_level) + cf_rstat(r, 'train_speed'),
      'talents', cf_talent_pct(t, 'DRILLMASTERS'), 'gear', cf_gear_stat(g, 'train_speed'), 'vip', cf_vip_pct(p.id, 'train'),
      'title', cf_title_pct(p.id, 'train'), 'boost', coalesce(cf_boost_pct(p.id, 'train'), 0) + CASE WHEN cf_skill_live(p.skill_state, 'ACT_B02') THEN 20 ELSE 0 END,
      'alliance', coalesce(cf_citadel_bonus(p.id, 'DRILL_DOCTRINE'), 0)));
  dev := dev || cf_stat_row('march_speed', 'March speed', (snap ->> 'march_speed')::numeric,
    jsonb_build_object('research', coalesce((r ->> 'CARTOGRAPHY')::int, 0) * coalesce((SELECT per_level FROM research_nodes WHERE key = 'CARTOGRAPHY'), (cf_research_def('CARTOGRAPHY')).per_level) + cf_rstat(r, 'march_speed'),
      'talents', cf_talent_pct(t, 'LOGISTICS'), 'gear', cf_gear_stat(g, 'march_speed'), 'vip', cf_vip_pct(p.id, 'march'),
      'title', cf_title_pct(p.id, 'march'), 'heroes', coalesce((cf_hero_bonus(p) ->> 'march_speed')::numeric, 0), 'alliance', cf_ats(ats, 'march_speed_pct')));
  dev := dev || cf_stat_row('beds', 'Hospital beds', (snap ->> 'beds')::numeric, NULL, '');
  dev := dev || cf_stat_row('helps', 'Alliance helps', (snap ->> 'helps')::numeric, NULL, '');

  -- Military & combat
  a := cf_atk_parts(p, 'KINGDOM'); d := cf_def_parts(p);
  mil := mil || cf_stat_row('atk', 'Troop attack (all)', (snap -> 'battle' ->> 'atk')::numeric,
    jsonb_build_object('research', (a ->> 'research')::numeric + cf_rstat(r, 'atk_global'), 'talents', (a ->> 'talents')::numeric, 'gear', (a ->> 'gear')::numeric,
      'title', (a ->> 'title')::numeric, 'vip', (a ->> 'vip')::numeric, 'alliance', (a ->> 'alliance')::numeric,
      'boost', CASE WHEN p.frenzy_until > now() THEN 5 ELSE 0 END + CASE WHEN p.horn_until > now() THEN 10 ELSE 0 END));
  mil := mil || cf_stat_row('def', 'Troop defense (all)', (snap -> 'battle' ->> 'def')::numeric,
    jsonb_build_object('research', (d ->> 'research')::numeric + cf_rstat(r, 'def_global'), 'talents', (d ->> 'talents')::numeric, 'gear', (d ->> 'gear')::numeric,
      'title', (d ->> 'title')::numeric, 'vip', (d ->> 'vip')::numeric, 'alliance', (d ->> 'alliance')::numeric,
      'boost', CASE WHEN p.ward_until > now() THEN 10 ELSE 0 END));
  mil := mil || cf_stat_row('hp', 'Troop HP (all)', (snap -> 'battle' ->> 'hp')::numeric,
    jsonb_build_object('research', cf_rstat(r, 'hp_global'), 'talents', cf_talent_pct(t, 'VITALITY'), 'gear', cf_gear_stat(g, 'hp_all'),
      'title', cf_title_pct(p.id, 'hp') - cf_vip_pct(p.id, 'hp'), 'vip', cf_vip_pct(p.id, 'hp'), 'alliance', cf_ats(ats, 'all_troop_hp_pct'),
      'lord', cf_lord_level(p.honor), 'looks', CASE WHEN p.starter_skin THEN 2 ELSE 0 END));
  FOREACH k IN ARRAY ARRAY['infantry', 'cavalry', 'archers', 'mages', 'siege'] LOOP
    mil := mil || cf_stat_row('atk_' || k, initcap(CASE k WHEN 'archers' THEN 'ranged' WHEN 'mages' THEN 'mage' ELSE k END) || ' attack', (snap ->> ('atk_' || k))::numeric, NULL);
    mil := mil || cf_stat_row('def_' || k, initcap(CASE k WHEN 'archers' THEN 'ranged' WHEN 'mages' THEN 'mage' ELSE k END) || ' defense', (snap ->> ('def_' || k))::numeric, NULL);
    mil := mil || cf_stat_row('hp_' || k, initcap(CASE k WHEN 'archers' THEN 'ranged' WHEN 'mages' THEN 'mage' ELSE k END) || ' HP', (snap ->> ('hp_' || k))::numeric, NULL);
  END LOOP;
  mil := mil || cf_stat_row('dealt', 'Damage dealt', (snap -> 'battle' ->> 'dealt')::numeric, NULL);
  mil := mil || cf_stat_row('red', 'Damage reduction', (snap -> 'battle' ->> 'red')::numeric, NULL);
  mil := mil || cf_stat_row('march_cap', 'March size', (snap ->> 'march_cap')::numeric, NULL, '');
  mil := mil || cf_stat_row('rally_cap', 'Rally capacity', (snap ->> 'rally_cap')::numeric, NULL, '');
  mil := mil || cf_stat_row('march_slots', 'March slots', (snap ->> 'march_slots')::numeric, NULL, '');
  mil := mil || cf_stat_row('trap_atk', 'Trap attack', (snap ->> 'trap_atk')::numeric, NULL);
  mil := mil || cf_stat_row('trap_hp', 'Trap HP', (snap -> 'battle' ->> 'trap_hp')::numeric, NULL);
  mil := mil || cf_stat_row('trap_cap', 'Trap capacity', (snap ->> 'trap_cap')::numeric, NULL, '');

  RETURN jsonb_build_object('groups', jsonb_build_array(
    jsonb_build_object('key', 'ECONOMY', 'title', 'Economy & Production', 'stats', eco),
    jsonb_build_object('key', 'DEVELOPMENT', 'title', 'Estate Development', 'stats', dev),
    jsonb_build_object('key', 'MILITARY', 'title', 'Military & Combat', 'stats', mil)),
    'vip', cf_vip_level(p.vip_points));
END $$;
REVOKE ALL ON FUNCTION my_bonus_stats() FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION my_bonus_stats() TO authenticated;
