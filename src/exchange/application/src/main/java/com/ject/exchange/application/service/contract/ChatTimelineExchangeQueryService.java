package com.ject.exchange.application.service.contract;

import com.ject.exchange.application.contract.AppointmentExchangeId;
import com.ject.exchange.application.contract.ChatTimelineExchangeQuery;
import com.ject.exchange.domain.repository.AppointmentRepository;
import com.ject.exchange.domain.repository.ExchangeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * chat BC의 {@code ChatTimelineExchangeQuery} 계약 구현. ID 값만 반환하는 스칼라 조회다 (#204, R1)
 */
@Service
@RequiredArgsConstructor
public class ChatTimelineExchangeQueryService implements ChatTimelineExchangeQuery {

    private final AppointmentRepository appointmentRepository;
    private final ExchangeRepository exchangeRepository;

    @Override
    @Transactional(readOnly = true)
    public List<AppointmentExchangeId> findAppointmentExchangeIds(Collection<Long> appointmentIds) {
        if (appointmentIds.isEmpty()) {
            return List.of();
        }
        Map<Long, Long> exchangeIdByAppointmentId =
                appointmentRepository.findExchangeIdsByAppointmentIdIn(appointmentIds);
        return exchangeIdByAppointmentId.entrySet().stream()
                .map(entry -> new AppointmentExchangeId(entry.getKey(), entry.getValue()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Long> findExchangeIdsByOfferedPostIds(Collection<Long> postIds) {
        if (postIds.isEmpty()) {
            return List.of();
        }
        return exchangeRepository.findIdsByOfferedSourcePostIdIn(postIds);
    }
}
