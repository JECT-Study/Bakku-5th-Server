package com.ject.user.application.port;

import com.ject.user.application.dto.OpsAccess;

/**
 * 운영 전용 경로 열람 기록 저장소 출력 포트. 구현은 infrastructure가 담당한다.
 */
public interface OpsAccessLogRepository {

    void save(OpsAccess access);
}
