-- 신고 처리 기록. 관리자 페이지(H)가 없는 동안 운영 전용 경로로 처리하고, 그 결과를 신고 행에 남긴다 (PM 12/02)
ALTER TABLE user_report
    ADD COLUMN status      VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    -- 처리 결과 조치. 경고 횟수는 이 값이 WARNED인 행을 센다
    ADD COLUMN action      VARCHAR(30),
    ADD COLUMN resolved_at TIMESTAMPTZ,
    -- 운영자 메모 (조치 이유, 참고 사항)
    ADD COLUMN memo        VARCHAR(300),
    ADD CONSTRAINT ck_user_report_status CHECK (status IN ('PENDING', 'RESOLVED')),
    ADD CONSTRAINT ck_user_report_action CHECK (action IS NULL OR action IN ('NONE', 'WARNED', 'RESTRICTED',
                                                                            'BANNED', 'CONTENT_DELETED'));

-- 처리할 신고부터 오래된 순으로 본다
CREATE INDEX idx_user_report_status_id ON user_report (status, id);

-- 경고 횟수 조회 (내 정보 · 누적 경고 확인)
CREATE INDEX idx_user_report_reported_member_action ON user_report (reported_member_id, action);
