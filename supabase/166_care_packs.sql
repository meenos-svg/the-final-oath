-- Part 166: World care packs. From the Admin panel, send one of four tiers of supplies to every lord
-- in one realm (or every realm). Each pack arrives as system mail with a saying about the Oath.
--   Squire's Bundle · Knight's Provision · Warden's Coffer · Oathbound Treasury
-- Resources come as crates (bag items, safe from raids), plus speed-ups, gems and, higher up, materials and hero items.
-- Humans only. The same saying goes to everyone in one send (picked by the admin, or at random).

CREATE OR REPLACE FUNCTION cf_care_pack(p_tier text) RETURNS jsonb
LANGUAGE sql IMMUTABLE SET search_path = public AS $$
  SELECT CASE upper(p_tier)
    WHEN 'SQUIRE' THEN '{"key":"SQUIRE","name":"Squire''s Bundle","icon":"🎒",
      "items":[["CRATE_FOOD",50000],["CRATE_TIMBER",50000],["CRATE_STONE",25000],["CRATE_GOLD",10000],
               ["SPEEDUP_5",10],["SPEEDUP_15",5],["GEMS",100]]}'::jsonb
    WHEN 'KNIGHT' THEN '{"key":"KNIGHT","name":"Knight''s Provision","icon":"🛡️",
      "items":[["CRATE_FOOD",200000],["CRATE_TIMBER",200000],["CRATE_STONE",100000],["CRATE_GOLD",50000],
               ["SPEEDUP_15",20],["SPEEDUP_60",5],["GEMS",300],["MAT_1",5]]}'::jsonb
    WHEN 'WARDEN' THEN '{"key":"WARDEN","name":"Warden''s Coffer","icon":"🗝️",
      "items":[["CRATE_FOOD",750000],["CRATE_TIMBER",750000],["CRATE_STONE",400000],["CRATE_GOLD",200000],
               ["SPEEDUP_15",30],["SPEEDUP_60",10],["GEMS",1000],["MAT_2",5],["TOMES",10]]}'::jsonb
    WHEN 'OATHBOUND' THEN '{"key":"OATHBOUND","name":"Oathbound Treasury","icon":"👑",
      "items":[["CRATE_FOOD",2000000],["CRATE_TIMBER",2000000],["CRATE_STONE",1000000],["CRATE_GOLD",500000],
               ["SPEEDUP_60",30],["GEMS",3000],["MAT_3",5],["TOMES",30],["SHARD_2",10]]}'::jsonb
  END
$$;

-- Sayings of the Oath, one per pack (the admin picks one, or a random one is drawn).
CREATE OR REPLACE FUNCTION cf_oath_sayings() RETURNS text[]
LANGUAGE sql IMMUTABLE AS $$
  SELECT ARRAY[
    'An oath is not spoken once. It is kept every dawn the banners still fly.',
    'The crown may fall, the walls may burn, but the sworn do not kneel.',
    'We swore by steel and by hearth: none who keep the Oath shall march hungry.',
    'Stone remembers every promise. Build well, for your walls will speak of you.',
    'When the last horn sounds, the Oath will still be standing. So will you.',
    'The Final Oath binds the brave to the brave. Take what is given; give what is owed.',
    'A kingdom is only as strong as the word of its lords. Yours is iron.',
    'From the Crownlands to the burning wastes, the sworn are never alone.',
    'Gold buys swords. Only the Oath buys loyalty.',
    'Rest your blade, sworn one. The stewards remember those who hold the line.',
    'Every banner raised is a vow renewed. Raise yours higher.',
    'Ash and ember, crown and keep: what we swear, we keep.'
  ]
$$;

CREATE OR REPLACE FUNCTION cf_care_pack_lines(p_pack jsonb) RETURNS text
LANGUAGE sql IMMUTABLE SET search_path = public AS $$
  SELECT string_agg('• ' || to_char((it->>1)::bigint, 'FM999,999,999') || ' '
           || CASE WHEN it->>0 LIKE 'CRATE_%' THEN replace(initcap(lower(substr(it->>0, 7))), 'Timber', 'Wood') || ' (in crates)'
                   WHEN it->>0 = 'GEMS' THEN 'Gems'
                   ELSE '× ' || cf_loot_label(it->>0) END, E'\n' ORDER BY ord)
    FROM jsonb_array_elements(p_pack->'items') WITH ORDINALITY AS t(it, ord)
$$;

