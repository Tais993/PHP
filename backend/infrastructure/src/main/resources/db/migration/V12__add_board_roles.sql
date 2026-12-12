CREATE TABLE board_access
(
    board_id   BIGINT NOT NULL REFERENCES board (id) ON DELETE CASCADE,
    account_id BIGINT NOT NULL REFERENCES account (id),
    role       VARCHAR(6) NOT NULL CHECK (role IN ('VIEWER', 'EDITOR', 'OWNER')),
    PRIMARY KEY (board_id, account_id)
);

CREATE INDEX board_access_account_idx ON board_access (account_id);

INSERT INTO board_access (board_id, account_id, role)
SELECT id, owner_account_id, 'OWNER'
FROM board
WHERE owner_account_id IS NOT NULL;

INSERT INTO board_access (board_id, account_id, role)
SELECT board_id, account_id, 'EDITOR'
FROM board_member
ON CONFLICT (board_id, account_id) DO NOTHING;

DROP TABLE board_member;
ALTER TABLE board DROP COLUMN owner_account_id;
