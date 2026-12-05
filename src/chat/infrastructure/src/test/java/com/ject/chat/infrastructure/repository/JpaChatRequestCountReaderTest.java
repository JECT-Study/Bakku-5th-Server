package com.ject.chat.infrastructure.repository;

import com.ject.chat.application.port.ChatRequestCountReader;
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
import java.util.stream.Collectors;
import java.util.stream.LongStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

@Tag("253-chat-request-count-batch")
@Import({JpaChatRequestCountReader.class, JpaChatRoomRepository.class, JpaAuditingConfig.class})
class JpaChatRequestCountReaderTest extends ChatPostgresTest {

    private static final Instant LEFT_AT = Instant.parse("2026-12-03T00:00:00Z");

    @Autowired
    private JpaChatRequestCountReader reader;

    @Autowired
    private JpaChatRoomRepository chatRoomRepository;

    @Autowired
    private EntityManager entityManager;

    private Statistics statistics;

    @BeforeEach
    void enableStatistics() {
        statistics = entityManager.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
    }

    @Test
    @Tag("AC:253-chat-request-count-batch:AC-1")
    @Tag("AC:253-chat-request-count-batch:AC-2")
    @Tag("AC:253-chat-request-count-batch:AC-3")
    @DisplayName("게시글별로 요청자가 남아 있는 방만 집계하고 활성 요청이 없는 게시글은 행을 반환하지 않는다")
    void countActiveRequestsByPostIds_countsOnlyCurrentRequesters() {
        chatRoomRepository.save(ChatRoom.create(101L, 10L, 1001L, 9001L));
        chatRoomRepository.save(ChatRoom.create(102L, 10L, 1002L, 9001L));
        ChatRoom requesterLeft = chatRoomRepository.save(ChatRoom.create(103L, 10L, 1003L, 9001L));
        chatRoomRepository.save(requesterLeft.leaveParticipant(1003L, LEFT_AT));
        ChatRoom ownerLeft = chatRoomRepository.save(ChatRoom.create(104L, 20L, 1004L, 9002L));
        chatRoomRepository.save(ownerLeft.leaveParticipant(9002L, LEFT_AT));
        entityManager.flush();
        entityManager.clear();

        List<ChatRequestCountReader.Row> rows = reader.countActiveRequestsByPostIds(List.of(10L, 20L, 30L));

        Map<Long, Long> countByPostId = rows.stream().collect(Collectors.toMap(
                ChatRequestCountReader.Row::postId,
                ChatRequestCountReader.Row::activeRequestCount
        ));
        assertEquals(Map.of(10L, 2L, 20L, 1L), countByPostId);
        assertFalse(countByPostId.containsKey(30L));
    }

    @Test
    @Tag("AC:253-chat-request-count-batch:AC-6")
    @Tag("AC:253-chat-request-count-batch:AC-7")
    @DisplayName("대량 게시글 ID도 단일 statement로 집계한다")
    void countActiveRequestsByPostIds_largeInput_executesOneStatement() {
        chatRoomRepository.save(ChatRoom.create(201L, 10L, 2001L, 9001L));
        chatRoomRepository.save(ChatRoom.create(202L, 500L, 2002L, 9002L));
        entityManager.flush();
        entityManager.clear();
        List<Long> postIds = LongStream.rangeClosed(1, 1_000).boxed().toList();
        statistics.clear();

        List<ChatRequestCountReader.Row> rows = reader.countActiveRequestsByPostIds(postIds);

        Map<Long, Long> countByPostId = rows.stream().collect(Collectors.toMap(
                ChatRequestCountReader.Row::postId,
                ChatRequestCountReader.Row::activeRequestCount
        ));
        assertEquals(Map.of(10L, 1L, 500L, 1L), countByPostId);
        assertEquals(1L, statistics.getPrepareStatementCount());
    }
}
