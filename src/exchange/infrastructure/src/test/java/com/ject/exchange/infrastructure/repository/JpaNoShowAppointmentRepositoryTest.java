package com.ject.exchange.infrastructure.repository;

import com.ject.exchange.domain.domain.appointment.NoShowAppointment;
import com.ject.exchange.infrastructure.ExchangePostgresTest;
import com.ject.exchange.infrastructure.jpa.AppointmentEntityRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JpaNoShowAppointmentRepositoryTest extends ExchangePostgresTest {

    private static final Long ACCUSED_ID = 101L;
    private static final Long REPORTER_ID = 202L;
    private static final Instant NOW = Instant.parse("2026-12-03T03:00:00Z");

    @Autowired
    private AppointmentEntityRepository appointmentEntityRepository;

    @Autowired
    private EntityManager entityManager;

    private JpaNoShowAppointmentRepository repository;
    private Long exchangeId;

    @BeforeEach
    void setUp() {
        repository = new JpaNoShowAppointmentRepository(appointmentEntityRepository);
        exchangeId = insertExchange();
    }

    @Test
    @DisplayName("상대가 노쇼로 답한 약속만 약속 일시 · 장소 · 지목한 상대와 함께 준다")
    void findReportedAgainst() {
        // given
        Long noShow = insertAppointment(NOW.minusSeconds(86400), "홍대입구역 9번 출구");
        insertConfirmation(noShow, REPORTER_ID, "NOT_MET", "NO_SHOW");
        Long otherReason = insertAppointment(NOW.minusSeconds(3600), "서울역 3번 출구");
        insertConfirmation(otherReason, REPORTER_ID, "NOT_MET", "ITEM_MISMATCH");
        Long myOwnAnswer = insertAppointment(NOW, "강남역 2번 출구");
        insertConfirmation(myOwnAnswer, ACCUSED_ID, "NOT_MET", "NO_SHOW");
        flush();

        // when
        List<NoShowAppointment> reported = repository.findReportedAgainst(ACCUSED_ID);

        // then
        assertEquals(1, reported.size());
        assertEquals(noShow, reported.getFirst().appointmentId());
        assertEquals(REPORTER_ID, reported.getFirst().counterpartId());
        assertEquals(NOW.minusSeconds(86400), reported.getFirst().scheduledAt());
        assertEquals("홍대입구역 9번 출구", reported.getFirst().placeName());
        assertEquals(NOW, reported.getFirst().reportedAt());
    }

    @Test
    @DisplayName("약속이 늦은 순으로 준다")
    void findReportedAgainst_order() {
        // given
        Long older = insertAppointment(NOW.minusSeconds(172800), "홍대입구역 9번 출구");
        Long newer = insertAppointment(NOW.minusSeconds(3600), "서울역 3번 출구");
        insertConfirmation(older, REPORTER_ID, "NOT_MET", "NO_SHOW");
        insertConfirmation(newer, REPORTER_ID, "NOT_MET", "NO_SHOW");
        flush();

        // when
        List<NoShowAppointment> reported = repository.findReportedAgainst(ACCUSED_ID);

        // then
        assertEquals(List.of(newer, older), reported.stream().map(NoShowAppointment::appointmentId).toList());
    }

    @Test
    @DisplayName("약속 id로 찾으면 상대를 반대쪽 참여자로 주고, 지목 시각은 비워 준다")
    void findByIds() {
        // given
        Long appointmentId = insertAppointment(NOW.minusSeconds(3600), "서울역 3번 출구");
        Long otherMembersAppointment = insertAppointmentOf(303L, 404L);
        flush();

        // when
        List<NoShowAppointment> found = repository.findByIds(ACCUSED_ID,
                List.of(appointmentId, otherMembersAppointment));

        // then
        assertEquals(1, found.size());
        assertEquals(appointmentId, found.getFirst().appointmentId());
        assertEquals(REPORTER_ID, found.getFirst().counterpartId());
        assertNull(found.getFirst().reportedAt());
    }

    @Test
    @DisplayName("지목된 약속이 없거나 id가 비면 빈 목록이다")
    void empty() {
        // given · when · then
        assertTrue(repository.findReportedAgainst(ACCUSED_ID).isEmpty());
        assertTrue(repository.findByIds(ACCUSED_ID, List.of()).isEmpty());
        assertTrue(repository.findReportedAgainst(null).isEmpty());
    }

    private Long insertExchange() {
        return ((Number) entityManager.createNativeQuery("""
                        INSERT INTO exchange (post_id, request_user_id, owner_id, offer_type, status,
                                              created_at, updated_at)
                        VALUES (1, :requestUserId, :ownerId, 'POST', 'ACTIVE', :now, :now)
                        RETURNING id
                        """)
                .setParameter("requestUserId", ACCUSED_ID)
                .setParameter("ownerId", REPORTER_ID)
                .setParameter("now", NOW)
                .getSingleResult()).longValue();
    }

    private Long insertAppointment(Instant scheduledAt, String placeName) {
        return insertAppointment(ACCUSED_ID, REPORTER_ID, scheduledAt, placeName);
    }

    private Long insertAppointmentOf(Long proposerId, Long receiverId) {
        return insertAppointment(proposerId, receiverId, NOW, "건대입구역 1번 출구");
    }

    private Long insertAppointment(Long proposerId, Long receiverId, Instant scheduledAt, String placeName) {
        return ((Number) entityManager.createNativeQuery("""
                        INSERT INTO exchange_appointment (exchange_id, proposer_user_id, receiver_user_id, status,
                                                          time_type, scheduled_at, place_name, place_lat, place_lng,
                                                          expires_at, created_at, updated_at)
                        VALUES (:exchangeId, :proposerId, :receiverId, 'NOT_MET', 'SCHEDULED', :scheduledAt,
                                :placeName, 37.5571, 126.9245, :now, :now, :now)
                        RETURNING id
                        """)
                .setParameter("exchangeId", exchangeId)
                .setParameter("proposerId", proposerId)
                .setParameter("receiverId", receiverId)
                .setParameter("scheduledAt", scheduledAt)
                .setParameter("placeName", placeName)
                .setParameter("now", NOW)
                .getSingleResult()).longValue();
    }

    private void insertConfirmation(Long appointmentId, Long userId, String answer, String notMetReason) {
        entityManager.createNativeQuery("""
                        INSERT INTO exchange_appointment_confirmation (appointment_id, user_id, answer,
                                                                       not_met_reason, answered_at,
                                                                       created_at, updated_at)
                        VALUES (:appointmentId, :userId, :answer, :notMetReason, :now, :now, :now)
                        """)
                .setParameter("appointmentId", appointmentId)
                .setParameter("userId", userId)
                .setParameter("answer", answer)
                .setParameter("notMetReason", notMetReason)
                .setParameter("now", NOW)
                .executeUpdate();
    }

    private void flush() {
        entityManager.flush();
        entityManager.clear();
    }
}
