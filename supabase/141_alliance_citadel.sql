-- Part 141: the Alliance Citadel (stronghold phase 1).
--
--   Stronghold levels 1-5, upgraded by officers and paid from the Alliance Treasury.
--   Citadel buildings inside the stronghold, each with its own level (capped by the stronghold level):
--     GRANARY (Lv 1)  food      QUARRY (Lv 1) stone     MINT (Lv 2)   gold
--     LUMBER  (Lv 3)  timber    DRILL  (Lv 4) Lord XP   SCOUTS (Lv 5) Pearls only
--   Troop jobs (1, 4 or 8 hours): the troops leave home and work; when the job ends what it produced
--   goes into the Treasury and the worker gets Pearls, a reward box (loot source CITADEL_BOX) and the
--   troops back. Per hour, 4 h pays x1.15 and 8 h x1.35. Troop power above 10,000 x building level
--   earns nothing more, so a small player can fill a job.
--   Passive buffs while the stronghold stands: +1% per building level to food / stone / gold / timber
--   production and (Drill Yard) training speed.
--   Pending Upgrades: officers queue upgrades, start one when the Treasury can pay, and every spend is
--   posted in alliance chat. One upgrade builds at a time.
--   Limits: 2 jobs at a time (3 at VIP 8), 20 workers per building, a 24-hour wait after joining,
--   no new jobs while the stronghold is under siege, Pearls capped per day, bots never work.
--   If the stronghold falls, running jobs end and pay for the hours already worked.
--
-- Run after part 140.

