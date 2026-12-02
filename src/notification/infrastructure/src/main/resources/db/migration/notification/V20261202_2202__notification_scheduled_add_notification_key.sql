-- 예약 발송 시 즉시 알림과 같은 멱등 키 · 받는 사람별 푸시 허용 여부를 함께 보존한다 (#222)
ALTER TABLE notification_scheduled ADD COLUMN notification_key VARCHAR(100);
-- 기존 예약은 방 알림 분리 이전 데이터라 늘 푸시했던 것과 같게 기본값을 TRUE로 채운다
ALTER TABLE notification_scheduled ADD COLUMN push_allowed BOOLEAN NOT NULL DEFAULT TRUE;
