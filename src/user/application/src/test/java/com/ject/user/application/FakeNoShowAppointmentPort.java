package com.ject.user.application;

import com.ject.user.application.port.NoShowAppointmentPort;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

class FakeNoShowAppointmentPort implements NoShowAppointmentPort {

    private final List<NoShowAppointmentView> reported = new ArrayList<>();
    private final List<NoShowAppointmentView> others = new ArrayList<>();

    @Override
    public List<NoShowAppointmentView> findReportedAgainst(Long memberId) {
        return List.copyOf(reported);
    }

    @Override
    public List<NoShowAppointmentView> findByIds(Long memberId, Collection<Long> appointmentIds) {
        return others.stream()
                .filter(appointment -> appointmentIds.contains(appointment.appointmentId()))
                .toList();
    }

    /** 상대가 노쇼로 지목한 약속 */
    void addReported(NoShowAppointmentView appointment) {
        reported.add(appointment);
    }

    /** 지목 기록은 없지만 회원이 참여한 약속 */
    void addWithoutReport(NoShowAppointmentView appointment) {
        others.add(appointment);
    }
}
