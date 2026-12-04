package com.ject.chat.application.service;

import com.ject.chat.application.dto.*;
import com.ject.chat.application.dto.query.GetChatReadDeliveryQuery;
import com.ject.chat.application.port.ChatMemberPort;
import com.ject.chat.application.port.ChatPostPort;
import com.ject.chat.application.port.ChatRoomListReader;
import com.ject.chat.domain.domain.chatroom.ChatParticipant;
import com.ject.chat.domain.domain.chatroom.ChatParticipantRole;
import com.ject.chat.domain.domain.chatroom.ChatRoom;
import com.ject.chat.domain.exception.ChatErrorCode;
import com.ject.chat.domain.exception.ChatException;
import com.ject.chat.domain.repository.ChatRoomRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@Tag("202-chat-read-realtime-sync")
class GetChatReadDeliveryHandlerTest {

    private static final Long ROOM_ID = 5L;
    private static final Long READER_ID = 101L;
    private static final Long COUNTERPART_ID = 202L;
    private static final Instant NOW = Instant.parse("2026-11-29T06:00:00Z");

    private final FakeRoomRepository roomRepository = new FakeRoomRepository();
    private final FakeListReader listReader = new FakeListReader();
    private final FakeMemberPort memberPort = new FakeMemberPort();
    private final FakePostPort postPort = new FakePostPort();
    private GetChatReadDeliveryHandler handler;

    @BeforeEach
    void setUp() {
        roomRepository.room = room(null);
        listReader.row = row();
        listReader.totalUnreadCount = 7;
        handler = new GetChatReadDeliveryHandler(roomRepository, listReader, memberPort, postPort,
                new ChatRoomPreviewMapper());
    }

    @Test
    @Tag("AC:202-chat-read-realtime-sync:AC-3")
    @Tag("AC:202-chat-read-realtime-sync:AC-4")
    @Tag("AC:202-chat-read-realtime-sync:AC-5")
    @DisplayName("현재 참여자와 읽은 회원의 최신 방 요약·전체 안 읽은 수를 전달 스냅샷으로 조립한다")
    void handle_composesRecipientsRoomSummaryAndTotalUnreadCount() {
        ChatReadDeliveryResult result = handler.handle(new GetChatReadDeliveryQuery(ROOM_ID, READER_ID));

        assertEquals(List.of(READER_ID, COUNTERPART_ID), result.recipientMemberIds());
        assertEquals(ROOM_ID, result.roomSummary().chatRoomId());
        assertEquals("상대", result.roomSummary().counterpart().nickname());
        assertEquals(3, result.roomSummary().unreadCount());
        assertEquals(7, result.totalUnreadCount());
        assertEquals(List.of(999L), listReader.exactExcludedIds);
        assertEquals(List.of(999L), listReader.sumExcludedIds);
        assertEquals(READER_ID, listReader.exactViewerId);
        assertEquals(ROOM_ID, listReader.exactRoomId);
    }

    @Test
    @Tag("AC:202-chat-read-realtime-sync:AC-7")
    @DisplayName("없는 방과 퇴장한 읽은 회원은 기존 도메인 오류를 유지한다")
    void handle_missingRoomOrLeftReader_throwsExpectedDomainError() {
        roomRepository.room = null;
        assertChatError(ChatErrorCode.CHAT_ROOM_NOT_FOUND);

        roomRepository.room = room(NOW);
        assertChatError(ChatErrorCode.NOT_CHAT_PARTICIPANT);
    }

    @Test
    @Tag("AC:202-chat-read-realtime-sync:AC-8")
    @DisplayName("이벤트 조립에 필요한 최신 목록 행이 없으면 명시적으로 실패한다")
    void handle_missingExactRoomRow_failsExplicitly() {
        listReader.row = null;

        assertThrows(IllegalStateException.class,
                () -> handler.handle(new GetChatReadDeliveryQuery(ROOM_ID, READER_ID)));
    }

    @Test
    @Tag("AC:202-chat-read-realtime-sync:AC-8")
    @DisplayName("이벤트 조립에 필요한 게시글 또는 회원 요약이 없으면 명시적으로 실패한다")
    void handle_missingPostOrMemberSummary_failsExplicitly() {
        postPort.post = null;
        assertThrows(IllegalStateException.class,
                () -> handler.handle(new GetChatReadDeliveryQuery(ROOM_ID, READER_ID)));

        postPort.post = new ChatPostInfo(10L, READER_ID, ChatPostStatus.RESERVED,
                "게시글", "post/10.jpg");
        memberPort.summary = null;
        assertThrows(IllegalStateException.class,
                () -> handler.handle(new GetChatReadDeliveryQuery(ROOM_ID, READER_ID)));
    }

