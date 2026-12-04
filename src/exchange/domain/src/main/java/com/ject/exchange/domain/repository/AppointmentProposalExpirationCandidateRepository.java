package com.ject.exchange.domain.repository;

import java.time.Instant;
import java.util.List;

/**
 * 약속 제안 자동 만료 후보 ID 조회. {@link AppointmentRepository}에 추가하면 기존 테스트 Fake를 모두 고쳐야 해서
 * 별도 작은 계약으로 둔다 (AC-3, E-10-1, #261)
 */
public interface AppointmentProposalExpirationCandidateRepository {

    /**
     * 상태가 PROPOSED이고 만료 시각이 now 이하인 약속 ID를 ID 오름차순, 최대 limit개 반환한다. 엔티티를
     * 영속성 컨텍스트에 올리지 않는 스칼라 조회여야 한다
     */
    List<Long> findDueIds(Instant now, int limit);
}