-- Admin panel: the tiers, the sayings and how many lords each realm has.
CREATE OR REPLACE FUNCTION admin_care_pack_info() RETURNS jsonb
LANGUAGE plpgsql VOLATILE SECURITY DEFINER SET search_path = public AS $$
DECLARE me players := cf_admin_me();
BEGIN
  RETURN jsonb_build_object(
    'tiers', (SELECT jsonb_agg(cf_care_pack(k) || jsonb_build_object('lines', cf_care_pack_lines(cf_care_pack(k))) ORDER BY o)
                FROM unnest(ARRAY['SQUIRE','KNIGHT','WARDEN','OATHBOUND']) WITH ORDINALITY AS u(k, o)),
    'sayings', to_jsonb(cf_oath_sayings()),
    'realms', (SELECT jsonb_agg(jsonb_build_object('id', r.id, 'name', r.name, 'status', r.status,
                 'lords', (SELECT count(*) FROM players p WHERE p.home_realm_id = r.id AND NOT p.is_bot)) ORDER BY r.opened_at, r.id)
                 FROM realms r WHERE (SELECT count(*) FROM players p WHERE p.home_realm_id = r.id AND NOT p.is_bot) > 0),
    'all_lords', (SELECT count(*) FROM players WHERE NOT is_bot));
END $$;

-- Send a care pack. p_realm NULL = every realm. p_saying: 1-based index into the sayings, NULL = random.
CREATE OR REPLACE FUNCTION admin_send_care_pack(p_tier text, p_realm text, p_saying int DEFAULT NULL, p_note text DEFAULT NULL)
RETURNS text LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE
  me players := cf_admin_me(); pack jsonb := cf_care_pack(p_tier); sayings text[] := cf_oath_sayings();
  v_saying text; v_note text := left(trim(coalesce(p_note, '')), 300); v_realm_name text; t record; it jsonb; n int := 0;
  acc jsonb := '{"res":{},"speedups":{},"materials":{},"hero":{"shards":{}}}'::jsonb; body text;
BEGIN
  IF pack IS NULL THEN RAISE EXCEPTION 'Pick a care pack tier.'; END IF;
  IF p_realm IS NOT NULL THEN
    SELECT name INTO v_realm_name FROM realms WHERE id = p_realm;
    IF NOT FOUND THEN RAISE EXCEPTION 'No such realm.'; END IF;
  END IF;
  IF EXISTS (SELECT 1 FROM admin_log WHERE action = 'CARE_PACK' AND at > now() - interval '1 minute'
               AND detail->>'tier' = pack->>'key' AND detail->>'realm' IS NOT DISTINCT FROM p_realm) THEN
    RAISE EXCEPTION 'That pack just went out to those lords. Wait a minute to send it again.';
  END IF;
  v_saying := CASE WHEN p_saying BETWEEN 1 AND array_length(sayings, 1) THEN sayings[p_saying]
                   ELSE sayings[1 + floor(random() * array_length(sayings, 1))::int] END;
  body := '"' || v_saying || '"' || E'\n— The Final Oath\n\n'
       || 'The stewards of the realm send you a ' || (pack->>'name') || E':\n' || cf_care_pack_lines(pack)
       || E'\n\nEverything is already in your bag.'
       || CASE WHEN v_note <> '' THEN E'\n\n' || v_note ELSE '' END;

  FOR t IN SELECT id FROM players WHERE NOT is_bot AND (p_realm IS NULL OR home_realm_id = p_realm) ORDER BY id LOOP
    FOR it IN SELECT * FROM jsonb_array_elements(pack->'items') LOOP
      PERFORM cf_loot_grant(t.id, it->>0, (it->>1)::int, NULL, acc);
    END LOOP;
    PERFORM cf_system_mail(t.id, (pack->>'icon') || ' ' || (pack->>'name'), body);
    n := n + 1;
  END LOOP;
  IF n = 0 THEN RAISE EXCEPTION 'No lords to send to there.'; END IF;

  PERFORM cf_admin_log(me.id, 'CARE_PACK', NULL, jsonb_build_object('tier', pack->>'key', 'realm', p_realm, 'lords', n,
    'saying', v_saying, 'note', v_note,
    'label', (pack->>'name') || ' → ' || coalesce(v_realm_name, 'every realm') || ' (' || n || ' lords)'));
  RETURN (pack->>'name') || ' sent to ' || n || ' lord' || CASE WHEN n = 1 THEN '' ELSE 's' END
      || ' in ' || coalesce(v_realm_name, 'every realm') || '.';
END $$;

REVOKE ALL ON FUNCTION cf_care_pack(text), cf_oath_sayings(), cf_care_pack_lines(jsonb) FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION admin_care_pack_info(), admin_send_care_pack(text, text, int, text) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION admin_care_pack_info(), admin_send_care_pack(text, text, int, text) TO authenticated;
