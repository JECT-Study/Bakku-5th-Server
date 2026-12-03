package com.ject.user.infrastructure.adapter;

import com.ject.exchange.application.contract.MemberNoShowAppointment;
import com.ject.exchange.application.contract.MemberNoShowAppointmentQuery;
import com.ject.user.application.port.NoShowAppointmentPort;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;

/**
 * 노쇼 기록 화면(MB-8)의 약속 정보를 교환 파트 조회 계약으로 읽는다 (결정 B9).
 */
@Component
public class NoShowAppointmentAdapter implements NoShowAppointmentPort {

    private final MemberNoShowAppointmentQuery memberNoShowAppointmentQuery;

    public NoShowAppointmentAdapter(MemberNoShowAppointmentQuery memberNoShowAppointmentQuery) {
        this.memberNoShowAppointmentQuery = memberNoShowAppointmentQuery;
    }

    @Override
    public List<NoShowAppointmentView> findReportedAgainst(Long memberId) {
        return toViews(memberNoShowAppointmentQuery.findReportedAgainst(memberId));
    }

    @Override
    public List<NoShowAppointmentView> findByIds(Long memberId, Collection<Long> appointmentIds) {
        return toViews(memberNoShowAppointmentQuery.findByIds(memberId, appointmentIds));
    }

    private static List<NoShowAppointmentView> toViews(List<MemberNoShowAppointment> appointments) {
        return appointments.stream()
                .map(appointment -> new NoShowAppointmentView(appointment.appointmentId(),
                        appointment.counterpartId(), appointment.scheduledAt(), appointment.placeName(),
                        appointment.reportedAt()))
                .toList();
    }
}
