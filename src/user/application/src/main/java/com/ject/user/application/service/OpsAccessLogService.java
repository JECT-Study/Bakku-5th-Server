package com.ject.user.application.service;

import com.ject.user.application.dto.OpsAccess;
import com.ject.user.application.port.OpsAccessLogRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 운영 전용 경로를 누가 언제 무엇을 봤는지 남긴다 (PM 12/04, 처리방침 · 내부 기준에 맞춰 1년 이상 보관).
 * 지우는 배치를 두지 않아 기록은 계속 남는다.
 */
@Service
public class OpsAccessLogService {

    private final OpsAccessLogRepository opsAccessLogRepository;

    public OpsAccessLogService(OpsAccessLogRepository opsAccessLogRepository) {
        this.opsAccessLogRepository = opsAccessLogRepository;
    }

    /**
     * 호출이 끝난 뒤 기록한다. 기록에 실패하면 예외가 그대로 올라가고, 이미 끝난 운영 조치를 되돌리지 않도록
     * 부르는 쪽(필터)이 로그로만 남긴다.
     */
    @Transactional
    public void record(OpsAccess access) {
        opsAccessLogRepository.save(access);
    }
}
