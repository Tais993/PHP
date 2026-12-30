ALTER TABLE account
    DROP CONSTRAINT account_name_format,
    ADD CONSTRAINT account_name_format CHECK (name COLLATE "C" ~ '^[A-Za-z0-9-]{3,32}$');
