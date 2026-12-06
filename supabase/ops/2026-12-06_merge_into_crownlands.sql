-- One-off, already run live on 2026-12-06 (kept as a record; don't run again): everyone moves into Crownlands (realm-1).
--   * Lords of Aether Reach (realm-2) and Emberfall Wastes (realm-3) move free: no gems, nothing lost, no move cooldown, 8 h shield.
--   * MPD moves whole. Its realm-2 stronghold and banners can't come along, so they're taken down and their full cost refunded.
--   * The bots of realm-2 / realm-3 and their bot alliances are retired.
--   * Aether Reach and Emberfall Wastes become CLOSED (kept for future overflow).
DO $$
DECLARE
  dest text := 'realm-1'; p record; s record; v_lead record; b record; sh record; n int; i int; dx int; dy int; ok boolean; nx int; ny int; ldr record;
  moved text[] := '{}';
BEGIN
  -- 1. bots and bot-only alliances
  UPDATE realms SET bot_target = 0 WHERE id IN ('realm-2', 'realm-3');
  UPDATE players SET alliance_id = NULL, alliance_role = 'NONE' WHERE is_bot AND home_realm_id IN ('realm-2', 'realm-3') AND alliance_id IS NOT NULL;
  DELETE FROM alliances a WHERE a.realm_id IN ('realm-2', 'realm-3')
     AND NOT EXISTS (SELECT 1 FROM players q WHERE q.alliance_id = a.id AND NOT q.is_bot);
  DELETE FROM players WHERE is_bot AND home_realm_id IN ('realm-2', 'realm-3');
  GET DIAGNOSTICS n = ROW_COUNT; RAISE NOTICE 'bots retired: %', n;

  -- 2. MPD-style alliances (human ones in the closing realms): refund stronghold + banners, then move the alliance
  FOR v_lead IN SELECT a.* FROM alliances a WHERE a.realm_id IN ('realm-2', 'realm-3') LOOP
    FOR b IN SELECT * FROM alliance_banners WHERE alliance_id = v_lead.id LOOP
      UPDATE players SET stone = stone + 25000 WHERE id = coalesce((SELECT id FROM players WHERE id = b.placed_by AND alliance_id = v_lead.id), v_lead.leader_id);
    END LOOP;
    DELETE FROM alliance_banners WHERE alliance_id = v_lead.id;
    FOR sh IN SELECT * FROM strongholds WHERE alliance_id = v_lead.id LOOP
      UPDATE players SET stone = stone + 3000, gold = gold + 2000 WHERE id = v_lead.leader_id;
      DELETE FROM strongholds WHERE id = sh.id;
    END LOOP;
    UPDATE alliances SET realm_id = dest WHERE id = v_lead.id;
    PERFORM cf_system_message(v_lead.id, 'Our alliance has moved to Crownlands with all its members. The old stronghold and banners were refunded in full: raise them again in our new home.');
  END LOOP;

  -- 3. the lords: alliance leaders first, members land next to their leader when there's room
  FOR p IN SELECT q.* FROM players q LEFT JOIN alliances a ON a.id = q.alliance_id
            WHERE NOT q.is_bot AND q.home_realm_id IN ('realm-2', 'realm-3')
            ORDER BY q.alliance_id NULLS LAST, (a.leader_id = q.id) DESC LOOP
    nx := NULL; ny := NULL; ok := false;
    IF p.alliance_id IS NOT NULL THEN
      SELECT pos_x, pos_y INTO ldr FROM players WHERE alliance_id = p.alliance_id AND home_realm_id = dest AND NOT is_bot AND id <> p.id
       ORDER BY (id = (SELECT leader_id FROM alliances WHERE id = p.alliance_id)) DESC LIMIT 1;
      IF FOUND THEN
        FOR i IN 1..200 LOOP
          dx := (floor(random() * 13) - 6)::int; dy := (floor(random() * 13) - 6)::int;
          nx := ((ldr.pos_x / 14) + dx) * 14 + 7; ny := ((ldr.pos_y / 14) + dy) * 14 + 7;
          IF abs(dx) + abs(dy) >= 3 AND cf_castle_spot_ok(dest, p.id, nx, ny) THEN ok := true; EXIT; END IF;
        END LOOP;
      END IF;
    END IF;
    IF NOT ok THEN SELECT x, y INTO nx, ny FROM cf_castle_spot_outer(dest, p.id); END IF;
    IF nx IS NULL THEN RAISE EXCEPTION 'No room found for %', p.username; END IF;

    UPDATE alliance_invites SET status = 'EXPIRED' WHERE target_id = p.id AND status = 'PENDING';
    DELETE FROM alliance_applications WHERE player_id = p.id AND status = 'PENDING';
    DELETE FROM teleport_invites WHERE target_id = p.id;
    DELETE FROM royal_titles WHERE player_id = p.id AND realm_id = p.home_realm_id;
    UPDATE arena_teams SET realm_id = dest WHERE player_id = p.id;
    UPDATE players SET home_realm_id = dest, pos_x = nx, pos_y = ny, active_visit_realm_id = NULL WHERE id = p.id;
    PERFORM cf_apply_shield(p.id, 8);
    INSERT INTO migration_logs (player_id, from_realm, to_realm, paid_with, gem_cost, old_x, old_y, new_x, new_y, forfeited)
    VALUES (p.id, p.home_realm_id, dest, 'ADMIN', 0, p.pos_x, p.pos_y, nx, ny, '{}'::jsonb);
    PERFORM cf_system_mail(p.id, 'Welcome to Crownlands',
      format('All lords now share one realm. Your castle moved for free to X:%s Y:%s in Crownlands, with everything you own, and an 8-hour shield guards your arrival.%s',
             nx / 14, ny / 14,
             CASE WHEN p.alliance_id IS NOT NULL THEN ' Your alliance came with you.' ELSE ' Find an alliance from the Alliance tab.' END));
    moved := moved || (p.username || ' → ' || (nx / 14) || ',' || (ny / 14));
  END LOOP;

  -- 4. close the old realms
  UPDATE realms SET status = 'CLOSED', accepting_new_players = false WHERE id IN ('realm-2', 'realm-3');
  RAISE NOTICE 'moved: %', moved;
END $$;
