-- Seed migrations inserted explicit IDs without advancing sequences.
-- Without this fix, the next INSERT tries id=1 again and fails.

SELECT setval(
    pg_get_serial_sequence('leagues', 'id'),
    GREATEST(COALESCE((SELECT MAX(id) FROM leagues), 1), 1)
);

SELECT setval(
    pg_get_serial_sequence('seasons', 'id'),
    GREATEST(COALESCE((SELECT MAX(id) FROM seasons), 1), 1)
);

SELECT setval(
    pg_get_serial_sequence('matches', 'id'),
    GREATEST(COALESCE((SELECT MAX(id) FROM matches), 1), 1)
);

SELECT setval(
    pg_get_serial_sequence('users', 'id'),
    GREATEST(COALESCE((SELECT MAX(id) FROM users), 1), 1)
);
