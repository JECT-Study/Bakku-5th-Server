package com.ject.exchange.domain.repository;

import java.time.Instant;
import java.util.List;

/**
 * 자동 완료 후보 약속 ID 조회. {@link AppointmentRepository}에 추가하면 기존 테스트 Fake 전부를 고쳐야 해서
 * 별도 작은 계약으로 둔다 (F-03-1, #249)
 */
public interface AppointmentAutoCompletionCandidateRepository {

    /**
     * 자동 완료 기한(질문 개시 시각 + 3일)이 지난 무응답 CONFIRMED 약속 ID를 ID 오름차순, 최대 limit개 반환한다.
     * 엔티티를 영속성 컨텍스트에 올리지 않는 스칼라 조회여야 한다
     */
    List<Long> findDueIds(Instant now, int limit);
}
