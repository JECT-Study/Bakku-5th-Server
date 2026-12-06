package com.ject.chat.infrastructure.repository;

import com.ject.chat.domain.domain.chatroom.ChatRoom;
import com.ject.chat.infrastructure.ChatPostgresTest;
import com.ject.common.jpa.JpaAuditingConfig;
import jakarta.persistence.EntityManager;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.LongStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

@Tag("exchange-chat-room-links-batch")
@Import({JpaChatRoomRepository.class, JpaAuditingConfig.class})
class JpaChatRoomRepositoryBatchTest extends ChatPostgresTest {

    private static final Long MEMBER_ID = 100L;
    private static final Instant LEFT_AT = Instant.parse("2026-12-05T00:00:00Z");

    @Autowired
    private JpaChatRoomRepository repository;

    @Autowired
    private EntityManager entityManager;

    private Statistics statistics;

    @BeforeEach
    void enableStatistics() {
        statistics = entityManager.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
    }

    @Test
    @Tag("AC:exchange-chat-room-links-batch:AC-4")
    @Tag("AC:exchange-chat-room-links-batch:AC-5")
    @DisplayName("교환 ID 묶음에서 대상 회원 참여자가 있는 방만 한 번에 복원한다")
    void findAllByExchangeIdIn_returnsOnlyRoomsWithTargetParticipant() {
        ChatRoom active = repository.save(ChatRoom.create(1L, 10L, MEMBER_ID, 200L));
        ChatRoom left = repository.save(ChatRoom.create(2L, 20L, MEMBER_ID, 201L));
        repository.save(left.leaveParticipant(MEMBER_ID, LEFT_AT));
        repository.save(ChatRoom.create(3L, 30L, 300L, 202L));
        entityManager.flush();
        entityManager.clear();

        Map<Long, ChatRoom> rooms = repository.findAllByExchangeIdIn(List.of(3L, 2L, 1L, 1L), MEMBER_ID);

        assertEquals(List.of(1L, 2L), rooms.keySet().stream().sorted().toList());
        assertFalse(rooms.get(1L).participantHistoryOf(MEMBER_ID).hasLeft());
        assertEquals(LEFT_AT, rooms.get(2L).participantHistoryOf(MEMBER_ID).getLeftAt());
        assertEquals(active.getId(), rooms.get(1L).getId());
    }

    @Test
    @Tag("AC:exchange-chat-room-links-batch:AC-5")
    @DisplayName("교환 ID 개수와 무관하게 방과 대상 참여자를 두 SQL로 일괄 조회한다")
    void findAllByExchangeIdIn_manyExchangeIds_executesTwoStatements() {
        for (long exchangeId = 1L; exchangeId <= 5L; exchangeId++) {
            repository.save(ChatRoom.create(exchangeId, exchangeId, MEMBER_ID, 200L + exchangeId));
        }
        entityManager.flush();
        entityManager.clear();
        List<Long> exchangeIds = LongStream.rangeClosed(1L, 1_000L).boxed().toList();
        statistics.clear();

        Map<Long, ChatRoom> rooms = repository.findAllByExchangeIdIn(exchangeIds, MEMBER_ID);

        assertEquals(5, rooms.size());
        assertEquals(2L, statistics.getPrepareStatementCount());
    }
}
