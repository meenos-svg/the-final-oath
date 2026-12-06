-- District War testing commands (part 171). Paste ONE block at a time into the Supabase SQL editor.
-- Change 'realm-1' if you test another realm. These are for testing only: the live event will run on a schedule.
-- Note: blocks 1-3 mail every human in the realm (the phase announcement), like the real event.

-- 1. START the District Wars now (day 1: every gate sealed)
UPDATE realm_war_state SET launched_at = now() WHERE realm_id = 'realm-1';
SELECT cf_district_phase('realm-1', 'SEALED');

-- 2. JUMP to the Border Wars (day 8: border gates open)
UPDATE realm_war_state SET launched_at = now() - interval '7 days' WHERE realm_id = 'realm-1';
SELECT cf_district_phase('realm-1', 'BORDER_WARS');

-- 3. JUMP to the Crownlands Conquest (day 22: Imperial Gates open too)
UPDATE realm_war_state SET launched_at = now() - interval '21 days' WHERE realm_id = 'realm-1';
SELECT cf_district_phase('realm-1', 'CROWNLANDS');

-- 4. OPEN every declared siege's window now (skips the 1-hour notice)
UPDATE district_sieges SET window_start = now(), window_end = now() + interval '2 hours'
 WHERE realm_id = 'realm-1' AND status = 'DECLARED';
SELECT cf_district_tick();

-- 5. END open sieges now: true = attackers win, false = defenders hold
SELECT cf_end_siege(id, true) FROM district_sieges WHERE realm_id = 'realm-1' AND status IN ('DECLARED', 'ACTIVE');

-- 6. CLEAR the 24-hour peace so structures can be besieged again right away
UPDATE border_gates SET peace_until = NULL WHERE realm_id = 'realm-1';
UPDATE district_capitals SET peace_until = NULL WHERE realm_id = 'realm-1';

-- 7. SEE where things stand
SELECT phase, launched_at FROM realm_war_state WHERE realm_id = 'realm-1';
SELECT structure_name, status, window_start, window_end, att_hold_secs FROM district_sieges
 WHERE realm_id = 'realm-1' ORDER BY declared_at DESC LIMIT 10;
SELECT d.name, a.tag AS ruler FROM districts d LEFT JOIN alliances a ON a.id = d.ruler_alliance_id WHERE d.realm_id = 'realm-1' ORDER BY d.slot;

-- 8. RESET everything back to before launch: sieges cancelled, garrisons sent home with their troops,
--    every gate / Keep / Fortress back to its guardians, rulers, officers and tax cleared, gates open.
DO $reset$
DECLARE r text := 'realm-1'; g record;
BEGIN
  UPDATE district_sieges SET status = 'CANCELLED', ended_at = now() WHERE realm_id = r AND status IN ('DECLARED', 'ACTIVE');
  FOR g IN SELECT lg.* FROM landmark_garrisons lg JOIN landmarks l ON l.id = lg.landmark_id
            WHERE l.realm_id = r AND l.kind IN ('GATE', 'KEEP', 'FORTRESS') LOOP
    PERFORM cf_return_troops(g.player_id, g.troops_json);
    DELETE FROM landmark_garrisons WHERE id = g.id;
  END LOOP;
  UPDATE landmarks SET holder_alliance_id = NULL, holder_since = NULL WHERE realm_id = r AND kind IN ('GATE', 'KEEP', 'FORTRESS');
  UPDATE border_gates SET holder_alliance_id = NULL, peace_until = NULL WHERE realm_id = r;
  UPDATE district_capitals SET holder_alliance_id = NULL, peace_until = NULL WHERE realm_id = r AND kind <> 'THRONE';
  UPDATE districts SET ruler_alliance_id = NULL, ruled_since = NULL, tax_pool = '{}'::jsonb, tax_total = 0 WHERE realm_id = r;
  DELETE FROM district_officers WHERE realm_id = r;
  UPDATE realm_war_state SET launched_at = NULL WHERE realm_id = r;
  PERFORM cf_district_phase(r, 'PREVIEW');
END $reset$;

-- Realm War (Step 4) start / reset commands will be added here when it is built.
