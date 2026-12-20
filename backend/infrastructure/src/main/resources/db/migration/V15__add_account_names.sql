ALTER TABLE account ADD COLUMN name VARCHAR(32);

UPDATE account SET name = 'user-' || id;

ALTER TABLE account ALTER COLUMN name SET NOT NULL;
ALTER TABLE account ADD CONSTRAINT account_name_format CHECK (name COLLATE "C" ~ '^[a-z0-9-]{3,32}$');
CREATE UNIQUE INDEX account_name_unique ON account (LOWER(name));
