package com.ject.exchange.application.contract;

import java.util.Collection;
import java.util.List;

/**
 * 다른 BC가 회원의 노쇼 관련 약속 정보를 조회하는 계약 (MB-8).
 * 노쇼 원본(못 만난 이유)은 교환이 갖고 있고, 인정 여부는 회원이 갖고 있다 (결정 B9).
 */
public interface MemberNoShowAppointmentQuery {

    /**
     * 회원이 노쇼로 지목된 약속. 최신 약속순이다. memberId가 null이면 빈 목록
     */
    List<MemberNoShowAppointment> findReportedAgainst(Long memberId);

    /**
     * 회원이 참여한 약속 중 주어진 id의 약속. 지목 기록 없이 인정된 건의 약속 정보를 채우는 데 쓴다
     */
    List<MemberNoShowAppointment> findByIds(Long memberId, Collection<Long> appointmentIds);
}
