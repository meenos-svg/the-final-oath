-- Part 167: gifts in mail. A system letter can carry rewards that the lord claims with a button
-- (nothing is granted until they tap Claim). World care packs now arrive this way.
--   mail.attachments  [{"item": "CRATE_FOOD", "qty": 200000, "label": "200,000 Food (in crates)"}, ...]
--   mail.claimed_at   set once claimed; a letter with an unclaimed gift can't be deleted.

ALTER TABLE mail ADD COLUMN IF NOT EXISTS attachments jsonb;
ALTER TABLE mail ADD COLUMN IF NOT EXISTS claimed_at timestamptz;

-- items: [["CRATE_FOOD", 200000], ...] → attachment objects with labels
CREATE OR REPLACE FUNCTION cf_gift_attachments(p_items jsonb) RETURNS jsonb
LANGUAGE sql IMMUTABLE SET search_path = public AS $$
  SELECT jsonb_agg(jsonb_build_object('item', it->>0, 'qty', (it->>1)::bigint,
           'label', to_char((it->>1)::bigint, 'FM999,999,999') || ' '
             || CASE WHEN it->>0 LIKE 'CRATE_%' THEN replace(initcap(lower(substr(it->>0, 7))), 'Timber', 'Wood') || ' (in crates)'
                     WHEN it->>0 = 'GEMS' THEN 'Gems'
                     ELSE '× ' || cf_loot_label(it->>0) END) ORDER BY ord)
    FROM jsonb_array_elements(p_items) WITH ORDINALITY AS t(it, ord)
$$;

CREATE OR REPLACE FUNCTION cf_system_mail_gift(p_player uuid, p_subject text, p_body text, p_items jsonb) RETURNS void
LANGUAGE sql SECURITY DEFINER SET search_path = public AS $$
  INSERT INTO mail (recipient_id, sender_name, kind, subject, body, attachments)
  SELECT p_player, 'Crownfall', 'SYSTEM', left(p_subject, 80), left(p_body, 2000), cf_gift_attachments(p_items)
   WHERE EXISTS (SELECT 1 FROM players WHERE id = p_player AND NOT is_bot)
$$;

-- The lord taps Claim: everything in the letter goes into their bag, once.
CREATE OR REPLACE FUNCTION claim_mail_gift(p_id uuid) RETURNS text
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE me players := cf_me_for_update(); m mail; a jsonb;
  acc jsonb := '{"res":{},"speedups":{},"materials":{},"hero":{"shards":{}}}'::jsonb;
BEGIN
  SELECT * INTO m FROM mail WHERE id = p_id AND recipient_id = me.id AND NOT deleted_by_recipient FOR UPDATE;
  IF NOT FOUND THEN RAISE EXCEPTION 'That letter is gone.'; END IF;
  IF m.attachments IS NULL OR jsonb_array_length(m.attachments) = 0 THEN RAISE EXCEPTION 'This letter carries no gift.'; END IF;
  IF m.claimed_at IS NOT NULL THEN RAISE EXCEPTION 'You already claimed this gift.'; END IF;
  FOR a IN SELECT * FROM jsonb_array_elements(m.attachments) LOOP
    acc := cf_loot_grant(me.id, a->>'item', (a->>'qty')::int, NULL, acc);
  END LOOP;
  UPDATE mail SET claimed_at = now(), read_at = coalesce(read_at, now()) WHERE id = m.id;
  RETURN 'Claimed! Everything is in your bag.';
END $$;

CREATE OR REPLACE FUNCTION delete_mail(p_id uuid) RETURNS void
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
BEGIN
  IF EXISTS (SELECT 1 FROM mail WHERE id = p_id AND recipient_id = auth.uid()
               AND attachments IS NOT NULL AND claimed_at IS NULL) THEN
    RAISE EXCEPTION 'Claim the gift in this letter first.';
  END IF;
  UPDATE mail SET deleted_by_recipient = true WHERE id = p_id AND recipient_id = auth.uid();
END $$;

-- Care packs (part 166) now arrive as a gift to claim.
CREATE OR REPLACE FUNCTION admin_send_care_pack(p_tier text, p_realm text, p_saying int DEFAULT NULL, p_note text DEFAULT NULL)
RETURNS text LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE
  me players := cf_admin_me(); pack jsonb := cf_care_pack(p_tier); sayings text[] := cf_oath_sayings();
  v_saying text; v_note text := left(trim(coalesce(p_note, '')), 300); v_realm_name text; t record; n int := 0; body text;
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
       || 'The stewards of the realm send you a ' || (pack->>'name') || '. Claim it below.'
       || CASE WHEN v_note <> '' THEN E'\n\n' || v_note ELSE '' END;
  FOR t IN SELECT id FROM players WHERE NOT is_bot AND (p_realm IS NULL OR home_realm_id = p_realm) ORDER BY id LOOP
    PERFORM cf_system_mail_gift(t.id, (pack->>'icon') || ' ' || (pack->>'name'), body, pack->'items');
    n := n + 1;
  END LOOP;
  IF n = 0 THEN RAISE EXCEPTION 'No lords to send to there.'; END IF;
  PERFORM cf_admin_log(me.id, 'CARE_PACK', NULL, jsonb_build_object('tier', pack->>'key', 'realm', p_realm, 'lords', n,
    'saying', v_saying, 'note', v_note,
    'label', (pack->>'name') || ' → ' || coalesce(v_realm_name, 'every realm') || ' (' || n || ' lords)'));
  RETURN (pack->>'name') || ' sent to ' || n || ' lord' || CASE WHEN n = 1 THEN '' ELSE 's' END
      || ' in ' || coalesce(v_realm_name, 'every realm') || '. They claim it from their mail.';
END $$;

REVOKE ALL ON FUNCTION cf_gift_attachments(jsonb), cf_system_mail_gift(uuid, text, text, jsonb) FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION claim_mail_gift(uuid) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION claim_mail_gift(uuid) TO authenticated;
