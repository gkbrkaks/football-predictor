-- Deactivate legacy mock seed matches so only football-data.org synced matches appear.
UPDATE matches SET status = 'CANCELLED'
WHERE external_id LIKE 'mock-%';
