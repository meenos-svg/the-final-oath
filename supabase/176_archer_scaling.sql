-- 176: archers scale with tier.
-- Archers trail cavalry in attack, defense and HP at almost the same cost, and
-- the gap widens every tier (equal-cost score out of 60, average 30:
-- T1 22, T3 15, T4 8). A flat buff could not close it, so the archer bonus now
-- grows with tier:
--   HP:     +30% at T1, +40% T2, +50% T3, +60% T4   (was a flat +15% from 174)
--   attack: +10% at T1, +20% T2, +30% T3, +40% T4
-- Sandbox result: pure archers 29 / 28 / 29 at T1 / T3 / T4; the best mixes do
-- not change and no archer-heavy army reaches the top 8.
-- Needs 175 first. Safe to run more than once.

DO $patch$
DECLARE
  d text := pg_get_functiondef('cf_battle_sim'::regproc);
  old_line text := 'IF k = ''archers'' THEN eh[i] := eh[i] * 1.15; END IF;   -- part 174: archers +15% HP';
  new_line text := 'IF k = ''archers'' THEN eh[i] := eh[i] * (1.30 + 0.10 * (t - 1)); ea[i] := ea[i] * (1.10 + 0.10 * (t - 1)); END IF;   -- part 176: archers scale with tier';
BEGIN
  IF position('part 176' IN d) > 0 THEN
    RETURN;
  END IF;
  IF position(old_line IN d) = 0 THEN
    RAISE EXCEPTION '176: archer line from 174 not found in cf_battle_sim';
  END IF;
  EXECUTE replace(d, old_line, new_line);
END
$patch$;
