package com.ject.chat.domain.domain.chatroom;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import com.ject.chat.domain.exception.ChatErrorCode;
import com.ject.chat.domain.exception.ChatException;
class ChatRoomTest {

    private static final Long EXCHANGE_ID = 1L;
    private static final Long POST_ID = 10L;
    private static final Long REQUESTER_ID = 100L;
    private static final Long OWNER_ID = 200L;
    private static final Instant NOW = Instant.parse("2026-11-27T03:00:00Z");

    @Test
    @DisplayName("채팅방을 만들면 요청자와 게시자가 서로 다른 역할로 참여한다")
    void create_addsRequesterAndOwner() {
        ChatRoom chatRoom = ChatRoom.create(EXCHANGE_ID, POST_ID, REQUESTER_ID, OWNER_ID);

        assertEquals(EXCHANGE_ID, chatRoom.getExchangeId());
        assertEquals(POST_ID, chatRoom.getPostId());
        assertEquals(REQUESTER_ID, chatRoom.getRequesterId());
        assertEquals(List.of(REQUESTER_ID, OWNER_ID), chatRoom.getParticipants().stream()
                .map(ChatParticipant::getMemberId).toList());
        assertEquals(List.of(ChatParticipantRole.REQUESTER, ChatParticipantRole.OWNER), chatRoom.getParticipants().stream()
                .map(ChatParticipant::getRole).toList());
        assertTrue(chatRoom.isActiveForRequester());
    }

    @Test
    @DisplayName("채팅방 생성 필수 ID가 없으면 명시적으로 실패한다")
    void create_missingRequiredId_throws() {
        assertThrows(IllegalArgumentException.class,
                () -> ChatRoom.create(null, POST_ID, REQUESTER_ID, OWNER_ID));
        assertThrows(IllegalArgumentException.class,
                () -> ChatRoom.create(EXCHANGE_ID, null, REQUESTER_ID, OWNER_ID));
        assertThrows(IllegalArgumentException.class,
                () -> ChatRoom.create(EXCHANGE_ID, POST_ID, null, OWNER_ID));
        assertThrows(IllegalArgumentException.class,
                () -> ChatRoom.create(EXCHANGE_ID, POST_ID, REQUESTER_ID, null));
    }

    @Test
    @DisplayName("요청자와 게시자가 같으면 1대1 채팅방을 만들 수 없다")
    void create_sameMember_throws() {
        assertThrows(IllegalArgumentException.class,
                () -> ChatRoom.create(EXCHANGE_ID, POST_ID, REQUESTER_ID, REQUESTER_ID));
    }

    @Test
    @DisplayName("복원한 요청자 참여자의 나간 시각으로 현재 방 여부를 판정한다")
    void restore_leftRequester_isNotActive() {
        ChatParticipant requester = ChatParticipant.of(11L, 5L, REQUESTER_ID,
                ChatParticipantRole.REQUESTER, NOW, NOW, NOW);
        ChatParticipant owner = ChatParticipant.of(12L, 5L, OWNER_ID,
                ChatParticipantRole.OWNER, null, NOW, NOW);

        ChatRoom chatRoom = ChatRoom.of(5L, EXCHANGE_ID, POST_ID, REQUESTER_ID,
                List.of(requester, owner), NOW, NOW);

        assertTrue(requester.hasLeft());
        assertFalse(chatRoom.isActiveForRequester());
    }

    @Test
    @DisplayName("새 참여자는 알림이 켜져 있고 마지막 읽은 메시지가 없다")
    void createParticipant_defaultsPersonalRoomState() {
        ChatParticipant participant = ChatParticipant.create(REQUESTER_ID, ChatParticipantRole.REQUESTER);

        assertTrue(participant.isNotificationEnabled());
        assertNull(participant.getLastReadMessageId());
    }

    @Test
    @DisplayName("참여자를 복원하면 알림 설정과 마지막 읽은 메시지를 보존한다")
    void restoreParticipant_preservesPersonalRoomState() {
        ChatParticipant participant = ChatParticipant.of(11L, 5L, REQUESTER_ID,
                ChatParticipantRole.REQUESTER, null, false, 117L, NOW, NOW);

        assertFalse(participant.isNotificationEnabled());
        assertEquals(117L, participant.getLastReadMessageId());
    }

    @Test
    @DisplayName("나간 회원은 현재 참여자로 채팅방을 조회할 수 없다")
    void currentParticipant_leftMember_throwsNotParticipant() {
        ChatRoom chatRoom = restoredRoom(NOW, null);

        ChatException exception = assertThrows(ChatException.class,
                () -> chatRoom.currentParticipantOf(REQUESTER_ID));

        assertEquals(ChatErrorCode.NOT_CHAT_PARTICIPANT, exception.getErrorCode());
    }

    @Test
    @DisplayName("상대가 나갔어도 현재 참여자는 상대 상태를 조회할 수 있다")
    void counterpart_leftMember_isReturned() {
        ChatRoom chatRoom = restoredRoom(null, NOW);

        ChatParticipant counterpart = chatRoom.counterpartOf(REQUESTER_ID);

        assertEquals(OWNER_ID, counterpart.getMemberId());
        assertTrue(counterpart.hasLeft());
    }

