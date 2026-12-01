package com.ject.exchange.application.contract;

import java.util.Collection;
import java.util.List;

/**
 * chat BC가 타임라인 메시지 처리에 필요한 exchange BC 역조회 계약. chat은 exchange repository를 직접
 * 참조하지 않고 이 계약을 통해서만 조회한다 (#204, R1)
 */
public interface ChatTimelineExchangeQuery {

    /**
     * 약속 ID별 교환 ID를 조회한다. 관계가 없는 약속 ID는 결과에서 빠진다
     */
    List<AppointmentExchangeId> findAppointmentExchangeIds(Collection<Long> appointmentIds);

    /**
     * 주어진 글을 첨부(offered item)로 사용한 교환 ID를 중복 없이 조회한다
     */
    List<Long> findExchangeIdsByOfferedPostIds(Collection<Long> postIds);
}
