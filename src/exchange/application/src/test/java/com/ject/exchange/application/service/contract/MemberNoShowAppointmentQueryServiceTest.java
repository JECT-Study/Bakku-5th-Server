package com.ject.exchange.application.service.contract;

import com.ject.exchange.application.contract.MemberNoShowAppointment;
import com.ject.exchange.application.contract.MemberNoShowAppointmentQuery;
import com.ject.exchange.domain.domain.appointment.NoShowAppointment;
import com.ject.exchange.domain.repository.NoShowAppointmentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MemberNoShowAppointmentQueryServiceTest {

    private static final Long MEMBER_ID = 101L;
    private static final Long COUNTERPART_ID = 202L;
    private static final Instant SCHEDULED_AT = Instant.parse("2026-12-01T06:00:00Z");
    private static final Instant REPORTED_AT = Instant.parse("2026-12-01T09:00:00Z");

    private FakeNoShowAppointmentRepository noShowAppointmentRepository;
    private MemberNoShowAppointmentQuery query;

    @BeforeEach
    void setUp() {
        noShowAppointmentRepository = new FakeNoShowAppointmentRepository();
        query = new MemberNoShowAppointmentQueryService(noShowAppointmentRepository);
    }

    @Test
    @DisplayName("노쇼로 지목된 약속을 약속 일시 · 장소 · 상대와 함께 준다")
    void findReportedAgainst() {
        // given
        noShowAppointmentRepository.reported.add(new NoShowAppointment(412L, COUNTERPART_ID, SCHEDULED_AT,
                "홍대입구역 9번 출구", REPORTED_AT));

        // when
        List<MemberNoShowAppointment> appointments = query.findReportedAgainst(MEMBER_ID);

        // then
        assertEquals(List.of(new MemberNoShowAppointment(412L, COUNTERPART_ID, SCHEDULED_AT, "홍대입구역 9번 출구",
                REPORTED_AT)), appointments);
    }

    @Test
    @DisplayName("주어진 약속 id로도 찾을 수 있다")
    void findByIds() {
        // given
        noShowAppointmentRepository.byIds.add(new NoShowAppointment(500L, COUNTERPART_ID, null, "서울역 3번 출구", null));

        // when
        List<MemberNoShowAppointment> appointments = query.findByIds(MEMBER_ID, List.of(500L));

        // then
        assertEquals(1, appointments.size());
        assertEquals(500L, appointments.getFirst().appointmentId());
        assertEquals("서울역 3번 출구", appointments.getFirst().placeName());
    }

    @Test
    @DisplayName("지목된 약속이 없으면 빈 목록이다")
    void empty() {
        // given · when · then
        assertTrue(query.findReportedAgainst(MEMBER_ID).isEmpty());
        assertTrue(query.findByIds(MEMBER_ID, List.of()).isEmpty());
    }

    private static final class FakeNoShowAppointmentRepository implements NoShowAppointmentRepository {

        private final List<NoShowAppointment> reported = new ArrayList<>();
        private final List<NoShowAppointment> byIds = new ArrayList<>();

        @Override
        public List<NoShowAppointment> findReportedAgainst(Long memberId) {
            return List.copyOf(reported);
        }

        @Override
        public List<NoShowAppointment> findByIds(Long memberId, Collection<Long> appointmentIds) {
            return byIds.stream()
                    .filter(appointment -> appointmentIds.contains(appointment.appointmentId()))
                    .toList();
        }
    }
}
