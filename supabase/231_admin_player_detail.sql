-- 231: admin_player_detail(player): one lord's full picture for the Oath Command companion app (admins only).
--   Read-only: castle, honor, VIP, gems, open resources and the Storehouse's safe amounts, troops at home,
--   what's away (cf_away_list), marches out, shield / War Frenzy, last seen, joined, realm and alliance.

CREATE OR REPLACE FUNCTION admin_player_detail(p_player uuid) RETURNS jsonb
LANGUAGE plpgsql VOLATILE SECURITY DEFINER SET search_path = public AS $$
DECLARE me players := cf_admin_me(); t players; tag text; aname text;
BEGIN
  SELECT * INTO t FROM players WHERE id = p_player;
  IF NOT FOUND THEN RAISE EXCEPTION 'No such lord.'; END IF;
  SELECT a.tag, a.name INTO tag, aname FROM alliances a WHERE a.id = t.alliance_id;
  RETURN jsonb_build_object(
    'id', t.id, 'name', t.username, 'realm', t.home_realm_id, 'tag', tag, 'alliance', aname,
    'bot', t.is_bot, 'admin', cf_is_admin(t.id), 'x', t.pos_x, 'y', t.pos_y,
    'power', t.power, 'keep', t.keep_level, 'honor', t.honor, 'vip_points', t.vip_points, 'gems', t.gems,
    'stamina', t.stamina, 'storehouse', t.storehouse_level,
    'res', jsonb_build_object('food', t.food, 'timber', t.timber, 'stone', t.stone, 'gold', t.gold),
    'safe', jsonb_build_object('food', cf_vault_safe(t, 'food'), 'timber', cf_vault_safe(t, 'timber'),
                               'stone', cf_vault_safe(t, 'stone'), 'gold', cf_vault_safe(t, 'gold')),
    'troops', cf_player_troops(t),
    'away', cf_away_list(t.id),
    'marches_out', (SELECT count(*) FROM marches m WHERE m.player_id = t.id AND m.status IN ('MARCHING', 'ARRIVED', 'RETURNING')),
    'shield_until', CASE WHEN t.shield_until > now() THEN t.shield_until END,
    'frenzy_until', CASE WHEN t.frenzy_until > now() THEN t.frenzy_until END,
    'muted_until', (SELECT until FROM player_mutes WHERE player_id = t.id AND until > now()),
    'last_seen', t.last_seen_at, 'joined', t.created_at);
END $$;
REVOKE ALL ON FUNCTION admin_player_detail(uuid) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION admin_player_detail(uuid) TO authenticated;
