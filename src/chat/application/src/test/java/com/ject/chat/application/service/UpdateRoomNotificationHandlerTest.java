package com.ject.chat.application.service;

import com.ject.chat.application.dto.command.UpdateRoomNotificationCommand;
import com.ject.chat.application.event.ChatRoomNotificationChanged;
import com.ject.chat.domain.domain.chatroom.ChatParticipant;
import com.ject.chat.domain.domain.chatroom.ChatParticipantRole;
import com.ject.chat.domain.domain.chatroom.ChatRoom;
import com.ject.chat.domain.exception.ChatErrorCode;
import com.ject.chat.domain.exception.ChatException;
import com.ject.chat.domain.repository.ChatRoomRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Tag;
import org.springframework.context.ApplicationEventPublisher;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
class UpdateRoomNotificationHandlerTest {

    private static final Long ROOM_ID = 5L;
    private static final Long MEMBER_ID = 101L;
    private static final Long COUNTERPART_ID = 202L;
    private static final Instant NOW = Instant.parse("2026-11-29T08:00:00Z");

    private final FakeChatRoomRepository repository = new FakeChatRoomRepository();
    private final RecordingEventPublisher eventPublisher = new RecordingEventPublisher();
    private UpdateRoomNotificationHandler handler;

    @BeforeEach
    void setUp() {
        repository.room = room(null, true);
        handler = new UpdateRoomNotificationHandler(repository, eventPublisher);
    }

    @Test
    @Tag("AC:210-chat-room-state-realtime-sync:AC-5")
    @DisplayName("현재 참여자의 알림만 끄고 방 ID를 반환한다")
    void update_disable_savesOnlyMemberSettingAndReturnsRoomId() {
        Long result = handler.handle(command(MEMBER_ID, false));

        assertEquals(ROOM_ID, result);
        assertEquals(1, repository.lockFindCount);
        assertEquals(1, repository.saveCount);
        assertFalse(repository.room.currentParticipantOf(MEMBER_ID).isNotificationEnabled());
        assertFalse(repository.room.currentParticipantOf(COUNTERPART_ID).isNotificationEnabled());
        assertEquals(117L, repository.room.currentParticipantOf(MEMBER_ID).getLastReadMessageId());
        assertEquals(90L, repository.room.currentParticipantOf(COUNTERPART_ID).getLastReadMessageId());
        assertEquals(List.of(new ChatRoomNotificationChanged(ROOM_ID, MEMBER_ID)), eventPublisher.events);
    }

    @Test
    @DisplayName("꺼진 방 알림을 다시 켜 저장한다")
    void update_enable_savesEnabledSetting() {
        repository.room = room(null, false);

        Long result = handler.handle(command(MEMBER_ID, true));

        assertEquals(ROOM_ID, result);
        assertEquals(true, repository.room.currentParticipantOf(MEMBER_ID).isNotificationEnabled());
        assertEquals(1, repository.saveCount);
        assertEquals(List.of(new ChatRoomNotificationChanged(ROOM_ID, MEMBER_ID)), eventPublisher.events);
    }

    @Test
    @Tag("AC:210-chat-room-state-realtime-sync:AC-5")
    @DisplayName("현재 값과 같은 요청은 성공하고 저장을 생략한다")
    void update_sameValue_succeedsWithoutSave() {
        Long result = handler.handle(command(MEMBER_ID, true));

        assertEquals(ROOM_ID, result);
        assertEquals(1, repository.lockFindCount);
        assertEquals(0, repository.saveCount);
        assertEquals(List.of(), eventPublisher.events);
    }

    @Test
    @DisplayName("없는 방은 CHAT_001이고 저장하지 않는다")
    void update_missingRoom_throwsChat001() {
        repository.room = null;

        ChatException exception = assertThrows(ChatException.class,
                () -> handler.handle(command(MEMBER_ID, false)));

        assertEquals(ChatErrorCode.CHAT_ROOM_NOT_FOUND, exception.getErrorCode());
        assertEquals(0, repository.saveCount);
        assertEquals(List.of(), eventPublisher.events);
    }

    @Test
    @DisplayName("비참여자와 이미 나간 회원은 CHAT_002이고 저장하지 않는다")
    void update_nonParticipantOrLeft_throwsChat002() {
        ChatException nonParticipant = assertThrows(ChatException.class,
                () -> handler.handle(command(999L, false)));
        assertEquals(ChatErrorCode.NOT_CHAT_PARTICIPANT, nonParticipant.getErrorCode());

        repository.room = room(NOW, true);
        ChatException left = assertThrows(ChatException.class,
                () -> handler.handle(command(MEMBER_ID, false)));
        assertEquals(ChatErrorCode.NOT_CHAT_PARTICIPANT, left.getErrorCode());
        assertEquals(0, repository.saveCount);
        assertEquals(List.of(), eventPublisher.events);
    }

    private static UpdateRoomNotificationCommand command(Long memberId, boolean enabled) {
        return new UpdateRoomNotificationCommand(ROOM_ID, memberId, enabled);
    }

    private static ChatRoom room(Instant memberLeftAt, boolean memberNotificationEnabled) {
        return ChatRoom.of(ROOM_ID, 1L, 10L, MEMBER_ID, List.of(
                ChatParticipant.of(11L, ROOM_ID, MEMBER_ID, ChatParticipantRole.REQUESTER, memberLeftAt,
                        memberNotificationEnabled, 117L, NOW, NOW),
                ChatParticipant.of(12L, ROOM_ID, COUNTERPART_ID, ChatParticipantRole.OWNER, null,
                        false, 90L, NOW, NOW)), NOW, NOW);
    }

    private static class FakeChatRoomRepository implements ChatRoomRepository {
        ChatRoom room;
        int lockFindCount;
        int saveCount;

        @Override
        public ChatRoom save(ChatRoom chatRoom) {
            saveCount++;
            room = chatRoom;
            return chatRoom;
        }

        @Override public Optional<ChatRoom> findById(Long id) { return Optional.ofNullable(room); }
        @Override public Optional<ChatRoom> findByIdForUpdate(Long id) {
            lockFindCount++;
            return Optional.ofNullable(room);
        }
        @Override public Optional<ChatRoom> findByPostIdAndRequesterId(Long postId, Long requesterId) {
            return Optional.empty();
        }
        @Override public Optional<Long> findChatRoomIdByExchangeId(Long exchangeId) { return Optional.empty(); }
        @Override public int countActiveRequestsByPostId(Long postId) { return 0; }
        @Override public List<ChatRoom> findAllByPostIdIn(java.util.Collection<Long> postIds) { return List.of(); }
    }

    private static final class RecordingEventPublisher implements ApplicationEventPublisher {
        private final List<Object> events = new ArrayList<>();
        @Override public void publishEvent(Object event) { events.add(event); }
    }
}
