CREATE TABLE account
(
    id            BIGINT PRIMARY KEY GENERATED ALWAYS AS IDENTITY,
    email         VARCHAR(254) NOT NULL,
    password_hash TEXT         NOT NULL,
    CONSTRAINT account_email_normalized CHECK (
        email <> '' AND email = LOWER(email) AND email !~ '^[[:space:]]|[[:space:]]$'
    ),
    CONSTRAINT account_email_unique UNIQUE (email)
);
