-- Part 207: the Arena and Expedition broke when part 199 added hero columns (talents, talent_resets): cf_lineup_side
--   built heroes with a positional ROW(...)::player_heroes ("cannot cast type record to player_heroes"). Heroes are now
--   built by column name (jsonb_populate_record), so new hero columns can't break it again.
DO $patch$
DECLARE src text := pg_get_functiondef('cf_lineup_side(jsonb)'::regprocedure); out text; n int;
BEGIN
  IF src NOT LIKE '%)::player_heroes%' THEN RETURN; END IF;
  out := regexp_replace(src,
    'ROW\(NULL::uuid, (\w+)\.key, \((\w+)->>''stars''\)::int, 0, \(\w+->>''level''\)::int, 0,\s*ARRAY\(SELECT jsonb_array_elements_text\(\w+->''skills''\)::int\)\)::player_heroes',
    'jsonb_populate_record(NULL::player_heroes, jsonb_build_object(''hero_key'', \1.key, ''stars'', (\2->>''stars'')::int, ''shards'', 0, ''level'', (\2->>''level'')::int, ''xp'', 0, ''skills'', ARRAY(SELECT jsonb_array_elements_text(\2->''skills'')::int)))', 'g');
  n := (length(out) - length(replace(out, 'jsonb_populate_record(NULL::player_heroes', ''))) / length('jsonb_populate_record(NULL::player_heroes');
  IF n <> 2 OR out LIKE '%)::player_heroes%' THEN RAISE EXCEPTION 'part 207: expected 2 hero builds in cf_lineup_side, found %', n; END IF;
  EXECUTE out;
END $patch$;
