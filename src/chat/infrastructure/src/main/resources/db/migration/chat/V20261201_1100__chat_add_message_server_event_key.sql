ALTER TABLE chat_message ADD COLUMN server_event_key VARCHAR(255);

ALTER TABLE chat_message
    ADD CONSTRAINT uq_chat_message_server_event_key UNIQUE (server_event_key);
