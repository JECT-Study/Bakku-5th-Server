package com.ject.chat.application.service;

import com.ject.chat.application.dto.ChatMemberInfo;
import com.ject.chat.application.dto.ChatMemberRestriction;
import com.ject.chat.application.dto.ChatMessageType;
import com.ject.chat.application.dto.ChatPostInfo;
import com.ject.chat.application.dto.ChatPostStatus;
import com.ject.chat.application.dto.ChatRoomCursor;
import com.ject.chat.application.dto.ChatRoomDirection;
import com.ject.chat.application.dto.ChatRoomListPage;
import com.ject.chat.application.dto.ChatRoomListStatus;
import com.ject.chat.application.dto.query.GetChatRoomsQuery;
import com.ject.chat.application.port.ChatMemberPort;
import com.ject.chat.application.port.ChatPostPort;
import com.ject.chat.application.port.ChatRoomListReader;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("179-chat-room-list")
class GetChatRoomsHandlerTest {

    private static final Long VIEWER_ID = 101L;
    private static final Instant LATEST = Instant.parse("2026-11-29T03:00:00Z");
    private static final Instant OLDER = Instant.parse("2026-11-29T02:00:00Z");

    private final FakeChatRoomListReader reader = new FakeChatRoomListReader();
    private final FakeChatMemberPort memberPort = new FakeChatMemberPort();
    private final FakeChatPostPort postPort = new FakeChatPostPort();
    private GetChatRoomsHandler handler;

    @BeforeEach
    void setUp() {
        handler = new GetChatRoomsHandler(reader, memberPort, postPort, new ChatRoomPreviewMapper());
        memberPort.blockRelatedMemberIds = List.of(999L);
        memberPort.members.put(201L, new ChatMemberInfo(201L, "첫 상대", 0, false));
        memberPort.members.put(202L, new ChatMemberInfo(202L, "둘째 상대", 0, false));
        postPort.posts.put(301L, new ChatPostInfo(301L, VIEWER_ID, ChatPostStatus.RESERVED,
                "첫 게시글", "post/301.jpg"));
        postPort.posts.put(302L, new ChatPostInfo(302L, 202L, ChatPostStatus.COMPLETED,
                "둘째 게시글", null));
    }

    @Test
    @Tag("AC:179-chat-room-list:AC-1")
    @Tag("AC:179-chat-room-list:AC-4")
    @Tag("AC:179-chat-room-list:AC-7")
    @Tag("AC:179-chat-room-list:AC-9")
    @Tag("AC:179-chat-room-list:AC-12")
    @DisplayName("전체 목록은 차단 제외 조건과 배치 조회로 행을 조립하고 전체 안 읽은 수를 반환한다")
    void handle_unfilteredList_composesRowsWithBatchPortsAndTotalUnreadCount() {
        reader.pages.add(List.of(
                row(1L, 11L, 301L, 201L, false, false, 501L, LATEST, "최근 메시지", 3, true),
                row(2L, 12L, 302L, 202L, true, true, 500L, OLDER, "완료 방", 4, false)));
        reader.totalUnreadCount = 107;

        ChatRoomListPage result = handler.handle(new GetChatRoomsQuery(VIEWER_ID, null, null, null, 20));

        assertEquals(List.of(1L, 2L), result.content().stream().map(item -> item.chatRoomId()).toList());
        assertEquals("첫 상대", result.content().get(0).counterpart().nickname());
        assertTrue(result.content().get(1).counterpart().left());
        assertEquals(ChatRoomListStatus.RESERVED, result.content().get(0).badge());
        assertEquals(ChatRoomListStatus.COMPLETED, result.content().get(1).badge());
        assertEquals(107, result.totalUnreadCount());
        assertFalse(result.hasNext());
        assertNull(result.nextCursor());
        assertEquals(List.of(999L), reader.conditions.get(0).excludedCounterpartIds());
        assertEquals(List.of(999L), reader.sumExcludedCounterpartIds);
        assertEquals(1, memberPort.blockBatchCalls);
        assertEquals(1, memberPort.summaryBatchCalls);
        assertEquals(1, postPort.batchCalls);
    }

