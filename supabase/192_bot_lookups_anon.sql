-- 192: The Discord bot calls bot_alliance / bot_leaderboard / bot_player with the anon key, so they go back to
-- anon (191 had made them signed-in only). Read-only lookups; the advisor warns about these 3 only.
GRANT EXECUTE ON FUNCTION bot_alliance(text), bot_leaderboard(), bot_player(text) TO anon;
