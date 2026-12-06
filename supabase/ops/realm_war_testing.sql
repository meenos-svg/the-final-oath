-- Realm War testing commands (part 173). The Admin panel's "Realm War (testing)" section does the same;
-- these work from the Supabase SQL editor too (the editor isn't signed in, so they call the inner functions).

-- START realm-1 vs stress-1: rifts open in 5 minutes, war lasts 24 hours, Castle 1+ may cross
INSERT INTO realm_wars (realm_a, realm_b, invasion_starts_at, ends_at, min_castle, points_at)
VALUES ('realm-1', 'stress-1', now() + interval '5 minutes', now() + interval '5 minutes' + interval '24 hours', 1, now());
UPDATE realm_war_state SET in_realm_war = true WHERE realm_id IN ('realm-1', 'stress-1');

-- OPEN the rifts now
UPDATE realm_wars SET invasion_starts_at = now() WHERE status = 'PREP';
SELECT cf_realm_war_tick();

-- SEE the war
SELECT realm_a, score_a, score_b, realm_b, status, invasion_starts_at, ends_at FROM realm_wars ORDER BY starts_at DESC LIMIT 3;
SELECT p.username, v.home_realm_id, v.target_realm_id, v.status FROM realm_war_invaders v JOIN players p ON p.id = v.player_id;

-- END now with rewards (true) or call it off without rewards (false). Every invader goes home.
SELECT cf_end_realm_war(id, true) FROM realm_wars WHERE status IN ('PREP', 'INVASION');

-- BRING every invader home (any time)
SELECT cf_war_send_home(player_id, 'An admin brought every invader home.') FROM realm_war_invaders;

-- CLEAR the winner's banner in the realm browser
UPDATE realms SET war_banner = NULL, war_banner_until = NULL;
