-- The global league holds every player; the seed gave it the 50-member default of normal leagues.
UPDATE leagues SET max_members = 999999 WHERE league_type = 'GLOBAL' AND max_members < 999999;
