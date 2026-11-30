-- Private and public leagues hold at most 20 players. Leagues that already have more keep their
-- members, they just cannot take new ones.
UPDATE leagues SET max_members = 20 WHERE league_type IN ('PRIVATE', 'PUBLIC') AND max_members <> 20;
