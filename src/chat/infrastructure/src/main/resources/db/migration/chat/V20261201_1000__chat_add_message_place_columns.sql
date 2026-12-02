ALTER TABLE chat_message
    ADD COLUMN place_name VARCHAR(100),
    ADD COLUMN place_address VARCHAR(255),
    ADD COLUMN place_latitude DOUBLE PRECISION,
    ADD COLUMN place_longitude DOUBLE PRECISION;

ALTER TABLE chat_message DROP CONSTRAINT ck_chat_message_type;
ALTER TABLE chat_message
    ADD CONSTRAINT ck_chat_message_type CHECK (type IN ('TEXT', 'IMAGE', 'PLACE', 'SYSTEM', 'CARD'));

ALTER TABLE chat_message DROP CONSTRAINT ck_chat_message_sender;
ALTER TABLE chat_message
    ADD CONSTRAINT ck_chat_message_sender CHECK (
        (type IN ('TEXT', 'IMAGE', 'PLACE') AND sender_user_id IS NOT NULL)
        OR (type IN ('SYSTEM', 'CARD') AND sender_user_id IS NULL AND client_message_id IS NULL)
    );

ALTER TABLE chat_message
    ADD CONSTRAINT ck_chat_message_place CHECK (
        (type = 'PLACE' AND place_name IS NOT NULL AND place_latitude IS NOT NULL AND place_longitude IS NOT NULL)
        OR (type != 'PLACE' AND place_name IS NULL AND place_address IS NULL
            AND place_latitude IS NULL AND place_longitude IS NULL)
    );
