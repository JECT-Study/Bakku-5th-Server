package com.ject.chat.domain.domain.chatroom;

import com.ject.chat.domain.exception.ChatErrorCode;
import com.ject.chat.domain.exception.ChatException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("183-chatroom-exit-exchange")
class ChatRoomLeaveTest {

    private static final Long CHAT_ROOM_ID = 5L;
    private static final Long REQUESTER_ID = 100L;
    private static final Long OWNER_ID = 200L;
    private static final Instant CREATED_AT = Instant.parse("2026-11-28T00:00:00Z");
    private static final Instant LEFT_AT = Instant.parse("2026-11-29T03:00:00Z");

    @Test
    @Tag("AC:183-chatroom-exit-exchange:AC-1")
    @DisplayName("나가기는 본인의 퇴장 시각을 저장하고 알림을 끄며 읽음 위치를 보존한다")
    void leaveParticipant_updatesOnlyLeavingParticipantPersonalState() {
        ChatRoom room = activeRoom();

        ChatRoom left = room.leaveParticipant(REQUESTER_ID, LEFT_AT);

        ChatParticipant requester = left.participantHistoryOf(REQUESTER_ID);
        ChatParticipant owner = left.participantHistoryOf(OWNER_ID);
        assertEquals(LEFT_AT, requester.getLeftAt());
        assertFalse(requester.isNotificationEnabled());
        assertEquals(117L, requester.getLastReadMessageId());
        assertEquals(CREATED_AT, requester.getCreatedAt());
        assertFalse(owner.hasLeft());
        assertFalse(owner.isNotificationEnabled());
        assertEquals(90L, owner.getLastReadMessageId());
    }

    @Test
    @Tag("AC:183-chatroom-exit-exchange:AC-7")
    @DisplayName("이미 나간 회원의 중복 요청은 CHAT_008로 거절한다")
    void leaveParticipant_alreadyLeft_throwsChat008() {
        ChatRoom leftRoom = activeRoom().leaveParticipant(REQUESTER_ID, LEFT_AT);

        ChatException exception = assertThrows(ChatException.class,
                () -> leftRoom.leaveParticipant(REQUESTER_ID, LEFT_AT.plusSeconds(1)));

        assertEquals(ChatErrorCode.ALREADY_LEFT, exception.getErrorCode());
    }

    @Test
    @Tag("AC:183-chatroom-exit-exchange:AC-7")
    @DisplayName("참여 이력이 없는 회원의 나가기는 CHAT_002로 거절한다")
    void leaveParticipant_nonParticipant_throwsChat002() {
        ChatException exception = assertThrows(ChatException.class,
                () -> activeRoom().leaveParticipant(999L, LEFT_AT));

        assertEquals(ChatErrorCode.NOT_CHAT_PARTICIPANT, exception.getErrorCode());
    }

    private static ChatRoom activeRoom() {
        return ChatRoom.of(CHAT_ROOM_ID, 1L, 10L, REQUESTER_ID, List.of(
                ChatParticipant.of(11L, CHAT_ROOM_ID, REQUESTER_ID, ChatParticipantRole.REQUESTER,
                        null, true, 117L, CREATED_AT, CREATED_AT),
                ChatParticipant.of(12L, CHAT_ROOM_ID, OWNER_ID, ChatParticipantRole.OWNER,
                        null, false, 90L, CREATED_AT, CREATED_AT)), CREATED_AT, CREATED_AT);
    }
}
