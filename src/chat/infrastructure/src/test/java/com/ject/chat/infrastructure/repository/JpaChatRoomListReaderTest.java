package com.ject.chat.infrastructure.repository;

import com.ject.chat.application.dto.ChatMessageType;
import com.ject.chat.application.dto.ChatRoomCursor;
import com.ject.chat.application.dto.ChatRoomDirection;
import com.ject.chat.application.port.ChatRoomListReader;
import com.ject.chat.infrastructure.ChatPostgresTest;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Import(JpaChatRoomListReader.class)
@TestPropertySource(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@Tag("179-chat-room-list")
class JpaChatRoomListReaderTest extends ChatPostgresTest {

    private static final Long VIEWER_ID = 101L;
    private static final Instant SAME_TIME = Instant.parse("2026-11-29T03:00:00Z");

    @Autowired private JpaChatRoomListReader reader;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private EntityManagerFactory entityManagerFactory;

    @Test
    @Tag("AC:179-chat-room-list:AC-1")
    @Tag("AC:179-chat-room-list:AC-3")
    @Tag("AC:179-chat-room-list:AC-4")
    @Tag("AC:179-chat-room-list:AC-6")
    @Tag("AC:179-chat-room-list:AC-9")
    @DisplayName("마지막 메시지 시각과 ID로 안정 정렬하고 상대 퇴장·안 읽은 수를 투영한다")
    void findPage_ordersByLastMessageTupleAndProjectsRoomState() {
        Long olderRoom = insertRoom(11L, 301L, 201L);
        insertParticipant(olderRoom, VIEWER_ID, "OWNER", null, false, null);
        insertParticipant(olderRoom, 201L, "REQUESTER", null, true, null);
        Long olderMessage = insertTextMessage(olderRoom, 201L, "먼저 생성", SAME_TIME);

        Long latestRoom = insertRoom(12L, 302L, VIEWER_ID);
        Long readPosition = insertTextMessage(latestRoom, 202L, "읽은 메시지", SAME_TIME.minusSeconds(60));
        insertParticipant(latestRoom, VIEWER_ID, "REQUESTER", null, false, readPosition);
        insertParticipant(latestRoom, 202L, "OWNER", SAME_TIME.plusSeconds(60), true, null);
        insertTextMessage(latestRoom, VIEWER_ID, "내 메시지", SAME_TIME.minusSeconds(30));
        Long latestMessage = insertSystemMessage(latestRoom, "저장된 시스템 문구", SAME_TIME);

        ChatRoomListReader.Condition condition = new ChatRoomListReader.Condition(
                VIEWER_ID, null, null, List.of());
        List<ChatRoomListReader.Row> firstPage = reader.findPage(condition, null, 10);

        assertEquals(List.of(latestRoom, olderRoom), firstPage.stream().map(ChatRoomListReader.Row::chatRoomId).toList());
        ChatRoomListReader.Row latest = firstPage.get(0);
        assertTrue(latest.viewerIsRequester());
        assertTrue(latest.counterpartLeft());
        assertFalse(latest.notificationEnabled());
        assertEquals(1, latest.unreadCount());
        assertEquals(ChatMessageType.SYSTEM, latest.lastMessageType());
        assertEquals("저장된 시스템 문구", latest.lastMessageSystemText());

        List<ChatRoomListReader.Row> nextPage = reader.findPage(condition,
                new ChatRoomCursor(SAME_TIME, latestMessage), 10);
        assertEquals(List.of(olderRoom), nextPage.stream().map(ChatRoomListReader.Row::chatRoomId).toList());
        assertEquals(olderMessage, nextPage.get(0).lastMessageId());
    }

    @Test
    @Tag("AC:179-chat-room-list:AC-7")
    @Tag("AC:179-chat-room-list:AC-8")
    @Tag("183-chatroom-exit-exchange")
    @Tag("AC:183-chatroom-exit-exchange:AC-11")
    @DisplayName("본인 퇴장과 차단 상대 방은 목록과 총 안 읽은 수에서 함께 제외한다")
    void findPageAndSumUnread_excludeViewerLeftAndBlockedRooms() {
        Long visibleRoom = insertRoom(21L, 401L, 211L);
        insertParticipant(visibleRoom, VIEWER_ID, "OWNER", null, true, null);
        insertParticipant(visibleRoom, 211L, "REQUESTER", null, true, null);
        insertTextMessage(visibleRoom, 211L, "보이는 메시지", SAME_TIME);

        Long leftRoom = insertRoom(22L, 402L, 212L);
        insertParticipant(leftRoom, VIEWER_ID, "OWNER", SAME_TIME, true, null);
        insertParticipant(leftRoom, 212L, "REQUESTER", null, true, null);
        insertTextMessage(leftRoom, 212L, "나간 방 메시지", SAME_TIME);

        Long blockedRoom = insertRoom(23L, 403L, 999L);
        insertParticipant(blockedRoom, VIEWER_ID, "OWNER", null, true, null);
        insertParticipant(blockedRoom, 999L, "REQUESTER", null, true, null);
        insertTextMessage(blockedRoom, 999L, "차단 방 메시지", SAME_TIME);

        List<Long> excluded = List.of(999L);
        List<ChatRoomListReader.Row> rows = reader.findPage(
                new ChatRoomListReader.Condition(VIEWER_ID, null, null, excluded), null, 10);

        assertEquals(List.of(visibleRoom), rows.stream().map(ChatRoomListReader.Row::chatRoomId).toList());
        assertEquals(1, reader.sumUnreadCount(VIEWER_ID, excluded));
    }

    @Test
    @Tag("AC:179-chat-room-list:AC-2")
    @Tag("AC:179-chat-room-list:AC-10")
    @Tag("183-chatroom-exit-exchange")
    @Tag("AC:183-chatroom-exit-exchange:AC-11")
    @DisplayName("게시글별 받은 요청 목록은 조회 회원이 OWNER이고 요청자가 남은 방만 반환한다")
    void findPage_postReceivedCondition_excludesRequesterLeft() {
        Long activeRequestRoom = insertRoom(31L, 501L, 221L);
        insertParticipant(activeRequestRoom, VIEWER_ID, "OWNER", null, true, null);
        insertParticipant(activeRequestRoom, 221L, "REQUESTER", null, true, null);
        insertTextMessage(activeRequestRoom, 221L, "활성 요청", SAME_TIME);

        Long leftRequestRoom = insertRoom(32L, 501L, 222L);
        insertParticipant(leftRequestRoom, VIEWER_ID, "OWNER", null, true, null);
        insertParticipant(leftRequestRoom, 222L, "REQUESTER", SAME_TIME, true, null);
        insertTextMessage(leftRequestRoom, 222L, "나간 요청", SAME_TIME);

        List<ChatRoomListReader.Row> rows = reader.findPage(new ChatRoomListReader.Condition(
                VIEWER_ID, ChatRoomDirection.RECEIVED, 501L, List.of()), null, 10);

        assertEquals(List.of(activeRequestRoom), rows.stream().map(ChatRoomListReader.Row::chatRoomId).toList());
    }

    @Test
    @Tag("AC:179-chat-room-list:AC-12")
    @DisplayName("페이지 행 수가 늘어도 목록 조회와 총 안 읽은 수는 각각 단일 SQL이다")
    void listQueries_executeOneStatementRegardlessOfRowCount() {
        for (long index = 0; index < 5; index++) {
            Long counterpartId = 300L + index;
            Long roomId = insertRoom(100L + index, 600L + index, counterpartId);
            insertParticipant(roomId, VIEWER_ID, "OWNER", null, true, null);
            insertParticipant(roomId, counterpartId, "REQUESTER", null, true, null);
            insertTextMessage(roomId, counterpartId, "메시지-" + index, SAME_TIME.plusSeconds(index));
        }

        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();
        reader.findPage(new ChatRoomListReader.Condition(VIEWER_ID, null, null, List.of()), null, 20);
        assertEquals(1, statistics.getPrepareStatementCount());

        statistics.clear();
        reader.sumUnreadCount(VIEWER_ID, List.of());
        assertEquals(1, statistics.getPrepareStatementCount());
    }

    @Test
    @Tag("202-chat-read-realtime-sync")
    @Tag("AC:202-chat-read-realtime-sync:AC-4")
    @Tag("AC:202-chat-read-realtime-sync:AC-8")
    @DisplayName("방 ID 단건 조회는 현재 참여·차단 제외 조건과 최신 읽음 위치를 반영한다")
    void findByChatRoomId_returnsOnlyVisibleCurrentRoomWithLatestUnreadCount() {
        Long visibleRoom = insertRoom(201L, 701L, 211L);
        Long readMessage = insertTextMessage(visibleRoom, 211L, "읽은 메시지", SAME_TIME.minusSeconds(1));
        insertParticipant(visibleRoom, VIEWER_ID, "OWNER", null, true, readMessage);
        insertParticipant(visibleRoom, 211L, "REQUESTER", null, true, null);
        insertTextMessage(visibleRoom, 211L, "안 읽은 메시지", SAME_TIME);

        ChatRoomListReader.Row row = reader.findByChatRoomId(VIEWER_ID, visibleRoom, List.of()).orElseThrow();

        assertEquals(visibleRoom, row.chatRoomId());
        assertEquals(1, row.unreadCount());
        assertTrue(reader.findByChatRoomId(VIEWER_ID, visibleRoom, List.of(211L)).isEmpty());

        jdbcTemplate.update("update chat_participant set left_at = now() where chat_room_id = ? and member_id = ?",
                visibleRoom, VIEWER_ID);
        assertTrue(reader.findByChatRoomId(VIEWER_ID, visibleRoom, List.of()).isEmpty());
    }

    private Long insertRoom(Long exchangeId, Long postId, Long requesterId) {
        return jdbcTemplate.queryForObject("""
                insert into chat_room(exchange_id, post_id, requester_id, created_at, updated_at)
                values (?, ?, ?, now(), now()) returning id
                """, Long.class, exchangeId, postId, requesterId);
    }

    private void insertParticipant(Long roomId, Long memberId, String role, Instant leftAt,
                                   boolean notificationEnabled, Long lastReadMessageId) {
        jdbcTemplate.update("""
                insert into chat_participant(
                    chat_room_id, member_id, role, left_at, notification_enabled, last_read_message_id,
                    created_at, updated_at)
                values (?, ?, ?, ?, ?, ?, now(), now())
                """, roomId, memberId, role, leftAt == null ? null : Timestamp.from(leftAt),
                notificationEnabled, lastReadMessageId);
    }

    private Long insertTextMessage(Long roomId, Long senderId, String text, Instant createdAt) {
        return jdbcTemplate.queryForObject("""
                insert into chat_message(
                    chat_room_id, sender_user_id, type, text_content, external_trade_detected,
                    client_message_id, request_fingerprint, created_at, updated_at)
                values (?, ?, 'TEXT', ?, false, ?, ?, ?, ?) returning id
                """, Long.class, roomId, senderId, text, "client-" + roomId + "-" + text.hashCode(),
                "fingerprint-" + roomId + "-" + text.hashCode(), Timestamp.from(createdAt), Timestamp.from(createdAt));
    }

    private Long insertSystemMessage(Long roomId, String text, Instant createdAt) {
        return jdbcTemplate.queryForObject("""
                insert into chat_message(
                    chat_room_id, type, system_code, system_text, created_at, updated_at)
                values (?, 'SYSTEM', 'ATTACHED_POST_UPDATED', ?, ?, ?) returning id
                """, Long.class, roomId, text, Timestamp.from(createdAt), Timestamp.from(createdAt));
    }
}
