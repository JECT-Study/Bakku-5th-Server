package com.ject.user.application.port;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

/**
 * 노쇼 기록 화면(MB-8)에 쓰는 약속 조회 출력 포트. 구현은 교환 파트 조회를 부르는 infrastructure Adapter가 담당한다.
 * 노쇼 원본(못 만난 이유)은 교환이 갖고 있고 회원은 인정 여부만 갖고 있다 (결정 B9).
 */
public interface NoShowAppointmentPort {

    /**
     * 이 회원이 노쇼로 지목된 약속. 최신 약속순
     */
    List<NoShowAppointmentView> findReportedAgainst(Long memberId);

    /**
     * 이 회원이 참여한 약속 중 주어진 id의 약속. 지목 기록 없이 인정된 건의 약속 정보를 채운다
     */
    List<NoShowAppointmentView> findByIds(Long memberId, Collection<Long> appointmentIds);

    /**
     * @param counterpartId 교환 상대. 노쇼로 지목한 쪽이다
     * @param scheduledAt   약속 일시. 시간을 정하지 않은 약속이면 null
     * @param reportedAt    상대가 노쇼로 답한 시각. 지목 기록이 없으면 null
     */
    record NoShowAppointmentView(Long appointmentId, Long counterpartId, Instant scheduledAt, String placeName,
                                 Instant reportedAt) {
    }
}
