ALTER TABLE account ALTER COLUMN password_hash DROP NOT NULL;

CREATE TABLE account_identity
(
    provider   VARCHAR(32) NOT NULL,
    subject    TEXT        NOT NULL,
    account_id BIGINT      NOT NULL REFERENCES account (id) ON DELETE CASCADE,
    PRIMARY KEY (provider, subject)
);

CREATE INDEX account_identity_account_idx ON account_identity (account_id);
