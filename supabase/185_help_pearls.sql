-- 185: Alliance Help pays Pearls.
--   Every help you give an ally (one at a time with help_one_ally, or all at once) pays 5 Pearls for the
--   Alliance Citadel, up to 100 Pearls a day from helping (its own allowance, apart from citadel jobs).
--   Bots never earn Pearls. Honor Coins (30 a help) are unchanged.

ALTER TABLE players ADD COLUMN IF NOT EXISTS help_pearls_day date;
ALTER TABLE players ADD COLUMN IF NOT EXISTS help_pearls_today int NOT NULL DEFAULT 0;

-- Pays the helper for one help; returns the Pearls given (0 once the day's allowance is used up).
CREATE OR REPLACE FUNCTION cf_help_pearls(p_helper uuid) RETURNS int
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public, extensions AS $$
DECLARE p players; v_day date := (now() AT TIME ZONE 'utc')::date; v_used int; v_give int;
BEGIN
  SELECT * INTO p FROM players WHERE id = p_helper FOR UPDATE;
  IF NOT FOUND OR coalesce(p.is_bot, false) THEN RETURN 0; END IF;
  v_used := CASE WHEN p.help_pearls_day = v_day THEN p.help_pearls_today ELSE 0 END;
  v_give := LEAST(5, GREATEST(100 - v_used, 0));
  UPDATE players SET pearls = pearls + v_give, help_pearls_today = v_used + v_give, help_pearls_day = v_day WHERE id = p_helper;
  RETURN v_give;
END $$;

-- Hook it into every help (cf_apply_help is used by help_all_allies, help_ally, help_one_ally and the bots).
DO $patch$
DECLARE d text := pg_get_functiondef('public.cf_apply_help(uuid,uuid)'::regprocedure);
        a text := 'PERFORM cf_give_honor_coins(p_helper, 30);';
BEGIN
  IF position('cf_help_pearls' IN d) > 0 THEN RETURN; END IF;
  IF position(a IN d) = 0 THEN RAISE EXCEPTION '185: cf_apply_help anchor not found'; END IF;
  EXECUTE replace(d, a, a || ' PERFORM cf_help_pearls(p_helper);   -- 5 Pearls a help (part 185)');
END $patch$;

-- Help one ally's request. Returns {seconds, pearls, pearls_left}.
CREATE OR REPLACE FUNCTION help_one_ally(p_help uuid) RETURNS jsonb
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public, extensions AS $$
DECLARE me players; v_cut int; v_before bigint; v_after bigint;
BEGIN
  SELECT * INTO me FROM players WHERE id = auth.uid();
  IF me.alliance_id IS NULL THEN RAISE EXCEPTION 'Join an alliance first.'; END IF;
  IF NOT EXISTS (SELECT 1 FROM alliance_helps WHERE id = p_help AND alliance_id = me.alliance_id) THEN
    RAISE EXCEPTION 'That request is gone.'; END IF;
  v_before := me.pearls;
  v_cut := cf_apply_help(p_help, me.id);
  IF v_cut <= 0 THEN RAISE EXCEPTION 'You already helped, or it is full or finished.'; END IF;
  SELECT pearls INTO v_after FROM players WHERE id = me.id;
  RETURN jsonb_build_object('seconds', v_cut, 'pearls', v_after - v_before, 'pearls_left', cf_help_pearls_left(me.id));
END $$;

CREATE OR REPLACE FUNCTION cf_help_pearls_left(p_id uuid) RETURNS int
LANGUAGE sql STABLE SET search_path = public, extensions AS $$
  SELECT GREATEST(100 - CASE WHEN help_pearls_day = (now() AT TIME ZONE 'utc')::date THEN help_pearls_today ELSE 0 END, 0)
  FROM players WHERE id = p_id $$;

-- Help All, with the Pearls earned. Returns {helped, pearls, pearls_left}.
CREATE OR REPLACE FUNCTION help_all_allies_pearls() RETURNS jsonb
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public, extensions AS $$
DECLARE v_before bigint; v_n int;
BEGIN
  SELECT pearls INTO v_before FROM players WHERE id = auth.uid();
  v_n := help_all_allies();
  RETURN jsonb_build_object('helped', v_n, 'pearls', (SELECT pearls FROM players WHERE id = auth.uid()) - coalesce(v_before, 0),
                            'pearls_left', coalesce(cf_help_pearls_left(auth.uid()), 0));
END $$;

-- Pearls still to earn from helping today (for the Help page).
CREATE OR REPLACE FUNCTION my_help_pearls() RETURNS jsonb
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public, extensions AS $$
  SELECT jsonb_build_object('pearls', pearls, 'left', cf_help_pearls_left(id), 'per_help', 5, 'daily', 100)
  FROM players WHERE id = auth.uid() $$;

REVOKE ALL ON FUNCTION cf_help_pearls(uuid) FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION cf_help_pearls_left(uuid) FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION help_one_ally(uuid) FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION help_all_allies_pearls() FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION my_help_pearls() FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION help_one_ally(uuid) TO authenticated;
GRANT EXECUTE ON FUNCTION help_all_allies_pearls() TO authenticated;
GRANT EXECUTE ON FUNCTION my_help_pearls() TO authenticated;
