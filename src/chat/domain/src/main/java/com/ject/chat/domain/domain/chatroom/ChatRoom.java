package com.ject.chat.domain.domain.chatroom;

import com.ject.chat.domain.exception.ChatErrorCode;
import com.ject.chat.domain.exception.ChatException;
import lombok.Getter;

import java.time.Instant;
import java.util.List;

@Getter
public class ChatRoom {

    private final Long id;
    private final Long exchangeId;
    private final Long postId;
    private final Long requesterId;
    private final List<ChatParticipant> participants;
    private final Instant createdAt;
    private final Instant updatedAt;

    private ChatRoom(Long id, Long exchangeId, Long postId, Long requesterId, List<ChatParticipant> participants,
                      Instant createdAt, Instant updatedAt) {
        this.id = id;
        this.exchangeId = exchangeId;
        this.postId = postId;
        this.requesterId = requesterId;
        this.participants = List.copyOf(participants);
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    /**
     * 교환 요청 하나에 연결되는 1:1 채팅방을 만든다. 요청자·게시자 참여자를 함께 만들고 중복을 검증한다
     */
    public static ChatRoom create(Long exchangeId, Long postId, Long requesterId, Long ownerId) {
        validateRequiredIds(exchangeId, postId, requesterId, ownerId);
        if (requesterId.equals(ownerId)) {
            throw new IllegalArgumentException("요청자와 게시자는 서로 다른 회원이어야 합니다.");
        }
        List<ChatParticipant> participants = List.of(
                ChatParticipant.create(requesterId, ChatParticipantRole.REQUESTER),
                ChatParticipant.create(ownerId, ChatParticipantRole.OWNER)
        );
        validateDistinctParticipants(participants);
        return new ChatRoom(null, exchangeId, postId, requesterId, participants, null, null);
    }

    /**
     * 영속 데이터에서 복원한다
     */
    public static ChatRoom of(Long id, Long exchangeId, Long postId, Long requesterId, List<ChatParticipant> participants,
                               Instant createdAt, Instant updatedAt) {
        return new ChatRoom(id, exchangeId, postId, requesterId, participants, createdAt, updatedAt);
    }

    public ChatParticipant requesterParticipant() {
        return participants.stream()
                .filter(participant -> participant.getRole() == ChatParticipantRole.REQUESTER)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("요청자 참여자가 없습니다."));
    }

    /**
     * 요청자가 나가지 않아 다시 들어갈 수 있는 현재 방인지 확인한다
     */
    public boolean isActiveForRequester() {
        return !requesterParticipant().hasLeft();
    }

    /**
     * 조회 회원이 현재 참여 중인지 확인한다. 참여 이력이 있고 아직 나가지 않았으면 true (#302)
     */
    public boolean isCurrentParticipant(Long memberId) {
        return participants.stream()
                .anyMatch(participant -> participant.getMemberId().equals(memberId) && !participant.hasLeft());
    }

    /**
     * 조회 회원의 현재 참여자를 찾는다. 참여자가 아니거나 이미 나갔으면 CHAT_002
     */
    public ChatParticipant currentParticipantOf(Long memberId) {
        return participants.stream()
                .filter(participant -> participant.getMemberId().equals(memberId) && !participant.hasLeft())
                .findFirst()
                .orElseThrow(() -> new ChatException(ChatErrorCode.NOT_CHAT_PARTICIPANT));
    }

    /**
     * 조회 회원의 상대 참여자를 찾는다. 상대는 나갔어도 반환한다 (상태로만 반영)
     */
    public ChatParticipant counterpartOf(Long memberId) {
        return participants.stream()
                .filter(participant -> !participant.getMemberId().equals(memberId))
                .findFirst()
                .orElseThrow(() -> new ChatException(ChatErrorCode.NOT_CHAT_PARTICIPANT));
    }

    /**
     * 참여 이력 전체에서 찾는다. 이미 나간 참여자도 반환해 CH-4가 참여 이력 없음(CHAT_002)과 본인 퇴장(CHAT_008)을
     * 구분하게 한다
     */
    public ChatParticipant participantHistoryOf(Long memberId) {
        return participants.stream()
                .filter(participant -> participant.getMemberId().equals(memberId))
                .findFirst()
                .orElseThrow(() -> new ChatException(ChatErrorCode.NOT_CHAT_PARTICIPANT));
    }

    /**
     * 발신 참여자의 읽음 위치를 새로 저장된 메시지 ID로 전진시킨 새 방을 반환한다 (CH-4 신규 전송)
     */
    public ChatRoom withAdvancedReadPosition(Long senderUserId, Long messageId) {
        List<ChatParticipant> updated = participants.stream()
                .map(participant -> participant.getMemberId().equals(senderUserId)
                        ? participant.withAdvancedReadPosition(messageId) : participant)
                .toList();
        return new ChatRoom(id, exchangeId, postId, requesterId, updated, createdAt, updatedAt);
    }

    /**
     * 현재 참여 중인 요청 회원의 방 알림 설정만 바꾼 새 방을 반환한다. 비참여·퇴장 회원은 CHAT_002다 (CH-6)
     */
    public ChatRoom withParticipantNotification(Long memberId, boolean enabled) {
        currentParticipantOf(memberId);
        List<ChatParticipant> updated = participants.stream()
                .map(participant -> participant.getMemberId().equals(memberId)
                        ? participant.withNotificationEnabled(enabled) : participant)
                .toList();
        if (updated.equals(participants)) {
            return this;
        }
        return new ChatRoom(id, exchangeId, postId, requesterId, updated, createdAt, updatedAt);
    }

    /**
     * 요청 참여자만 퇴장시킨 새 방을 반환한다. 참여 이력 없음은 CHAT_002, 이미 나감은 CHAT_008 (CH-7, #183)
     */
    public ChatRoom leaveParticipant(Long memberId, Instant leftAt) {
        ChatParticipant target = participantHistoryOf(memberId);
        ChatParticipant left = target.leave(leftAt);
        List<ChatParticipant> updated = participants.stream()
                .map(participant -> participant.getMemberId().equals(memberId) ? left : participant)
                .toList();
        return new ChatRoom(id, exchangeId, postId, requesterId, updated, createdAt, updatedAt);
    }

    private static void validateRequiredIds(Long exchangeId, Long postId, Long requesterId, Long ownerId) {
        if (exchangeId == null || postId == null || requesterId == null || ownerId == null) {
            throw new IllegalArgumentException("채팅방 생성에는 교환·게시글·요청자·게시자 ID가 모두 필요합니다.");
        }
    }

    private static void validateDistinctParticipants(List<ChatParticipant> participants) {
        long distinctMembers = participants.stream().map(ChatParticipant::getMemberId).distinct().count();
        long distinctRoles = participants.stream().map(ChatParticipant::getRole).distinct().count();
        if (distinctMembers != participants.size() || distinctRoles != participants.size()) {
            throw new IllegalArgumentException("한 방에 같은 회원 또는 같은 역할이 중복될 수 없습니다.");
        }
    }
}
