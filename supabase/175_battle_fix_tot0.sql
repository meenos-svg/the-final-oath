-- 175: fix for 174's archer HP patch.
-- 174 put the archer +15% HP line in front of the troop-total line, but the
-- separator went in as the two characters "\n" instead of a real line break.
-- That left "tot0[s + 1] := tot0[s + 1] + cnt[i];" inside the comment, so
-- tot0 stayed 0: the 1% break threshold for armies over 25k troops fell back
-- to the 250 minimum. Archer HP itself worked. This puts the line break back.
-- Safe to run more than once; does nothing if the text is already right.

DO $fix$
DECLARE
  d text := pg_get_functiondef('cf_battle_sim'::regproc);
BEGIN
  IF position(E'archers +15% HP\\ntot0' IN d) > 0 THEN
    d := replace(d, E'archers +15% HP\\ntot0', E'archers +15% HP\n                tot0');
    EXECUTE d;
  END IF;
  d := pg_get_functiondef('cf_battle_sim'::regproc);
  IF d !~ E'\n\\s*tot0\\[s \\+ 1\\] := tot0\\[s \\+ 1\\] \\+ cnt\\[i\\];' THEN
    RAISE EXCEPTION '175: troop-total line still not active in cf_battle_sim';
  END IF;
END
$fix$;
