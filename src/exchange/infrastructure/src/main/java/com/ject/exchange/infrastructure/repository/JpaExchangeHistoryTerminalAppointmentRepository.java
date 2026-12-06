package com.ject.exchange.infrastructure.repository;

import com.ject.exchange.domain.domain.appointment.Appointment;
import com.ject.exchange.domain.domain.appointment.AppointmentStatus;
import com.ject.exchange.domain.repository.ExchangeHistoryTerminalAppointmentRepository;
import com.ject.exchange.infrastructure.entity.AppointmentConfirmationEntity;
import com.ject.exchange.infrastructure.entity.AppointmentEntity;
import com.ject.exchange.infrastructure.entity.AppointmentItemEntity;
import com.ject.exchange.infrastructure.jpa.AppointmentConfirmationEntityRepository;
import com.ject.exchange.infrastructure.jpa.AppointmentEntityRepository;
import com.ject.exchange.infrastructure.jpa.AppointmentItemEntityRepository;
import com.ject.exchange.infrastructure.mapper.AppointmentMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Repository
@RequiredArgsConstructor
public class JpaExchangeHistoryTerminalAppointmentRepository implements ExchangeHistoryTerminalAppointmentRepository {

    private static final Set<AppointmentStatus> TERMINAL_STATUSES =
            EnumSet.of(AppointmentStatus.NOT_MET, AppointmentStatus.CANCELED);

    private final AppointmentEntityRepository appointmentEntityRepository;
    private final AppointmentItemEntityRepository appointmentItemEntityRepository;
    private final AppointmentConfirmationEntityRepository appointmentConfirmationEntityRepository;

    @Override
    @Transactional(readOnly = true)
    public Map<Long, List<Appointment>> findTerminalAppointmentsByExchangeIdIn(Collection<Long> exchangeIds) {
        if (exchangeIds.isEmpty()) {
            return Map.of();
        }
        List<AppointmentEntity> appointments =
                appointmentEntityRepository.findByExchangeIdInAndStatusIn(exchangeIds, TERMINAL_STATUSES);
        if (appointments.isEmpty()) {
            return Map.of();
        }
        List<Long> appointmentIds = appointments.stream().map(AppointmentEntity::getId).toList();
        Map<Long, List<AppointmentItemEntity>> itemsByAppointmentId = appointmentItemEntityRepository
                .findByAppointmentIdInOrderBySortOrder(appointmentIds).stream()
                .collect(Collectors.groupingBy(item -> item.getAppointment().getId()));
        Map<Long, List<AppointmentConfirmationEntity>> confirmationsByAppointmentId =
                appointmentConfirmationEntityRepository.findByAppointmentIdInOrderByAnsweredAtAscIdAsc(appointmentIds)
                        .stream()
                        .collect(Collectors.groupingBy(confirmation -> confirmation.getAppointment().getId()));

        return appointments.stream()
                .map(entity -> AppointmentMapper.toDomain(entity,
                        itemsByAppointmentId.getOrDefault(entity.getId(), List.of()),
                        confirmationsByAppointmentId.getOrDefault(entity.getId(), List.of())))
                .collect(Collectors.groupingBy(Appointment::getExchangeId));
    }
}
