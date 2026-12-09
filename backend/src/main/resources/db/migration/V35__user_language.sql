-- App language of the user (tr, en, de, ...): notifications and e-mails are written in it.
ALTER TABLE users ADD COLUMN language VARCHAR(8);
