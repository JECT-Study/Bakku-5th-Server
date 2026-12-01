package com.ject.chat.api.websocket;

import com.ject.chat.api.dto.event.ChatTotalUnreadCountData;
import com.ject.chat.api.dto.event.ChatUserEvent;
import com.ject.chat.api.dto.event.ChatUserEventType;
import com.ject.chat.api.dto.response.ChatRoomSummaryResponse;
import com.ject.chat.application.dto.ChatRoomSummaryResult;
import com.ject.common.web.image.ImageUrlResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

/**
 * 회원 전역 user destination({@code /user/queue/chat-rooms})의 {@code ROOM_SUMMARY_UPDATED}·
 * {@code TOTAL_UNREAD_COUNT_UPDATED} 생성·발행을 한 곳에서 담당한다 (#198, #210). 여러 의미 이벤트
 * listener가 같은 조립 규칙을 중복 작성하지 않도록 공유한다
 */
@Component
@RequiredArgsConstructor
public class ChatRoomSnapshotEventPublisher {

    private static final String USER_CHAT_ROOMS_DESTINATION = "/queue/chat-rooms";

    private final SimpMessagingTemplate messagingTemplate;
    private final ChatEventMetadataFactory chatEventMetadataFactory;
    private final ImageUrlResolver imageUrlResolver;

    public void publishRoomSummaryUpdated(Long recipientMemberId, Long chatRoomId, ChatRoomSummaryResult roomSummary) {
        ChatUserEvent<ChatRoomSummaryResponse> event = new ChatUserEvent<>(
                chatEventMetadataFactory.newUuidV7(),
                ChatUserEventType.ROOM_SUMMARY_UPDATED,
                chatEventMetadataFactory.occurredAt(),
                chatRoomId,
                ChatRoomSummaryResponse.from(roomSummary, imageUrlResolver));
        messagingTemplate.convertAndSendToUser(recipientMemberId.toString(), USER_CHAT_ROOMS_DESTINATION, event);
    }

    public void publishTotalUnreadCountUpdated(Long recipientMemberId, Long chatRoomId, int totalUnreadCount) {
        ChatUserEvent<ChatTotalUnreadCountData> event = new ChatUserEvent<>(
                chatEventMetadataFactory.newUuidV7(),
                ChatUserEventType.TOTAL_UNREAD_COUNT_UPDATED,
                chatEventMetadataFactory.occurredAt(),
                chatRoomId,
                new ChatTotalUnreadCountData(totalUnreadCount));
        messagingTemplate.convertAndSendToUser(recipientMemberId.toString(), USER_CHAT_ROOMS_DESTINATION, event);
    }
}
