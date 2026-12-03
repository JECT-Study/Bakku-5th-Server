-- 약속 제안 자동 만료(E-10-1, #261)가 돌아와 #117에서 비워 둔 만료 시각을 되살린다 (AC-2)
UPDATE exchange_appointment
SET expires_at = CASE
    WHEN time_type = 'NOW' THEN created_at + INTERVAL '24 hours'
    ELSE LEAST(created_at + INTERVAL '24 hours', scheduled_at)
END
WHERE expires_at IS NULL;

ALTER TABLE exchange_appointment
    ALTER COLUMN expires_at SET NOT NULL;