    private void assertChatError(ChatErrorCode expected) {
        ChatException exception = assertThrows(ChatException.class,
                () -> handler.handle(new GetChatReadDeliveryQuery(ROOM_ID, READER_ID)));
        assertEquals(expected, exception.getErrorCode());
    }

    private static ChatRoom room(Instant readerLeftAt) {
        return ChatRoom.of(ROOM_ID, 1L, 10L, READER_ID, List.of(
                ChatParticipant.of(11L, ROOM_ID, READER_ID, ChatParticipantRole.REQUESTER,
                        readerLeftAt, true, 121L, NOW, NOW),
                ChatParticipant.of(12L, ROOM_ID, COUNTERPART_ID, ChatParticipantRole.OWNER,
                        null, true, null, NOW, NOW)), NOW, NOW);
    }

    private static ChatRoomListReader.Row row() {
        return new ChatRoomListReader.Row(ROOM_ID, 1L, 10L, COUNTERPART_ID, false, true,
                121L, NOW, COUNTERPART_ID, ChatMessageType.TEXT, "최근 메시지",
                null, null, null, 3, true);
    }

    private static final class FakeRoomRepository implements ChatRoomRepository {
        ChatRoom room;
        @Override public ChatRoom save(ChatRoom chatRoom) { return chatRoom; }
        @Override public Optional<ChatRoom> findById(Long id) { return Optional.ofNullable(room); }
        @Override public Optional<ChatRoom> findByIdForUpdate(Long id) { return Optional.ofNullable(room); }
        @Override public Optional<ChatRoom> findByPostIdAndRequesterId(Long postId, Long requesterId) { return Optional.empty(); }
        @Override public Optional<Long> findChatRoomIdByExchangeId(Long exchangeId) { return Optional.empty(); }
        @Override public int countActiveRequestsByPostId(Long postId) { return 0; }
        @Override public List<ChatRoom> findAllByPostIdIn(Collection<Long> postIds) { return List.of(); }
    }

    private static final class FakeListReader implements ChatRoomListReader {
        Row row;
        int totalUnreadCount;
        Long exactViewerId;
        Long exactRoomId;
        List<Long> exactExcludedIds;
        List<Long> sumExcludedIds;
        @Override public List<Row> findPage(Condition condition, ChatRoomCursor cursor, int limit) { return List.of(); }
        @Override public int sumUnreadCount(Long viewerId, List<Long> excludedCounterpartIds) {
            sumExcludedIds = List.copyOf(excludedCounterpartIds);
            return totalUnreadCount;
        }
        @Override public Optional<Row> findByChatRoomId(Long viewerId, Long chatRoomId,
                                                        List<Long> excludedCounterpartIds) {
            exactViewerId = viewerId;
            exactRoomId = chatRoomId;
            exactExcludedIds = List.copyOf(excludedCounterpartIds);
            return Optional.ofNullable(row);
        }
    }

    private static final class FakeMemberPort implements ChatMemberPort {
        ChatMemberInfo summary = new ChatMemberInfo(COUNTERPART_ID, "상대", 0, false);
        @Override public ChatMemberInfo getSummary(Long memberId) {
            return summary;
        }
        @Override public List<ChatMemberInfo> getSummaries(Collection<Long> memberIds) {
            return memberIds.stream().map(this::getSummary).toList();
        }
        @Override public boolean isBlocked(Long memberId, Long counterpartId) { return false; }
        @Override public List<Long> getBlockRelatedMemberIds(Long memberId) { return List.of(999L); }
        @Override public ChatMemberRestriction getRestriction(Long memberId) { return new ChatMemberRestriction(false); }
        @Override public com.ject.chat.application.dto.ChatMemberUsageStatus getUsageStatus(Long memberId) {
            return new com.ject.chat.application.dto.ChatMemberUsageStatus(
                    new com.ject.chat.application.dto.ChatNoShowSummary(0, 0), 0, null);
        }
    }

    private static final class FakePostPort implements ChatPostPort {
        ChatPostInfo post = new ChatPostInfo(10L, READER_ID, ChatPostStatus.RESERVED,
                "게시글", "post/10.jpg");
        @Override public List<ChatPostInfo> findAllByIds(Collection<Long> postIds) {
            return post == null ? List.of() : List.of(post);
        }
    }
}
