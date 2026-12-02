package com.ject.chat.application.service;

import com.ject.chat.application.dto.ChatRoomNotificationInfo;
import com.ject.chat.domain.domain.chatroom.ChatParticipant;
import com.ject.chat.domain.domain.chatroom.ChatParticipantRole;
import com.ject.chat.domain.domain.chatroom.ChatRoom;
import com.ject.chat.domain.repository.ChatRoomRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class ExchangeChatRoomNotificationQueryServiceTest {

    private static final String FEATURE = "exchange-appointment-notification";
    private static final Instant NOW = Instant.parse("2026-12-02T00:00:00Z");

    @Test
    @Tag(FEATURE)
    @Tag("AC:exchange-appointment-notification:AC-10")
    @Tag("AC:exchange-appointment-notification:AC-11")
    @DisplayName("교환 ID로 실제 채팅방과 현재 참여자의 방 알림 설정을 조회한다")
    void findNotificationInfoReturnsActiveParticipantSettings() {
        ChatRoom room = ChatRoom.of(5L, 7L, 11L, 101L, List.of(
                ChatParticipant.of(1L, 5L, 101L, ChatParticipantRole.REQUESTER, null,
                        false, null, NOW, NOW),
                ChatParticipant.of(2L, 5L, 202L, ChatParticipantRole.OWNER, null,
                        true, null, NOW, NOW)), NOW, NOW);
        ExchangeChatRoomQueryService service = new ExchangeChatRoomQueryService(new SingleRoomRepository(room));

        ChatRoomNotificationInfo info = service.findNotificationInfoByExchangeId(7L).orElseThrow();

        assertEquals(5L, info.chatRoomId());
        assertEquals(Optional.of(false), info.notificationEnabledFor(101L));
        assertEquals(Optional.of(true), info.notificationEnabledFor(202L));
    }

    @Test
    @Tag(FEATURE)
    @Tag("AC:exchange-appointment-notification:AC-10")
    @DisplayName("나간 참여자는 알림 설정 조회 결과에서 제외한다")
    void findNotificationInfoExcludesLeftParticipant() {
        ChatRoom room = ChatRoom.of(5L, 7L, 11L, 101L, List.of(
                ChatParticipant.of(1L, 5L, 101L, ChatParticipantRole.REQUESTER, NOW,
                        false, null, NOW, NOW),
                ChatParticipant.of(2L, 5L, 202L, ChatParticipantRole.OWNER, null,
                        true, null, NOW, NOW)), NOW, NOW);
        ExchangeChatRoomQueryService service = new ExchangeChatRoomQueryService(new SingleRoomRepository(room));

        ChatRoomNotificationInfo info = service.findNotificationInfoByExchangeId(7L).orElseThrow();

        assertFalse(info.notificationEnabledFor(101L).isPresent());
        assertEquals(Optional.of(true), info.notificationEnabledFor(202L));
    }

    private record SingleRoomRepository(ChatRoom room) implements ChatRoomRepository {
        @Override public ChatRoom save(ChatRoom chatRoom) { return chatRoom; }
        @Override public Optional<ChatRoom> findById(Long id) { return room.getId().equals(id) ? Optional.of(room) : Optional.empty(); }
        @Override public Optional<ChatRoom> findByIdForUpdate(Long id) { return findById(id); }
        @Override public Optional<ChatRoom> findByPostIdAndRequesterId(Long postId, Long requesterId) { return Optional.empty(); }
        @Override public Optional<Long> findChatRoomIdByExchangeId(Long exchangeId) { return room.getExchangeId().equals(exchangeId) ? Optional.of(room.getId()) : Optional.empty(); }
        @Override public int countActiveRequestsByPostId(Long postId) { return 0; }
        @Override public List<ChatRoom> findAllByPostIdIn(Collection<Long> postIds) { return List.of(); }
    }
}
