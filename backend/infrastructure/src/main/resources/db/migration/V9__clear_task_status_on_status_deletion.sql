ALTER TABLE task
    DROP CONSTRAINT task_status_fkey,
    DROP CONSTRAINT task_board_status_fk,
    ADD CONSTRAINT task_board_status_fk
        FOREIGN KEY (board_id, status)
            REFERENCES board_status (board_id, id)
            ON DELETE SET NULL (status);