-- ===== tables =====
CREATE TABLE IF NOT EXISTS citadel_state (
  alliance_id uuid PRIMARY KEY REFERENCES alliances(id) ON DELETE CASCADE,
  food bigint NOT NULL DEFAULT 0, timber bigint NOT NULL DEFAULT 0,
  stone bigint NOT NULL DEFAULT 0, gold bigint NOT NULL DEFAULT 0,
  preferred text,
  updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS citadel_buildings (
  alliance_id uuid NOT NULL REFERENCES alliances(id) ON DELETE CASCADE,
  kind text NOT NULL,
  level int NOT NULL DEFAULT 1,
  PRIMARY KEY (alliance_id, kind)
);

CREATE TABLE IF NOT EXISTS citadel_upgrades (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  alliance_id uuid NOT NULL REFERENCES alliances(id) ON DELETE CASCADE,
  target text NOT NULL,                     -- STRONGHOLD or a building kind
  to_level int NOT NULL,
  cost jsonb NOT NULL,
  status text NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING','BUILDING','DONE')),
  created_by uuid REFERENCES players(id) ON DELETE SET NULL,
  created_at timestamptz NOT NULL DEFAULT now(),
  started_at timestamptz, finishes_at timestamptz, done_at timestamptz
);
CREATE INDEX IF NOT EXISTS citadel_upgrades_alliance ON citadel_upgrades (alliance_id, status);

CREATE TABLE IF NOT EXISTS citadel_jobs (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  alliance_id uuid NOT NULL REFERENCES alliances(id) ON DELETE CASCADE,
  player_id uuid NOT NULL REFERENCES players(id) ON DELETE CASCADE,
  kind text NOT NULL,
  hours int NOT NULL CHECK (hours IN (1, 4, 8)),
  troops jsonb NOT NULL,
  troop_power bigint NOT NULL,
  building_level int NOT NULL,
  started_at timestamptz NOT NULL DEFAULT now(),
  ends_at timestamptz NOT NULL,
  status text NOT NULL DEFAULT 'RUNNING' CHECK (status IN ('RUNNING','DONE')),
  worked numeric,                           -- share of the job actually worked (1 = all of it)
  treasury jsonb,                           -- what it added to the Treasury
  reward jsonb,                             -- what the worker got
  seen boolean NOT NULL DEFAULT false
);
CREATE INDEX IF NOT EXISTS citadel_jobs_running ON citadel_jobs (status, ends_at);
CREATE INDEX IF NOT EXISTS citadel_jobs_player ON citadel_jobs (player_id, started_at DESC);
CREATE INDEX IF NOT EXISTS citadel_jobs_alliance ON citadel_jobs (alliance_id, started_at DESC);

ALTER TABLE citadel_state     ENABLE ROW LEVEL SECURITY;
ALTER TABLE citadel_buildings ENABLE ROW LEVEL SECURITY;
ALTER TABLE citadel_upgrades  ENABLE ROW LEVEL SECURITY;
ALTER TABLE citadel_jobs      ENABLE ROW LEVEL SECURITY;
-- No policies: everything goes through the functions below.

ALTER TABLE players ADD COLUMN IF NOT EXISTS pearls bigint NOT NULL DEFAULT 0;
ALTER TABLE players ADD COLUMN IF NOT EXISTS pearls_day date;
ALTER TABLE players ADD COLUMN IF NOT EXISTS pearls_today int NOT NULL DEFAULT 0;

-- ===== numbers =====
-- Stronghold level that opens a building.
CREATE OR REPLACE FUNCTION cf_cit_unlock(p_kind text) RETURNS int
LANGUAGE sql IMMUTABLE AS $$
  SELECT CASE p_kind WHEN 'GRANARY' THEN 1 WHEN 'QUARRY' THEN 1 WHEN 'MINT' THEN 2
                     WHEN 'LUMBER' THEN 3 WHEN 'DRILL' THEN 4 WHEN 'SCOUTS' THEN 5 END
$$;

CREATE OR REPLACE FUNCTION cf_cit_kinds() RETURNS text[]
LANGUAGE sql IMMUTABLE AS $$ SELECT ARRAY['GRANARY','QUARRY','MINT','LUMBER','DRILL','SCOUTS'] $$;

-- What a 1-hour job with a full troop load makes at building level 1.
CREATE OR REPLACE FUNCTION cf_cit_yield(p_kind text, OUT res text, OUT amt int)
LANGUAGE sql IMMUTABLE AS $$
  SELECT x.r, x.a FROM (VALUES ('GRANARY','food',6000), ('QUARRY','stone',4000), ('MINT','gold',2500),
                               ('LUMBER','timber',6000), ('DRILL','xp',1500), ('SCOUTS',NULL,0)) x(k, r, a)
   WHERE x.k = p_kind
$$;

CREATE OR REPLACE FUNCTION cf_cit_hours_mult(p_hours int) RETURNS numeric
LANGUAGE sql IMMUTABLE AS $$ SELECT CASE p_hours WHEN 1 THEN 1.0 WHEN 4 THEN 4.6 WHEN 8 THEN 10.8 ELSE 0 END $$;

CREATE OR REPLACE FUNCTION cf_cit_power_cap(p_level int) RETURNS bigint
LANGUAGE sql IMMUTABLE AS $$ SELECT 10000::bigint * GREATEST(p_level, 1) $$;

CREATE OR REPLACE FUNCTION cf_cit_pearls_cap(p_sh_level int) RETURNS int
LANGUAGE sql IMMUTABLE AS $$ SELECT 250 + 75 * (GREATEST(p_sh_level, 1) - 1) $$;

-- Cost and build time to bring the stronghold to a level.
CREATE OR REPLACE FUNCTION cf_sh_cost(p_level int) RETURNS jsonb
LANGUAGE sql IMMUTABLE AS $$
  SELECT CASE p_level
    WHEN 2 THEN '{"food":300000,"stone":300000}'::jsonb
    WHEN 3 THEN '{"food":600000,"stone":800000,"gold":200000}'::jsonb
    WHEN 4 THEN '{"food":1500000,"timber":1000000,"stone":2000000,"gold":500000}'::jsonb
    WHEN 5 THEN '{"food":3000000,"timber":2000000,"stone":4000000,"gold":1000000}'::jsonb
    ELSE NULL END
$$;
CREATE OR REPLACE FUNCTION cf_sh_secs(p_level int) RETURNS int
LANGUAGE sql IMMUTABLE AS $$ SELECT CASE p_level WHEN 2 THEN 4 WHEN 3 THEN 8 WHEN 4 THEN 16 WHEN 5 THEN 24 ELSE 0 END * 3600 $$;

-- A building level costs a fifth of the stronghold level and builds in half the time.
CREATE OR REPLACE FUNCTION cf_cit_cost(p_target text, p_level int) RETURNS jsonb
LANGUAGE sql IMMUTABLE AS $$
  SELECT CASE WHEN p_target = 'STRONGHOLD' THEN cf_sh_cost(p_level)
    ELSE (SELECT jsonb_object_agg(k, (round(v::numeric * 0.2))::bigint) FROM jsonb_each_text(cf_sh_cost(p_level)) e(k, v)) END
$$;
CREATE OR REPLACE FUNCTION cf_cit_secs(p_target text, p_level int) RETURNS int
LANGUAGE sql IMMUTABLE AS $$ SELECT CASE WHEN p_target = 'STRONGHOLD' THEN cf_sh_secs(p_level) ELSE cf_sh_secs(p_level) / 2 END $$;

-- What a job pays (treasury amount, Pearls, box tier, XP) for a building level, length and troop power.
CREATE OR REPLACE FUNCTION cf_cit_pay(p_kind text, p_level int, p_hours int, p_power bigint, p_worked numeric DEFAULT 1)
RETURNS jsonb LANGUAGE sql IMMUTABLE AS $$
  WITH s AS (
    SELECT LEAST(1.0, GREATEST(p_power, 0)::numeric / cf_cit_power_cap(p_level)) AS share,
           cf_cit_hours_mult(p_hours) * GREATEST(LEAST(p_worked, 1), 0) AS m,
           power(1.1, GREATEST(p_level, 1) - 1) AS lv,
           (cf_cit_yield(p_kind)).res AS res, (cf_cit_yield(p_kind)).amt AS amt)
  SELECT jsonb_build_object(
    'res', res,
    'amount', CASE WHEN res IS NULL THEN 0 ELSE round(amt * lv * m * share) END,
    'pearls', round((10 + 1.25 * (GREATEST(p_level, 1) - 1)) * m * share),
    'box', CASE WHEN p_worked >= 1 THEN CASE p_hours WHEN 1 THEN 1 WHEN 4 THEN 2 ELSE 3 END ELSE 0 END,
    'share', round(share, 3))
  FROM s
$$;

CREATE OR REPLACE FUNCTION cf_cit_box_name(p_tier int) RETURNS text
LANGUAGE sql IMMUTABLE AS $$ SELECT CASE p_tier WHEN 1 THEN 'Wooden box' WHEN 2 THEN 'Iron box' WHEN 3 THEN 'Gold box' END $$;

-- Effective building level: its own level, capped by the stronghold's, 0 with no stronghold.
CREATE OR REPLACE FUNCTION cf_cit_level(p_alliance uuid, p_kind text) RETURNS int
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  SELECT coalesce(LEAST(b.level, s.level), 0)
    FROM strongholds s JOIN citadel_buildings b ON b.alliance_id = s.alliance_id AND b.kind = p_kind
   WHERE s.alliance_id = p_alliance
$$;

-- Passive buffs for every member (percent).
CREATE OR REPLACE FUNCTION cf_citadel_bonus(p_player uuid, p_key text) RETURNS numeric
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  SELECT coalesce((SELECT cf_cit_level(p.alliance_id,
            CASE p_key WHEN 'FOOD_YIELD' THEN 'GRANARY' WHEN 'STONE_YIELD' THEN 'QUARRY' WHEN 'GOLD_YIELD' THEN 'MINT'
                       WHEN 'TIMBER_YIELD' THEN 'LUMBER' WHEN 'DRILL_DOCTRINE' THEN 'DRILL' END)
     FROM players p WHERE p.id = p_player AND p.alliance_id IS NOT NULL
      AND p_key IN ('FOOD_YIELD','STONE_YIELD','GOLD_YIELD','TIMBER_YIELD','DRILL_DOCTRINE')), 0)::numeric
$$;

DO $$
DECLARE src text;
BEGIN
  src := pg_get_functiondef('cf_research_bonus(uuid,text)'::regprocedure);
  IF position('cf_citadel_bonus' IN src) = 0 THEN
    IF position('ELSE b END' IN src) = 0 THEN RAISE EXCEPTION 'part 141: ELSE b END not found in cf_research_bonus'; END IF;
    src := replace(src, 'ELSE b END', 'ELSE b END + coalesce(cf_citadel_bonus(p_player, p_key), 0)');
    EXECUTE src;
  END IF;
END $$;

-- Reward boxes.
DELETE FROM loot_tables WHERE source = 'CITADEL_BOX';
INSERT INTO loot_tables (source, lv_min, lv_max, item, qty_lo, chance, rarity, pity, scaled) VALUES
  ('CITADEL_BOX', 1, 1, 'SPEEDUP_5', 2, 1, 1, NULL, false),
  ('CITADEL_BOX', 1, 1, 'CRATE_FT', 15000, 1, 1, NULL, false),
  ('CITADEL_BOX', 1, 1, 'MAT_1', 2, 1, 1, NULL, false),
  ('CITADEL_BOX', 1, 1, 'MEDALS', 20, 0.5, 2, NULL, false),
  ('CITADEL_BOX', 2, 2, 'SPEEDUP_15', 2, 1, 1, NULL, false),
  ('CITADEL_BOX', 2, 2, 'CRATE_FT', 50000, 1, 1, NULL, false),
  ('CITADEL_BOX', 2, 2, 'MAT_2', 2, 1, 2, NULL, false),
  ('CITADEL_BOX', 2, 2, 'FAM_ANY', 2, 1, 2, NULL, false),
  ('CITADEL_BOX', 2, 2, 'MEDALS', 60, 1, 2, NULL, false),
  ('CITADEL_BOX', 3, 3, 'SPEEDUP_60', 1, 1, 1, NULL, false),
  ('CITADEL_BOX', 3, 3, 'CRATE_FT', 100000, 1, 1, NULL, false),
  ('CITADEL_BOX', 3, 3, 'MAT_3', 2, 1, 3, NULL, false),
  ('CITADEL_BOX', 3, 3, 'FAM_ANY', 4, 1, 2, NULL, false),
  ('CITADEL_BOX', 3, 3, 'TOMES', 15, 1, 2, NULL, false),
  ('CITADEL_BOX', 3, 3, 'SHARD_3', 1, 0.5, 4, NULL, false),
  ('CITADEL_BOX', 3, 3, 'MAT_4', 1, 0.15, 4, 6, false);

-- ===== paying a job =====
CREATE OR REPLACE FUNCTION cf_citadel_pay_job(p_job uuid, p_worked numeric) RETURNS void
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE j citadel_jobs; pay jsonb; v_amt bigint; v_res text; v_pearls int; v_box int; v_loot jsonb := '{}'::jsonb;
        p players; v_day date := (now() AT TIME ZONE 'utc')::date; v_cap int; v_room int; v_xp bigint := 0; v_first boolean;
BEGIN
  SELECT * INTO j FROM citadel_jobs WHERE id = p_job AND status = 'RUNNING' FOR UPDATE;
  IF NOT FOUND THEN RETURN; END IF;
  pay := cf_cit_pay(j.kind, j.building_level, j.hours, j.troop_power, p_worked);
  v_res := pay->>'res'; v_amt := (pay->>'amount')::bigint; v_pearls := (pay->>'pearls')::int; v_box := (pay->>'box')::int;

  INSERT INTO citadel_state (alliance_id) VALUES (j.alliance_id) ON CONFLICT DO NOTHING;
  IF v_res IN ('food','timber','stone','gold') AND v_amt > 0 THEN
    EXECUTE format('UPDATE citadel_state SET %I = %I + $1, updated_at = now() WHERE alliance_id = $2', v_res, v_res)
      USING v_amt, j.alliance_id;
  END IF;

  SELECT * INTO p FROM players WHERE id = j.player_id FOR UPDATE;
  v_first := NOT EXISTS (SELECT 1 FROM citadel_jobs WHERE player_id = j.player_id AND status = 'DONE');
  IF v_first AND p_worked >= 1 THEN v_pearls := v_pearls + 50; END IF;       -- first-job bonus
  v_cap := cf_cit_pearls_cap(coalesce((SELECT level FROM strongholds WHERE alliance_id = j.alliance_id), 1));
  v_room := GREATEST(v_cap - CASE WHEN p.pearls_day = v_day THEN p.pearls_today ELSE 0 END, 0);
  v_pearls := LEAST(v_pearls, v_room);
  IF v_res = 'xp' THEN v_xp := v_amt; END IF;
  UPDATE players SET pearls = pearls + v_pearls,
         pearls_today = CASE WHEN pearls_day = v_day THEN pearls_today ELSE 0 END + v_pearls,
         pearls_day = v_day, honor = honor + v_xp
   WHERE id = j.player_id;
  PERFORM cf_return_troops(j.player_id, j.troops);
  IF v_box > 0 THEN
    v_loot := cf_roll_loot(j.player_id, 'CITADEL_BOX', v_box, jsonb_build_object('label', cf_cit_box_name(v_box), 'log', true));
  END IF;

  UPDATE citadel_jobs SET status = 'DONE', worked = LEAST(p_worked, 1),
         treasury = CASE WHEN v_res IN ('food','timber','stone','gold') THEN jsonb_build_object(v_res, v_amt) ELSE '{}'::jsonb END,
         reward = jsonb_build_object('pearls', v_pearls, 'xp', v_xp, 'box', v_box, 'box_name', cf_cit_box_name(v_box),
                                     'loot', coalesce(v_loot, '{}'::jsonb), 'first_bonus', v_first AND p_worked >= 1,
                                     'capped', v_pearls < (pay->>'pearls')::int + CASE WHEN v_first AND p_worked >= 1 THEN 50 ELSE 0 END)
   WHERE id = j.id;
END $$;

-- ===== settling an alliance: finished upgrades, new buildings, finished jobs =====
CREATE OR REPLACE FUNCTION cf_citadel_settle(p_alliance uuid) RETURNS void
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE sh strongholds; u citadel_upgrades; j citadel_jobs; v_kind text;
BEGIN
  IF p_alliance IS NULL THEN RETURN; END IF;
  SELECT * INTO sh FROM strongholds WHERE alliance_id = p_alliance FOR UPDATE;

  IF sh.id IS NOT NULL THEN
    FOR u IN SELECT * FROM citadel_upgrades WHERE alliance_id = p_alliance AND status = 'BUILDING' AND finishes_at <= now()
             ORDER BY finishes_at FOR UPDATE LOOP
      IF u.target = 'STRONGHOLD' THEN
        UPDATE strongholds SET level = GREATEST(level, u.to_level),
               max_durability = 15000 + 5000 * (GREATEST(level, u.to_level) - 1),
               durability = durability + 5000 * GREATEST(u.to_level - level, 0)
         WHERE id = sh.id RETURNING * INTO sh;
        PERFORM cf_system_message(p_alliance, format('The stronghold reached level %s! New citadel buildings may have opened.', u.to_level));
      ELSE
        UPDATE citadel_buildings SET level = GREATEST(level, u.to_level) WHERE alliance_id = p_alliance AND kind = u.target;
        PERFORM cf_system_message(p_alliance, format('Citadel %s upgraded to level %s.', initcap(lower(u.target)), u.to_level));
      END IF;
      UPDATE citadel_upgrades SET status = 'DONE', done_at = now() WHERE id = u.id;
    END LOOP;

    FOREACH v_kind IN ARRAY cf_cit_kinds() LOOP
      IF cf_cit_unlock(v_kind) <= sh.level THEN
        INSERT INTO citadel_buildings (alliance_id, kind, level) VALUES (p_alliance, v_kind, 1) ON CONFLICT DO NOTHING;
      END IF;
    END LOOP;
    INSERT INTO citadel_state (alliance_id) VALUES (p_alliance) ON CONFLICT DO NOTHING;
  END IF;

  FOR j IN SELECT * FROM citadel_jobs WHERE alliance_id = p_alliance AND status = 'RUNNING'
            AND (ends_at <= now() OR sh.id IS NULL) ORDER BY ends_at LOOP
    IF j.ends_at <= now() THEN
      PERFORM cf_citadel_pay_job(j.id, 1);
    ELSE     -- the stronghold fell: pay for the time already worked
      PERFORM cf_citadel_pay_job(j.id, EXTRACT(EPOCH FROM (now() - j.started_at)) / (j.hours * 3600.0));
    END IF;
  END LOOP;
END $$;

-- Every minute: alliances with work to settle.
CREATE OR REPLACE FUNCTION cf_citadel_tick() RETURNS int
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE a uuid; n int := 0;
BEGIN
  FOR a IN SELECT DISTINCT alliance_id FROM citadel_jobs j WHERE status = 'RUNNING'
              AND (ends_at <= now() OR NOT EXISTS (SELECT 1 FROM strongholds s WHERE s.alliance_id = j.alliance_id))
           UNION
           SELECT DISTINCT alliance_id FROM citadel_upgrades WHERE status = 'BUILDING' AND finishes_at <= now() LOOP
    PERFORM cf_citadel_settle(a); n := n + 1;
  END LOOP;
  DELETE FROM citadel_jobs WHERE status = 'DONE' AND ends_at < now() - interval '21 days';
  DELETE FROM citadel_upgrades WHERE status = 'DONE' AND done_at < now() - interval '30 days';
  RETURN n;
END $$;

DO $$
BEGIN
  PERFORM cron.unschedule('crownfall-citadel') WHERE EXISTS (SELECT 1 FROM cron.job WHERE jobname = 'crownfall-citadel');
  PERFORM cron.schedule('crownfall-citadel', '* * * * *', 'SELECT cf_citadel_tick()');
END $$;

-- ===== the citadel screen =====
CREATE OR REPLACE FUNCTION my_citadel() RETURNS jsonb
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE me players := cf_me_for_update(); sh strongholds; st citadel_state; v jsonb; v_day date := (now() AT TIME ZONE 'utc')::date;
        v_week timestamptz := date_trunc('week', now()); v_max int; v_wait timestamptz;
BEGIN
  IF me.alliance_id IS NULL THEN RETURN jsonb_build_object('has_stronghold', false, 'reason', 'NO_ALLIANCE'); END IF;
  PERFORM cf_citadel_settle(me.alliance_id);
  SELECT * INTO me FROM players WHERE id = me.id;
  SELECT * INTO sh FROM strongholds WHERE alliance_id = me.alliance_id;
  SELECT * INTO st FROM citadel_state WHERE alliance_id = me.alliance_id;
  v_max := 2 + CASE WHEN cf_vip_level(me.vip_points) >= 8 AND me.vip_until > now() THEN 1 ELSE 0 END;
  v_wait := me.alliance_joined_at + interval '24 hours';

  RETURN jsonb_build_object(
    'has_stronghold', sh.id IS NOT NULL,
    'level', coalesce(sh.level, 0), 'max_level', 5,
    'under_siege', coalesce(sh.is_under_siege, false),
    'is_officer', me.alliance_role IN ('LEADER','OFFICER'),
    'treasury', jsonb_build_object('food', coalesce(st.food, 0), 'timber', coalesce(st.timber, 0),
                                   'stone', coalesce(st.stone, 0), 'gold', coalesce(st.gold, 0)),
    'preferred', st.preferred,
    'pearls', me.pearls,
    'pearls_today', CASE WHEN me.pearls_day = v_day THEN me.pearls_today ELSE 0 END,
    'pearls_cap', cf_cit_pearls_cap(coalesce(sh.level, 1)),
    'job_slots', v_max,
    'can_work_at', CASE WHEN v_wait > now() THEN v_wait END,
    'troop_power_home', cf_troop_power(cf_player_troops(me)),
    'buildings', coalesce((
      SELECT jsonb_agg(jsonb_build_object(
        'kind', k, 'unlock', cf_cit_unlock(k), 'open', b.kind IS NOT NULL AND coalesce(sh.level, 0) >= cf_cit_unlock(k),
        'level', coalesce(b.level, 0), 'effective', coalesce(LEAST(b.level, sh.level), 0),
        'res', (cf_cit_yield(k)).res,
        'power_cap', cf_cit_power_cap(coalesce(b.level, 1)),
        'pay', jsonb_build_object('1', cf_cit_pay(k, coalesce(LEAST(b.level, sh.level), 1), 1, cf_cit_power_cap(coalesce(b.level, 1))),
                                  '4', cf_cit_pay(k, coalesce(LEAST(b.level, sh.level), 1), 4, cf_cit_power_cap(coalesce(b.level, 1))),
                                  '8', cf_cit_pay(k, coalesce(LEAST(b.level, sh.level), 1), 8, cf_cit_power_cap(coalesce(b.level, 1)))),
        'buff_pct', coalesce(LEAST(b.level, sh.level), 0),
        'workers', (SELECT count(*) FROM citadel_jobs WHERE alliance_id = me.alliance_id AND kind = k AND status = 'RUNNING'))
        ORDER BY cf_cit_unlock(k), k)
      FROM unnest(cf_cit_kinds()) k
      LEFT JOIN citadel_buildings b ON b.alliance_id = me.alliance_id AND b.kind = k), '[]'::jsonb),
    'upgrades', coalesce((
      SELECT jsonb_agg(jsonb_build_object('id', u.id, 'target', u.target, 'to_level', u.to_level, 'cost', u.cost,
               'status', u.status, 'finishes_at', u.finishes_at,
               'by', (SELECT username FROM players WHERE id = u.created_by)) ORDER BY u.status = 'PENDING', u.created_at)
        FROM citadel_upgrades u WHERE u.alliance_id = me.alliance_id AND u.status IN ('PENDING','BUILDING')), '[]'::jsonb),
    'my_jobs', coalesce((
      SELECT jsonb_agg(jsonb_build_object('id', j.id, 'kind', j.kind, 'hours', j.hours, 'troop_power', j.troop_power,
               'started_at', j.started_at, 'ends_at', j.ends_at, 'status', j.status, 'worked', j.worked,
               'treasury', j.treasury, 'reward', j.reward,
               'expected', cf_cit_pay(j.kind, j.building_level, j.hours, j.troop_power)) ORDER BY j.started_at DESC)
        FROM citadel_jobs j WHERE j.player_id = me.id AND (j.status = 'RUNNING' OR NOT j.seen)), '[]'::jsonb),
    'top_workers', coalesce((
      SELECT jsonb_agg(x ORDER BY x.total DESC) FROM (
        SELECT p.username AS name, sum(coalesce((SELECT sum(value::bigint) FROM jsonb_each_text(j.treasury)), 0))::bigint AS total
          FROM citadel_jobs j JOIN players p ON p.id = j.player_id
         WHERE j.alliance_id = me.alliance_id AND j.status = 'DONE' AND j.started_at >= v_week
         GROUP BY p.username ORDER BY 2 DESC LIMIT 5) x), '[]'::jsonb),
    'activity', coalesce((
      SELECT jsonb_agg(jsonb_build_object('name', p.username, 'kind', j.kind, 'hours', j.hours, 'at', j.started_at) ORDER BY j.started_at DESC)
        FROM (SELECT * FROM citadel_jobs WHERE alliance_id = me.alliance_id ORDER BY started_at DESC LIMIT 5) j
        JOIN players p ON p.id = j.player_id), '[]'::jsonb));
END $$;

-- ===== jobs =====
CREATE OR REPLACE FUNCTION citadel_start_job(p_kind text, p_hours int, p_troops jsonb) RETURNS uuid
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE me players := cf_me_for_update(); sh strongholds; v_level int; took jsonb; v_power bigint; v_id uuid; v_max int;
BEGIN
  IF me.is_bot THEN RAISE EXCEPTION 'Bots do not work in the citadel.'; END IF;
  IF me.alliance_id IS NULL THEN RAISE EXCEPTION 'Join an alliance first.'; END IF;
  PERFORM cf_citadel_settle(me.alliance_id);
  SELECT * INTO sh FROM strongholds WHERE alliance_id = me.alliance_id;
  IF NOT FOUND THEN RAISE EXCEPTION 'Your alliance has no stronghold.'; END IF;
  IF sh.is_under_siege THEN RAISE EXCEPTION 'The stronghold is under siege: no new jobs until it is safe.'; END IF;
  IF p_hours NOT IN (1, 4, 8) THEN RAISE EXCEPTION 'A job lasts 1, 4 or 8 hours.'; END IF;
  IF me.alliance_joined_at > now() - interval '24 hours' THEN
    RAISE EXCEPTION 'New members can work in the citadel 24 hours after joining.';
  END IF;
  v_level := cf_cit_level(me.alliance_id, p_kind);
  IF v_level < 1 THEN RAISE EXCEPTION 'That building is not open yet.'; END IF;
  v_max := 2 + CASE WHEN cf_vip_level(me.vip_points) >= 8 AND me.vip_until > now() THEN 1 ELSE 0 END;
  IF (SELECT count(*) FROM citadel_jobs WHERE player_id = me.id AND status = 'RUNNING') >= v_max THEN
    RAISE EXCEPTION 'You already have % jobs running.', v_max;
  END IF;
  IF (SELECT count(*) FROM citadel_jobs WHERE alliance_id = me.alliance_id AND kind = p_kind AND status = 'RUNNING') >= 20 THEN
    RAISE EXCEPTION 'That building is full (20 workers). Try another one.';
  END IF;

  PERFORM cf_set_extra_troops(coalesce(p_troops, '{}'::jsonb));
  took := cf_take_troops(me, cf_tq(p_troops, 'infantry'), cf_tq(p_troops, 'cavalry'),
                             cf_tq(p_troops, 'archers'), cf_tq(p_troops, 'siege'));
  v_power := cf_troop_power(took);

  INSERT INTO citadel_jobs (alliance_id, player_id, kind, hours, troops, troop_power, building_level, ends_at)
  VALUES (me.alliance_id, me.id, p_kind, p_hours, took, v_power, v_level, now() + make_interval(hours => p_hours))
  RETURNING id INTO v_id;
  RETURN v_id;
END $$;

-- Recall early: troops come home, the job pays for the time worked (no box).
CREATE OR REPLACE FUNCTION citadel_recall_job(p_job uuid) RETURNS void
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE me players := cf_me_for_update(); j citadel_jobs;
BEGIN
  SELECT * INTO j FROM citadel_jobs WHERE id = p_job AND player_id = me.id AND status = 'RUNNING';
  IF NOT FOUND THEN RAISE EXCEPTION 'That job is not running.'; END IF;
  PERFORM cf_citadel_pay_job(j.id, LEAST(EXTRACT(EPOCH FROM (now() - j.started_at)) / (j.hours * 3600.0), 0.999));
END $$;

CREATE OR REPLACE FUNCTION citadel_dismiss_job(p_job uuid) RETURNS void
LANGUAGE sql SECURITY DEFINER SET search_path = public AS $$
  UPDATE citadel_jobs SET seen = true WHERE id = p_job AND status = 'DONE' AND player_id = (cf_me_for_update()).id
$$;

-- ===== upgrades (officers) =====
CREATE OR REPLACE FUNCTION cf_cit_officer() RETURNS players
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE me players := cf_me_for_update();
BEGIN
  IF me.alliance_id IS NULL OR me.alliance_role NOT IN ('LEADER','OFFICER') THEN
    RAISE EXCEPTION 'Only the leader and officers can manage citadel upgrades.';
  END IF;
  IF NOT EXISTS (SELECT 1 FROM strongholds WHERE alliance_id = me.alliance_id) THEN
    RAISE EXCEPTION 'Your alliance has no stronghold.';
  END IF;
  PERFORM cf_citadel_settle(me.alliance_id);
  RETURN me;
END $$;

CREATE OR REPLACE FUNCTION citadel_queue_upgrade(p_target text) RETURNS uuid
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE me players := cf_cit_officer(); v_cur int; v_to int; v_id uuid;
BEGIN
  IF p_target = 'STRONGHOLD' THEN
    SELECT level INTO v_cur FROM strongholds WHERE alliance_id = me.alliance_id;
    IF v_cur >= 5 THEN RAISE EXCEPTION 'The stronghold is at its highest level for now.'; END IF;
  ELSIF p_target = ANY (cf_cit_kinds()) THEN
    SELECT level INTO v_cur FROM citadel_buildings WHERE alliance_id = me.alliance_id AND kind = p_target;
    IF v_cur IS NULL THEN RAISE EXCEPTION 'That building is not open yet.'; END IF;
    IF v_cur >= 5 THEN RAISE EXCEPTION 'That building is at its highest level.'; END IF;
  ELSE
    RAISE EXCEPTION 'Unknown upgrade.';
  END IF;
  IF EXISTS (SELECT 1 FROM citadel_upgrades WHERE alliance_id = me.alliance_id AND target = p_target AND status IN ('PENDING','BUILDING')) THEN
    RAISE EXCEPTION 'That upgrade is already in the list.';
  END IF;
  v_to := v_cur + 1;
  INSERT INTO citadel_upgrades (alliance_id, target, to_level, cost, created_by)
  VALUES (me.alliance_id, p_target, v_to, cf_cit_cost(p_target, v_to), me.id) RETURNING id INTO v_id;
  RETURN v_id;
END $$;

CREATE OR REPLACE FUNCTION citadel_start_upgrade(p_id uuid) RETURNS void
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE me players := cf_cit_officer(); u citadel_upgrades; st citadel_state; sh strongholds; k text; v bigint; v_short text := '';
BEGIN
  SELECT * INTO u FROM citadel_upgrades WHERE id = p_id AND alliance_id = me.alliance_id AND status = 'PENDING' FOR UPDATE;
  IF NOT FOUND THEN RAISE EXCEPTION 'That upgrade is not waiting.'; END IF;
  IF EXISTS (SELECT 1 FROM citadel_upgrades WHERE alliance_id = me.alliance_id AND status = 'BUILDING') THEN
    RAISE EXCEPTION 'Another upgrade is already building.';
  END IF;
  SELECT * INTO sh FROM strongholds WHERE alliance_id = me.alliance_id;
  IF u.target <> 'STRONGHOLD' AND u.to_level > sh.level THEN
    RAISE EXCEPTION 'Raise the stronghold to level % first.', u.to_level;
  END IF;
  SELECT * INTO st FROM citadel_state WHERE alliance_id = me.alliance_id FOR UPDATE;
  FOR k, v IN SELECT key, value::bigint FROM jsonb_each_text(u.cost) LOOP
    IF coalesce((to_jsonb(st) ->> k)::bigint, 0) < v THEN
      v_short := v_short || format(' %s more %s', to_char(v - coalesce((to_jsonb(st) ->> k)::bigint, 0), 'FM999,999,999'),
                                   CASE k WHEN 'timber' THEN 'Wood' ELSE initcap(k) END);
    END IF;
  END LOOP;
  IF v_short <> '' THEN RAISE EXCEPTION 'The Treasury needs%.', v_short; END IF;
  UPDATE citadel_state SET food = food - coalesce((u.cost->>'food')::bigint, 0),
         timber = timber - coalesce((u.cost->>'timber')::bigint, 0),
         stone = stone - coalesce((u.cost->>'stone')::bigint, 0),
         gold = gold - coalesce((u.cost->>'gold')::bigint, 0), updated_at = now()
   WHERE alliance_id = me.alliance_id;
  UPDATE citadel_upgrades SET status = 'BUILDING', started_at = now(),
         finishes_at = now() + make_interval(secs => cf_cit_secs(u.target, u.to_level))
   WHERE id = u.id;
  PERFORM cf_system_message(me.alliance_id, format('%s spent %s from the Treasury on %s level %s.', me.username,
    (SELECT string_agg(to_char(value::bigint, 'FM999,999,999') || ' ' || CASE key WHEN 'timber' THEN 'Wood' ELSE initcap(key) END, ', ')
       FROM jsonb_each_text(u.cost)),
    CASE WHEN u.target = 'STRONGHOLD' THEN 'the stronghold' ELSE 'the ' || initcap(lower(u.target)) END, u.to_level));
END $$;

CREATE OR REPLACE FUNCTION citadel_cancel_upgrade(p_id uuid) RETURNS void
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE me players := cf_cit_officer();
BEGIN
  DELETE FROM citadel_upgrades WHERE id = p_id AND alliance_id = me.alliance_id AND status = 'PENDING';
  IF NOT FOUND THEN RAISE EXCEPTION 'Only a waiting upgrade can be removed.'; END IF;
END $$;

CREATE OR REPLACE FUNCTION citadel_set_preferred(p_kind text) RETURNS void
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE me players := cf_cit_officer();
BEGIN
  IF p_kind IS NOT NULL AND NOT (p_kind = ANY (cf_cit_kinds())) THEN RAISE EXCEPTION 'Unknown building.'; END IF;
  INSERT INTO citadel_state (alliance_id, preferred) VALUES (me.alliance_id, p_kind)
  ON CONFLICT (alliance_id) DO UPDATE SET preferred = EXCLUDED.preferred, updated_at = now();
END $$;

-- ===== permissions =====
REVOKE ALL ON FUNCTION cf_citadel_pay_job(uuid, numeric) FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION cf_citadel_settle(uuid) FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION cf_citadel_tick() FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION cf_cit_officer() FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION my_citadel() TO authenticated;
GRANT EXECUTE ON FUNCTION citadel_start_job(text, int, jsonb) TO authenticated;
GRANT EXECUTE ON FUNCTION citadel_recall_job(uuid) TO authenticated;
GRANT EXECUTE ON FUNCTION citadel_dismiss_job(uuid) TO authenticated;
GRANT EXECUTE ON FUNCTION citadel_queue_upgrade(text) TO authenticated;
GRANT EXECUTE ON FUNCTION citadel_start_upgrade(uuid) TO authenticated;
GRANT EXECUTE ON FUNCTION citadel_cancel_upgrade(uuid) TO authenticated;
GRANT EXECUTE ON FUNCTION citadel_set_preferred(text) TO authenticated;

-- Open the level-1 buildings for strongholds that already exist.
DO $$
DECLARE a uuid;
BEGIN
  FOR a IN SELECT alliance_id FROM strongholds LOOP PERFORM cf_citadel_settle(a); END LOOP;
END $$;
