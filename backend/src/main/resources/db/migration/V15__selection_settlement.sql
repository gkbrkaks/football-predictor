ALTER TABLE coupon_selections
    ADD COLUMN IF NOT EXISTS settlement VARCHAR(12);

UPDATE coupon_selections
SET settlement = CASE WHEN points > 0 THEN 'WON' ELSE 'LOST' END
WHERE scored = true AND settlement IS NULL;
