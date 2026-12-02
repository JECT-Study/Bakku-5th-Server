-- 즉시 알림 중복 저장 방지용 멱등 키. 기존 행은 NULL이라 unique 제약에 걸리지 않는다 (#222)
ALTER TABLE notification_history ADD COLUMN notification_key VARCHAR(100);

-- 같은 멱등 키 · 받는 사람은 한 건만. notification_key가 NULL인 행은 서로 겹치지 않는다
CREATE UNIQUE INDEX uk_notification_history_key_receiver ON notification_history (notification_key, receiver_id);
