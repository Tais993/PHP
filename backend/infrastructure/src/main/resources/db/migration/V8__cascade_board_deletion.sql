ALTER TABLE task
    DROP CONSTRAINT task_board_id_fkey,
    ADD CONSTRAINT task_board_id_fkey
        FOREIGN KEY (board_id) REFERENCES board (id) ON DELETE CASCADE;

ALTER TABLE board_status
    DROP CONSTRAINT board_status_board_id_fkey,
    ADD CONSTRAINT board_status_board_id_fkey
        FOREIGN KEY (board_id) REFERENCES board (id) ON DELETE CASCADE;
