ALTER TABLE board
    ADD COLUMN owner_account_id BIGINT REFERENCES account (id);

CREATE INDEX board_owner_account_idx ON board (owner_account_id);

CREATE TABLE board_member
(
    board_id   BIGINT NOT NULL REFERENCES board (id) ON DELETE CASCADE,
    account_id BIGINT NOT NULL REFERENCES account (id) ON DELETE CASCADE,
    PRIMARY KEY (board_id, account_id)
);

CREATE INDEX board_member_account_idx ON board_member (account_id);
