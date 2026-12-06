package com.ject.chat.application.service;

import com.ject.chat.application.dto.ChatMemberInfo;
import com.ject.chat.application.dto.ChatMemberRestriction;
import com.ject.chat.application.dto.ChatMessageType;
import com.ject.chat.application.dto.ChatPostInfo;
import com.ject.chat.application.dto.ChatPostStatus;
import com.ject.chat.application.dto.ChatRoomCursor;
import com.ject.chat.application.dto.ChatRoomDirection;
import com.ject.chat.application.dto.ChatRoomPage;
import com.ject.chat.application.dto.query.GetPostChatRoomsQuery;
import com.ject.chat.application.port.ChatMemberPort;
import com.ject.chat.application.port.ChatPostPort;
import com.ject.chat.application.port.ChatRoomListReader;
import com.ject.chat.domain.exception.ChatErrorCode;
import com.ject.chat.domain.exception.ChatException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@Tag("179-chat-room-list")
class GetPostChatRoomsHandlerTest {

    private static final Long VIEWER_ID = 101L;
    private static final Long POST_ID = 301L;

    private final RecordingReader reader = new RecordingReader();
    private final FixedMemberPort memberPort = new FixedMemberPort();
    private final FixedPostPort postPort = new FixedPostPort();
    private GetPostChatRoomsHandler handler;

    @BeforeEach
    void setUp() {
        handler = new GetPostChatRoomsHandler(reader, memberPort, postPort, new ChatRoomPreviewMapper());
    }

    @Test
    @Tag("AC:179-chat-room-list:AC-10")
    @DisplayName("게시글 작성자는 게시글별 받은 요청 조건으로 목록을 조회한다")
    void handle_author_readsReceivedRoomsForPost() {
        reader.rows = List.of(new ChatRoomListReader.Row(1L, 11L, POST_ID, 201L,
                false, false, 501L, Instant.parse("2026-11-29T03:00:00Z"), 201L,
                ChatMessageType.TEXT, "요청 메시지", null, null, null, 2, true));

        ChatRoomPage result = handler.handle(new GetPostChatRoomsQuery(VIEWER_ID, POST_ID, null, 20));

        assertEquals(List.of(1L), result.content().stream().map(item -> item.chatRoomId()).toList());
        assertEquals(POST_ID, reader.condition.postId());
        assertEquals(ChatRoomDirection.RECEIVED, reader.condition.direction());
        assertEquals(List.of(999L), reader.condition.excludedCounterpartIds());
    }

    @Test
    @Tag("AC:179-chat-room-list:AC-10")
    @DisplayName("없는 게시글과 다른 회원의 게시글은 각각 명시적 오류다")
    void handle_missingOrForeignPost_throwsExpectedError() {
        postPort.posts = List.of();
        assertChatError(ChatErrorCode.POST_NOT_FOUND);

        postPort.posts = List.of(new ChatPostInfo(POST_ID, 777L, ChatPostStatus.AVAILABLE,
                "타인 게시글", null));
        assertChatError(ChatErrorCode.NOT_POST_AUTHOR);
    }

    private void assertChatError(ChatErrorCode expected) {
        ChatException exception = assertThrows(ChatException.class,
                () -> handler.handle(new GetPostChatRoomsQuery(VIEWER_ID, POST_ID, null, 20)));
        assertEquals(expected, exception.getErrorCode());
    }

    private static class RecordingReader implements ChatRoomListReader {
        List<Row> rows = List.of();
        Condition condition;
        @Override public List<Row> findPage(Condition condition, ChatRoomCursor cursor, int limit) {
            this.condition = condition;
            return rows;
        }
        @Override public int sumUnreadCount(Long viewerId, List<Long> excludedCounterpartIds) { return 0; }
        @Override public Optional<Row> findByChatRoomId(Long viewerId, Long chatRoomId,
                                                        List<Long> excludedCounterpartIds) {
            return Optional.empty();
        }
    }

    private static class FixedMemberPort implements ChatMemberPort {
        @Override public ChatMemberInfo getSummary(Long memberId) {
            return new ChatMemberInfo(memberId, "요청자", 0, false);
        }
        @Override public List<ChatMemberInfo> getSummaries(Collection<Long> memberIds) {
            return memberIds.stream().map(this::getSummary).toList();
        }
        @Override public boolean isBlocked(Long memberId, Long counterpartId) { return false; }
        @Override public List<Long> getBlockRelatedMemberIds(Long memberId) { return List.of(999L); }
        @Override public ChatMemberRestriction getRestriction(Long memberId) {
            return new ChatMemberRestriction(false);
        }
        @Override public com.ject.chat.application.dto.ChatMemberUsageStatus getUsageStatus(Long memberId) {
            return new com.ject.chat.application.dto.ChatMemberUsageStatus(
                    new com.ject.chat.application.dto.ChatNoShowSummary(0, 0), 0, null);
        }
    }

    private static class FixedPostPort implements ChatPostPort {
        List<ChatPostInfo> posts = List.of(new ChatPostInfo(POST_ID, VIEWER_ID,
                ChatPostStatus.AVAILABLE, "내 게시글", null));
        @Override public List<ChatPostInfo> findAllByIds(Collection<Long> postIds) { return posts; }
    }
}
