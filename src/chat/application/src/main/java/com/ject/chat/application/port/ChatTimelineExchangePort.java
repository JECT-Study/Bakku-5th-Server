package com.ject.chat.application.port;

import com.ject.chat.application.dto.ChatAppointmentExchange;

import java.util.Collection;
import java.util.List;

/**
 * 타임라인 메시지 처리에 필요한 exchange BC 역조회 Port (#204, R1)
 */
public interface ChatTimelineExchangePort {

    /**
     * 약속 ID별 교환 ID를 조회한다. 관계가 없는 약속 ID는 결과에서 빠진다
     */
    List<ChatAppointmentExchange> findAppointmentExchanges(Collection<Long> appointmentIds);

    /**
     * 주어진 글을 첨부(offered item)로 사용한 교환 ID를 중복 없이 조회한다
     */
    List<Long> findExchangeIdsByOfferedPostIds(Collection<Long> postIds);
}
