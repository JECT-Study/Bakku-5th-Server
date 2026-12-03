package com.ject.exchange.domain.repository;

import com.ject.exchange.domain.domain.appointment.NoShowAppointment;

import java.util.Collection;
import java.util.List;

/**
 * 노쇼 기록 화면(MB-8)에 쓰는 약속 조회. 다른 BC가 보는 값이라 읽기만 한다.
 */
public interface NoShowAppointmentRepository {

    /**
     * 회원이 노쇼로 지목된 약속. 상대가 [교환하지 못했어요]에서 노쇼를 고른 건만 최신 약속순으로 준다 (F-04-1).
     */
    List<NoShowAppointment> findReportedAgainst(Long memberId);

    /**
     * 회원이 참여한 약속 중 주어진 id의 약속. 운영자가 인정한 기록의 약속 정보를 채우는 데 쓴다.
     */
    List<NoShowAppointment> findByIds(Long memberId, Collection<Long> appointmentIds);
}
