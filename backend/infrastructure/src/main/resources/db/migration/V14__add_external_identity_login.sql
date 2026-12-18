ALTER TABLE account_identity ADD COLUMN login TEXT;
ALTER TABLE account_identity ADD CONSTRAINT account_identity_account_provider_unique UNIQUE (account_id, provider);
