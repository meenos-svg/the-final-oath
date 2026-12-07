-- 188: Map bookmarks. Each lord saves spots on the realm map with a name, as FRIENDLY or ENEMY
-- (the two tabs of the bookmark book). Private to the lord who saved them; up to 200 each.

CREATE TABLE IF NOT EXISTS map_bookmarks (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  player_id uuid NOT NULL REFERENCES players(id) ON DELETE CASCADE DEFAULT auth.uid(),
  realm_id text NOT NULL,
  name text NOT NULL CHECK (char_length(name) BETWEEN 1 AND 40),
  x int NOT NULL CHECK (x BETWEEN 0 AND 899),
  y int NOT NULL CHECK (y BETWEEN 0 AND 899),
  kind text NOT NULL DEFAULT 'FRIENDLY' CHECK (kind IN ('FRIENDLY', 'ENEMY')),
  created_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS map_bookmarks_player_idx ON map_bookmarks (player_id, created_at DESC);

ALTER TABLE map_bookmarks ENABLE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS "own bookmarks read" ON map_bookmarks;
DROP POLICY IF EXISTS "own bookmarks add" ON map_bookmarks;
DROP POLICY IF EXISTS "own bookmarks change" ON map_bookmarks;
DROP POLICY IF EXISTS "own bookmarks remove" ON map_bookmarks;
CREATE POLICY "own bookmarks read" ON map_bookmarks FOR SELECT TO authenticated USING (player_id = (select auth.uid()));
CREATE POLICY "own bookmarks add" ON map_bookmarks FOR INSERT TO authenticated WITH CHECK (player_id = (select auth.uid()));
CREATE POLICY "own bookmarks change" ON map_bookmarks FOR UPDATE TO authenticated
  USING (player_id = (select auth.uid())) WITH CHECK (player_id = (select auth.uid()));
CREATE POLICY "own bookmarks remove" ON map_bookmarks FOR DELETE TO authenticated USING (player_id = (select auth.uid()));
REVOKE ALL ON map_bookmarks FROM anon;
GRANT SELECT, INSERT, UPDATE, DELETE ON map_bookmarks TO authenticated;

-- At most 200 bookmarks a lord.
CREATE OR REPLACE FUNCTION cf_bookmark_cap() RETURNS trigger
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public, extensions AS $$
BEGIN
  IF (SELECT count(*) FROM map_bookmarks WHERE player_id = NEW.player_id) >= 200 THEN
    RAISE EXCEPTION 'Your bookmark book is full (200). Remove some first.';
  END IF;
  RETURN NEW;
END $$;
DROP TRIGGER IF EXISTS map_bookmarks_cap ON map_bookmarks;
CREATE TRIGGER map_bookmarks_cap BEFORE INSERT ON map_bookmarks FOR EACH ROW EXECUTE FUNCTION cf_bookmark_cap();
REVOKE ALL ON FUNCTION cf_bookmark_cap() FROM PUBLIC, anon, authenticated;