    @Test
    @Tag("175-chat-message-read")
    @Tag("AC:175-chat-message-read:AC-3")
    @DisplayName("읽음 위치는 대상 참여자만 증가시키고 개인 방 상태를 보존한다")
    void advanceReadPosition_updatesOnlyTargetParticipantAndPreservesState() {
        ChatRoom chatRoom = ChatRoom.of(5L, EXCHANGE_ID, POST_ID, REQUESTER_ID, List.of(
                ChatParticipant.of(11L, 5L, REQUESTER_ID, ChatParticipantRole.REQUESTER,
                        null, false, 117L, NOW, NOW),
                ChatParticipant.of(12L, 5L, OWNER_ID, ChatParticipantRole.OWNER,
                        NOW, true, 90L, NOW, NOW)), NOW, NOW);

        ChatRoom updated = chatRoom.withAdvancedReadPosition(REQUESTER_ID, 121L);

        ChatParticipant requester = updated.participantHistoryOf(REQUESTER_ID);
        ChatParticipant owner = updated.participantHistoryOf(OWNER_ID);
        assertEquals(121L, requester.getLastReadMessageId());
        assertFalse(requester.isNotificationEnabled());
        assertEquals(90L, owner.getLastReadMessageId());
        assertTrue(owner.hasLeft());
    }

    @Test
    @Tag("175-chat-message-read")
    @Tag("AC:175-chat-message-read:AC-3")
    @DisplayName("같거나 작은 메시지 ID는 기존 읽음 위치를 유지한다")
    void advanceReadPosition_sameOrSmallerId_keepsExistingPosition() {
        ChatRoom chatRoom = ChatRoom.of(5L, EXCHANGE_ID, POST_ID, REQUESTER_ID, List.of(
                ChatParticipant.of(11L, 5L, REQUESTER_ID, ChatParticipantRole.REQUESTER,
                        null, true, 121L, NOW, NOW),
                ChatParticipant.of(12L, 5L, OWNER_ID, ChatParticipantRole.OWNER,
                        null, true, null, NOW, NOW)), NOW, NOW);
        ChatParticipant original = chatRoom.currentParticipantOf(REQUESTER_ID);

        ChatRoom same = chatRoom.withAdvancedReadPosition(REQUESTER_ID, 121L);
        ChatRoom smaller = chatRoom.withAdvancedReadPosition(REQUESTER_ID, 100L);

        assertSame(original, same.currentParticipantOf(REQUESTER_ID));
        assertSame(original, smaller.currentParticipantOf(REQUESTER_ID));
        assertEquals(121L, smaller.currentParticipantOf(REQUESTER_ID).getLastReadMessageId());
    }

    @Test
    @DisplayName("방 알림 설정은 현재 참여자만 바꾸고 양쪽 개인 상태를 보존한다")
    void updateNotification_changesOnlyCurrentParticipantAndPreservesPersonalState() {
        ChatRoom chatRoom = ChatRoom.of(5L, EXCHANGE_ID, POST_ID, REQUESTER_ID, List.of(
                ChatParticipant.of(11L, 5L, REQUESTER_ID, ChatParticipantRole.REQUESTER,
                        null, true, 117L, NOW, NOW),
                ChatParticipant.of(12L, 5L, OWNER_ID, ChatParticipantRole.OWNER,
                        null, false, 90L, NOW, NOW)), NOW, NOW);

        ChatRoom disabled = chatRoom.withParticipantNotification(REQUESTER_ID, false);
        ChatRoom enabled = disabled.withParticipantNotification(REQUESTER_ID, true);

        ChatParticipant disabledRequester = disabled.currentParticipantOf(REQUESTER_ID);
        ChatParticipant disabledOwner = disabled.currentParticipantOf(OWNER_ID);
        assertFalse(disabledRequester.isNotificationEnabled());
        assertEquals(117L, disabledRequester.getLastReadMessageId());
        assertFalse(disabledOwner.isNotificationEnabled());
        assertEquals(90L, disabledOwner.getLastReadMessageId());
        assertTrue(enabled.currentParticipantOf(REQUESTER_ID).isNotificationEnabled());
        assertFalse(enabled.currentParticipantOf(OWNER_ID).isNotificationEnabled());
    }

    @Test
    @DisplayName("현재 값과 같은 방 알림 설정은 기존 채팅방을 그대로 반환한다")
    void updateNotification_sameValue_returnsSameRoom() {
        ChatRoom chatRoom = restoredRoom(null, null);

        ChatRoom unchanged = chatRoom.withParticipantNotification(REQUESTER_ID, true);

        assertSame(chatRoom, unchanged);
    }

    @Test
    @DisplayName("참여 이력이 없거나 이미 나간 회원은 방 알림을 변경할 수 없다")
    void updateNotification_nonParticipantOrLeft_throwsChat002() {
        ChatRoom activeRoom = restoredRoom(null, null);
        ChatRoom leftRoom = restoredRoom(NOW, null);

        ChatException nonParticipant = assertThrows(ChatException.class,
                () -> activeRoom.withParticipantNotification(999L, false));
        ChatException leftParticipant = assertThrows(ChatException.class,
                () -> leftRoom.withParticipantNotification(REQUESTER_ID, false));

        assertEquals(ChatErrorCode.NOT_CHAT_PARTICIPANT, nonParticipant.getErrorCode());
        assertEquals(ChatErrorCode.NOT_CHAT_PARTICIPANT, leftParticipant.getErrorCode());
    }

    private static ChatRoom restoredRoom(Instant requesterLeftAt, Instant ownerLeftAt) {
        return ChatRoom.of(5L, EXCHANGE_ID, POST_ID, REQUESTER_ID, List.of(
                ChatParticipant.of(11L, 5L, REQUESTER_ID, ChatParticipantRole.REQUESTER,
                        requesterLeftAt, true, null, NOW, NOW),
                ChatParticipant.of(12L, 5L, OWNER_ID, ChatParticipantRole.OWNER,
                        ownerLeftAt, true, null, NOW, NOW)), NOW, NOW);
    }
}