    @Test
    @Tag("AC:179-chat-room-list:AC-2")
    @Tag("AC:179-chat-room-list:AC-3")
    @Tag("AC:179-chat-room-list:AC-12")
    @DisplayName("상태 필터 결과가 부족하면 마지막 후보 커서로 다음 묶음을 읽고 방향 조건을 유지한다")
    void handle_statusFilter_readsNextCandidateChunkWithoutPerRoomCalls() {
        reader.pages.add(List.of(
                row(1L, 11L, 301L, 201L, false, false, 501L, LATEST, "예약", 1, true),
                row(2L, 12L, 302L, 202L, false, true, 500L, OLDER, "완료", 2, true)));
        reader.pages.add(List.of());

        ChatRoomListPage result = handler.handle(new GetChatRoomsQuery(
                VIEWER_ID, ChatRoomListStatus.COMPLETED, ChatRoomDirection.SENT, null, 1));

        assertEquals(List.of(2L), result.content().stream().map(item -> item.chatRoomId()).toList());
        assertEquals(2, reader.conditions.size());
        assertEquals(ChatRoomDirection.SENT, reader.conditions.get(0).direction());
        assertEquals(ChatRoomDirection.SENT, reader.conditions.get(1).direction());
        assertEquals(new ChatRoomCursor(OLDER, 500L), reader.cursors.get(1));
        assertEquals(1, postPort.batchCalls);
        assertEquals(1, memberPort.summaryBatchCalls);
    }

    @Test
    @Tag("AC:179-chat-room-list:AC-4")
    @DisplayName("필수 게시글 또는 회원 요약이 누락되면 빈 행으로 숨기지 않는다")
    void handle_missingRequiredCompositionData_failsExplicitly() {
        reader.pages.add(List.of(row(1L, 11L, 404L, 201L, false, false,
                501L, LATEST, "메시지", 0, true)));

        assertThrows(IllegalStateException.class,
                () -> handler.handle(new GetChatRoomsQuery(VIEWER_ID, null, null, null, 20)));
    }

    private static ChatRoomListReader.Row row(
            Long roomId,
            Long exchangeId,
            Long postId,
            Long counterpartId,
            boolean counterpartLeft,
            boolean viewerIsRequester,
            Long messageId,
            Instant sentAt,
            String text,
            int unreadCount,
            boolean notificationEnabled
    ) {
        return new ChatRoomListReader.Row(roomId, exchangeId, postId, counterpartId, counterpartLeft,
                viewerIsRequester, messageId, sentAt, counterpartId, ChatMessageType.TEXT, text,
                null, null, null, unreadCount, notificationEnabled);
    }

    private static class FakeChatRoomListReader implements ChatRoomListReader {
        final List<List<Row>> pages = new ArrayList<>();
        final List<Condition> conditions = new ArrayList<>();
        final List<ChatRoomCursor> cursors = new ArrayList<>();
        int totalUnreadCount;
        List<Long> sumExcludedCounterpartIds = List.of();

        @Override
        public List<Row> findPage(Condition condition, ChatRoomCursor cursor, int limit) {
            conditions.add(condition);
            cursors.add(cursor);
            return pages.isEmpty() ? List.of() : pages.remove(0);
        }

        @Override
        public int sumUnreadCount(Long viewerId, List<Long> excludedCounterpartIds) {
            sumExcludedCounterpartIds = List.copyOf(excludedCounterpartIds);
            return totalUnreadCount;
        }

        @Override
        public Optional<Row> findByChatRoomId(Long viewerId, Long chatRoomId,
                                               List<Long> excludedCounterpartIds) {
            return Optional.empty();
        }
    }

    private static class FakeChatMemberPort implements ChatMemberPort {
        final Map<Long, ChatMemberInfo> members = new LinkedHashMap<>();
        List<Long> blockRelatedMemberIds = List.of();
        int blockBatchCalls;
        int summaryBatchCalls;

        @Override public ChatMemberInfo getSummary(Long memberId) { return members.get(memberId); }
        @Override public List<ChatMemberInfo> getSummaries(Collection<Long> memberIds) {
            summaryBatchCalls++;
            return memberIds.stream().map(members::get).filter(java.util.Objects::nonNull).toList();
        }
        @Override public boolean isBlocked(Long memberId, Long counterpartId) { return false; }
        @Override public List<Long> getBlockRelatedMemberIds(Long memberId) {
            blockBatchCalls++;
            return blockRelatedMemberIds;
        }
        @Override public ChatMemberRestriction getRestriction(Long memberId) {
            return new ChatMemberRestriction(false);
        }
        @Override public com.ject.chat.application.dto.ChatMemberUsageStatus getUsageStatus(Long memberId) {
            return new com.ject.chat.application.dto.ChatMemberUsageStatus(
                    new com.ject.chat.application.dto.ChatNoShowSummary(0, 0), 0, null);
        }
    }

    private static class FakeChatPostPort implements ChatPostPort {
        final Map<Long, ChatPostInfo> posts = new LinkedHashMap<>();
        int batchCalls;

        @Override public List<ChatPostInfo> findAllByIds(Collection<Long> postIds) {
            batchCalls++;
            return postIds.stream().map(posts::get).filter(java.util.Objects::nonNull).toList();
        }
    }
}
