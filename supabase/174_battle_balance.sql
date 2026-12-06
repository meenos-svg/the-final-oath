-- Part 174: battle balance (from the 4,096-battle test and its sandbox follow-ups).
--  1. Siege at a castle fires at the traps AND the troops at full strength (it used to hit only traps until all were broken).
--  2. Mages counter siege (+30%); siege no longer counters mages.
--  3. Light splash: siege also hits the enemy front line for 15% of its damage; mages add a 10% splash on the back line.
--  4. Archers have 15% more HP.
-- Open-field balance is unchanged (attackers win 46-47% of equal-power fights); castles still favour the defender.

DO $patch$
DECLARE d text;
BEGIN
  d := pg_get_functiondef('cf_battle_sim(jsonb,jsonb,jsonb,jsonb,jsonb,jsonb,double precision,jsonb,double precision,bigint,jsonb,jsonb)'::regprocedure);
  IF position('part 174' IN d) = 0 THEN
    -- 1. siege: traps and troops
    d := regexp_replace(d, 'tbroken := tbroken \+ kk; kills\[i\] := kills\[i\] \+ kk;(\s*)END LOOP;(\s*)CONTINUE;',
                        'tbroken := tbroken + kk; kills[i] := kills[i] + kk;\1END LOOP;   -- part 174: siege still fires at the troops');
    -- 3. splash
    d := regexp_replace(d, 'IF j2 = 1 THEN tgt := cf_bq_back\(alive, en \+ 1, en \+ 24, thresh\[2 - s\]\); share := 1; END IF;',
      'IF j2 = 1 THEN tgt := cf_bq_back(alive, en + 1, en + 24, thresh[2 - s]); share := 1; ELSIF j2 = 2 THEN tgt := front; share := 0.15; END IF;   -- part 174: siege splash');
    d := replace(d, 'ELSIF j2 = 2 AND flt > 0 THEN tgt := flt; share := 0.20; END IF;',
      'ELSIF j2 = 2 AND flt > 0 THEN tgt := flt; share := 0.20; ELSIF j2 = 3 THEN tgt := cf_bq_back(alive, en + 1, en + 24, thresh[2 - s]); share := 0.10; END IF;   -- part 174: mage splash');
    -- 4. archer HP
    d := regexp_replace(d, '(tot0\[s \+ 1\] := tot0\[s \+ 1\] \+ cnt\[i\];)', 'IF k = ''archers'' THEN eh[i] := eh[i] * 1.15; END IF;   -- part 174: archers +15% HP' || E'\n' || '\1');   -- real line break (see 175)
    IF (length(d) - length(replace(d, 'part 174', ''))) / 8 <> 4 THEN RAISE EXCEPTION 'part 174: cf_battle_sim patterns not all found'; END IF;
    EXECUTE d;
  END IF;

  -- 2. counters
  d := pg_get_functiondef('cf_bq_counter(text,text)'::regprocedure);
  IF position('WHEN y = ''siege'' THEN 1.30' IN d) = 0 THEN
    d := replace(d, 'WHEN y IN (''cavalry'', ''archers'') THEN 0.80 ELSE 1.0 END', 'WHEN y IN (''cavalry'', ''archers'') THEN 0.80 WHEN y = ''siege'' THEN 1.30 ELSE 1.0 END');
    d := replace(d, 'WHEN y IN (''mages'', ''archers'', ''siege'') THEN 1.20', 'WHEN y IN (''archers'', ''siege'') THEN 1.20');
    IF position('WHEN y = ''siege'' THEN 1.30' IN d) = 0 OR position('''mages'', ''archers'', ''siege''' IN d) > 0 THEN
      RAISE EXCEPTION 'part 174: cf_bq_counter patterns not found';
    END IF;
    EXECUTE d;
  END IF;
END $patch$;
