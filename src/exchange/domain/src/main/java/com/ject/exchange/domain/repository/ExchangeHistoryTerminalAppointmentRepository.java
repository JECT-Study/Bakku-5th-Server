package com.ject.exchange.domain.repository;

import com.ject.exchange.domain.domain.appointment.Appointment;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 교환 내역 목록용 종료 약속 일괄 조회. {@link AppointmentRepository}에 추가하면 기존 테스트 Fake 전부를
 * 고쳐야 해서 별도 작은 계약으로 둔다 (G-04-1)
 */
public interface ExchangeHistoryTerminalAppointmentRepository {

    /**
     * 주어진 교환 ID들의 종료(NOT_MET · CANCELED) 약속을 교환별로 일괄 조회한다. 교환 내역 목록이 각 교환의
     * 대표 못 만남/취소 약속(최근 resolvedAt)을 고르는 데 쓴다 (AC-3, AC-8)
     *
     * @param exchangeIds 교환 ID 목록
     * @return 교환 ID별 종료 약속 목록. 종료 약속이 없는 교환 ID는 결과에서 빠진다
     */
    Map<Long, List<Appointment>> findTerminalAppointmentsByExchangeIdIn(Collection<Long> exchangeIds);
}
