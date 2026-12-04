package com.ject.chat.application.service;

import com.ject.chat.application.dto.ChatAppointmentState;
import com.ject.chat.application.dto.ChatExchangeState;
import com.ject.chat.application.dto.ChatInputDisabledReason;
import com.ject.chat.application.dto.ChatLeaveExchangeAction;
import com.ject.chat.application.dto.ChatLeaveExchangeResult;
import com.ject.chat.application.dto.ChatMemberInfo;
import com.ject.chat.application.dto.ChatMemberRestriction;
import com.ject.chat.application.dto.ChatMemberUsageStatus;
import com.ject.chat.application.dto.ChatNoShowSummary;
import com.ject.chat.application.dto.ChatRoomAccessStatus;
import com.ject.chat.application.dto.ChatRoomDetailResult;
import com.ject.chat.application.dto.ChatRoomLeaveImpact;
import com.ject.chat.application.dto.ChatRoomStateDeliveryResult;
import com.ject.chat.application.dto.query.GetChatRoomDetailQuery;
import com.ject.chat.application.dto.query.GetChatRoomStateDeliveriesQuery;
import com.ject.chat.application.port.ChatExchangePort;
import com.ject.chat.application.port.ChatMemberPort;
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
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
class GetChatRoomDetailHandlerTest {

    private static final Long ROOM_ID = 5L;
    private static final Long EXCHANGE_ID = 1L;
    private static final Long POST_ID = 10L;
    private static final Long VIEWER_ID = 101L;
    private static final Long COUNTERPART_ID = 202L;
    private static final Instant NOW = Instant.parse("2026-11-28T06:00:00Z");

    private final FakeChatRoomRepository repository = new FakeChatRoomRepository();
    private final FakeChatMemberPort memberPort = new FakeChatMemberPort();
    private final FakeChatExchangePort exchangePort = new FakeChatExchangePort();
    private GetChatRoomDetailHandler handler;
    private GetChatRoomStateDeliveriesHandler stateDeliveriesHandler;

    @BeforeEach
    void setUp() {
        ChatRoomDetailAssembler assembler = new ChatRoomDetailAssembler(memberPort, exchangePort,
                new ChatRoomMessageAccessPolicy(memberPort));
        handler = new GetChatRoomDetailHandler(repository, assembler);
        stateDeliveriesHandler = new GetChatRoomStateDeliveriesHandler(repository, assembler);
        repository.room = room(null, null, false, 117L);
    }

    @Test
    @DisplayName("채팅방이 없으면 CHAT_001")
    void handle_missingRoom_throwsChat001() {
        repository.room = null;

        ChatException exception = assertThrows(ChatException.class,
                () -> handler.handle(new GetChatRoomDetailQuery(ROOM_ID, VIEWER_ID)));

        assertEquals(ChatErrorCode.CHAT_ROOM_NOT_FOUND, exception.getErrorCode());
    }

    @Test
    @Tag("AC:277-room-state-updated:AC-5")
    @DisplayName("상태 전달 조회에서 채팅방이 없으면 CHAT_001")
    void handle_stateDeliveries_missingRoom_throwsChat001() {
        repository.room = null;

        ChatException exception = assertThrows(ChatException.class,
                () -> stateDeliveriesHandler.handle(new GetChatRoomStateDeliveriesQuery(ROOM_ID)));

        assertEquals(ChatErrorCode.CHAT_ROOM_NOT_FOUND, exception.getErrorCode());
    }

    @Test
    @Tag("183-chatroom-exit-exchange")
    @Tag("AC:183-chatroom-exit-exchange:AC-11")
    @DisplayName("나간 참여자가 채팅방 상세를 조회하면 CHAT_002")
    void handle_leftViewer_throwsChat002() {
        repository.room = room(NOW, null, false, 117L);

        ChatException exception = assertThrows(ChatException.class,
                () -> handler.handle(new GetChatRoomDetailQuery(ROOM_ID, VIEWER_ID)));

        assertEquals(ChatErrorCode.NOT_CHAT_PARTICIPANT, exception.getErrorCode());
    }

    @Test
    @DisplayName("현재 참여자는 실제 상대 정보와 자기 알림·읽음 상태를 조회한다")
    void handle_activeParticipant_returnsActualDetail() {
        ChatRoomDetailResult result = handler.handle(new GetChatRoomDetailQuery(ROOM_ID, VIEWER_ID));

        assertEquals(ROOM_ID, result.chatRoomId());
        assertEquals(EXCHANGE_ID, result.exchangeId());
        assertEquals(COUNTERPART_ID, result.counterpart().userId());
        assertEquals("하치와레러버", result.counterpart().nickname());
        assertEquals(5, result.counterpart().completedCount());
        assertFalse(result.counterpart().left());
        assertFalse(result.notificationEnabled());
        assertEquals(117L, result.myLastReadMessageId());
        assertEquals(ChatRoomAccessStatus.OPEN, result.status());
        assertNull(result.inputDisabledReason());
    }

