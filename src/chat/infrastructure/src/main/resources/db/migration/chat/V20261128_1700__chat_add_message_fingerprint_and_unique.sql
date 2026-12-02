ALTER TABLE chat_message ADD COLUMN request_fingerprint VARCHAR(64);

ALTER TABLE chat_message
    ADD CONSTRAINT uq_chat_message_sender_client_message UNIQUE (sender_user_id, client_message_id);