    @Test
    @DisplayName("CH-2는 viewer 본인의 이용 상태만 한 번 조립하고 상대 상태는 조회하지 않는다")
    void handle_returnsOnlyViewerUsageStatus() {
        Instant restrictedUntil = Instant.parse("2026-12-12T03:00:00Z");
        memberPort.usageStatus = new ChatMemberUsageStatus(new ChatNoShowSummary(2, 1), 3, restrictedUntil);

        ChatRoomDetailResult result = handler.handle(new GetChatRoomDetailQuery(ROOM_ID, VIEWER_ID));

        assertEquals(new ChatMemberUsageStatus(new ChatNoShowSummary(2, 1), 3, restrictedUntil),
                result.memberUsageStatus());
        assertEquals(List.of(VIEWER_ID), memberPort.usageStatusRequestedMemberIds);
        assertEquals(COUNTERPART_ID, result.counterpart().userId());
    }

    @Test
    @DisplayName("CH-2는 기록과 현재 제한이 없으면 0과 null 이용 상태를 유지한다")
    void handle_returnsEmptyUsageStatus() {
        ChatRoomDetailResult result = handler.handle(new GetChatRoomDetailQuery(ROOM_ID, VIEWER_ID));

        assertEquals(new ChatMemberUsageStatus(new ChatNoShowSummary(0, 0), 0, null), result.memberUsageStatus());
    }

    @Test
    @DisplayName("차단과 다른 교환 완료가 겹치면 차단을 우선한다")
    void handle_blockedAndOtherCompleted_prioritizesBlocked() {
        memberPort.blocked = true;
        exchangePort.state = new ChatExchangeState(true, ChatAppointmentState.NONE);

        ChatRoomDetailResult result = handler.handle(new GetChatRoomDetailQuery(ROOM_ID, VIEWER_ID));

        assertEquals(ChatRoomAccessStatus.READ_ONLY, result.status());
        assertEquals(ChatInputDisabledReason.BLOCKED, result.inputDisabledReason());
    }

    @Test
    @DisplayName("탈퇴·제한·퇴장·다른 교환 완료를 승인된 우선순위로 판정한다")
    void handle_overlappingDisabledReasons_usesApprovedPriority() {
        memberPort.counterpart = new ChatMemberInfo(COUNTERPART_ID, "탈퇴한 사용자", 5, true);
        memberPort.counterpartRestricted = true;
        memberPort.viewerRestricted = true;
        repository.room = room(null, NOW, true, null);
        exchangePort.state = new ChatExchangeState(true, ChatAppointmentState.NONE);

        ChatRoomDetailResult result = handler.handle(new GetChatRoomDetailQuery(ROOM_ID, VIEWER_ID));

        assertEquals(ChatInputDisabledReason.COUNTERPART_WITHDRAWN, result.inputDisabledReason());
    }

    @Test
    @DisplayName("상대가 이용 제한 중이면 상대 제한 사유로 읽기 전용이다")
    void handle_counterpartRestricted_returnsCounterpartRestricted() {
        memberPort.counterpartRestricted = true;

        ChatRoomDetailResult result = handler.handle(new GetChatRoomDetailQuery(ROOM_ID, VIEWER_ID));

        assertEquals(ChatInputDisabledReason.COUNTERPART_RESTRICTED, result.inputDisabledReason());
    }

    @Test
    @DisplayName("조회 회원이 이용 제한 중이면 회원 제한 사유로 읽기 전용이다")
    void handle_viewerRestricted_returnsMemberRestricted() {
        memberPort.viewerRestricted = true;

        ChatRoomDetailResult result = handler.handle(new GetChatRoomDetailQuery(ROOM_ID, VIEWER_ID));

        assertEquals(ChatInputDisabledReason.MEMBER_RESTRICTED, result.inputDisabledReason());
    }

    @Test
    @DisplayName("상대가 나갔으면 상대 퇴장 사유로 읽기 전용이다")
    void handle_counterpartLeft_returnsCounterpartLeft() {
        repository.room = room(null, NOW, true, null);

        ChatRoomDetailResult result = handler.handle(new GetChatRoomDetailQuery(ROOM_ID, VIEWER_ID));

        assertEquals(ChatInputDisabledReason.COUNTERPART_LEFT, result.inputDisabledReason());
    }

    @Test
    @DisplayName("다른 상대와 교환 완료돼도 채팅 입력은 열린 상태다")
    void handle_otherExchangeCompleted_keepsChatOpen() {
        exchangePort.state = new ChatExchangeState(true, ChatAppointmentState.NONE);

        ChatRoomDetailResult result = handler.handle(new GetChatRoomDetailQuery(ROOM_ID, VIEWER_ID));

        assertEquals(ChatRoomAccessStatus.OPEN, result.status());
        assertNull(result.inputDisabledReason());
    }

    @Test
    @DisplayName("교환 확인 질문이 열린 뒤 나가기는 교환 완료 영향이다")
    void handle_confirmationOpened_returnsCompleteExchangeImpact() {
        exchangePort.state = new ChatExchangeState(false, ChatAppointmentState.CONFIRMATION_OPENED);

        ChatRoomDetailResult result = handler.handle(new GetChatRoomDetailQuery(ROOM_ID, VIEWER_ID));

        assertEquals(ChatRoomLeaveImpact.COMPLETE_EXCHANGE, result.leaveImpact());
    }

    @Test
    @Tag("AC:277-room-state-updated:AC-4")
    @Tag("AC:277-room-state-updated:AC-5")
    @DisplayName("상태 전달 조회는 나간 참여자를 제외하고 현재 참여자별 CH-2 상태를 조립한다")
    void handle_stateDeliveries_returnsOnlyCurrentParticipantsWithMemberDetails() {
        repository.room = room(null, NOW, false, 117L);

        List<ChatRoomStateDeliveryResult> results =
                stateDeliveriesHandler.handle(new GetChatRoomStateDeliveriesQuery(ROOM_ID));

        assertEquals(1, results.size());
        assertEquals(VIEWER_ID, results.getFirst().memberId());
        assertEquals(ROOM_ID, results.getFirst().detail().chatRoomId());
        assertEquals(COUNTERPART_ID, results.getFirst().detail().counterpart().userId());
        assertEquals(ChatInputDisabledReason.COUNTERPART_LEFT, results.getFirst().detail().inputDisabledReason());
    }

    private static ChatRoom room(Instant viewerLeftAt, Instant counterpartLeftAt,
                                 boolean notificationEnabled, Long lastReadMessageId) {
        return ChatRoom.of(ROOM_ID, EXCHANGE_ID, POST_ID, VIEWER_ID, java.util.List.of(
                ChatParticipant.of(11L, ROOM_ID, VIEWER_ID, ChatParticipantRole.REQUESTER, viewerLeftAt,
                        notificationEnabled, lastReadMessageId, NOW, NOW),
                ChatParticipant.of(12L, ROOM_ID, COUNTERPART_ID, ChatParticipantRole.OWNER, counterpartLeftAt,
                        true, null, NOW, NOW)), NOW, NOW);
    }

    private static class FakeChatRoomRepository implements ChatRoomRepository {
        ChatRoom room;
        @Override public ChatRoom save(ChatRoom chatRoom) { this.room = chatRoom; return chatRoom; }
        @Override public Optional<ChatRoom> findById(Long id) { return Optional.ofNullable(room); }
        @Override public Optional<ChatRoom> findByIdForUpdate(Long id) { return Optional.ofNullable(room); }
        @Override public Optional<ChatRoom> findByPostIdAndRequesterId(Long postId, Long requesterId) { return Optional.empty(); }
        @Override public Optional<Long> findChatRoomIdByExchangeId(Long exchangeId) { return Optional.empty(); }
        @Override public int countActiveRequestsByPostId(Long postId) { return 0; }
        @Override public List<ChatRoom> findAllByPostIdIn(Collection<Long> postIds) { return List.of(); }
    }

    private static class FakeChatMemberPort implements ChatMemberPort {
        ChatMemberInfo counterpart = new ChatMemberInfo(COUNTERPART_ID, "하치와레러버", 5, false);
        boolean blocked;
        boolean viewerRestricted;
        boolean counterpartRestricted;
        ChatMemberUsageStatus usageStatus = new ChatMemberUsageStatus(new ChatNoShowSummary(0, 0), 0, null);
        List<Long> usageStatusRequestedMemberIds = new ArrayList<>();
        @Override public ChatMemberInfo getSummary(Long memberId) { return counterpart; }
        @Override public List<ChatMemberInfo> getSummaries(Collection<Long> memberIds) {
            return List.of(counterpart);
        }
        @Override public boolean isBlocked(Long memberId, Long counterpartId) { return blocked; }
        @Override public List<Long> getBlockRelatedMemberIds(Long memberId) { return List.of(); }
        @Override public ChatMemberRestriction getRestriction(Long memberId) {
            return new ChatMemberRestriction(memberId.equals(VIEWER_ID) ? viewerRestricted : counterpartRestricted);
        }
        @Override public ChatMemberUsageStatus getUsageStatus(Long memberId) {
            usageStatusRequestedMemberIds.add(memberId);
            return usageStatus;
        }
    }

    private static class FakeChatExchangePort implements ChatExchangePort {
        ChatExchangeState state = new ChatExchangeState(false, ChatAppointmentState.NONE);
        @Override public ChatExchangeState getExchangeState(Long exchangeId, Long viewerId) { return state; }
        @Override public ChatLeaveExchangeResult leave(Long exchangeId, Long leavingMemberId) {
            return new ChatLeaveExchangeResult(ChatLeaveExchangeAction.NONE, List.of());
        }
    }
}
