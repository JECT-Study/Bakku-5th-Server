package com.ject.chat.application.service;

import com.ject.chat.application.dto.ChatMemberInfo;
import com.ject.chat.application.dto.ChatPostInfo;
import com.ject.chat.application.dto.ChatPostStatus;
import com.ject.chat.application.dto.ChatRoomCounterpartSummary;
import com.ject.chat.application.dto.ChatRoomCursor;
import com.ject.chat.application.dto.ChatRoomLastMessage;
import com.ject.chat.application.dto.ChatRoomListStatus;
import com.ject.chat.application.dto.ChatRoomPostSummary;
import com.ject.chat.application.dto.ChatRoomSummaryResult;
import com.ject.chat.application.port.ChatRoomListReader;

/**
 * CH-1·게시글별 목록 Handler가 함께 쓰는 행 조립 규칙. {@code ChatRoomListReader.Row}와 일괄 조회한
 * 게시글·상대 정보를 {@code ChatRoomSummaryResult}로 합친다
 */
final class ChatRoomResultAssembler {

    private ChatRoomResultAssembler() {
    }

    static ChatRoomSummaryResult toResult(ChatRoomListReader.Row row, ChatPostInfo post, ChatMemberInfo counterpart,
                                           ChatRoomPreviewMapper chatRoomPreviewMapper) {
        ChatRoomCounterpartSummary counterpartSummary = new ChatRoomCounterpartSummary(
                counterpart.userId(), counterpart.nickname(), row.counterpartLeft());
        ChatRoomPostSummary postSummary = new ChatRoomPostSummary(post.id(), post.thumbnailKey(), post.status());
        ChatRoomLastMessage lastMessage = new ChatRoomLastMessage(
                row.lastMessageId(), chatRoomPreviewMapper.map(row), row.lastMessageCreatedAt());
        return new ChatRoomSummaryResult(row.chatRoomId(), row.exchangeId(), counterpartSummary, postSummary,
                badgeOf(post.status()), lastMessage, row.unreadCount(), row.notificationEnabled());
    }

    static ChatRoomCursor cursorOf(ChatRoomListReader.Row row) {
        return new ChatRoomCursor(row.lastMessageCreatedAt(), row.lastMessageId());
    }

    /**
     * 게시글 상태가 RESERVED·COMPLETED일 때만 배지를 붙인다 (AVAILABLE·DELETED는 배지 없음)
     */
    static ChatRoomListStatus badgeOf(ChatPostStatus status) {
        return switch (status) {
            case RESERVED -> ChatRoomListStatus.RESERVED;
            case COMPLETED -> ChatRoomListStatus.COMPLETED;
            case AVAILABLE, DELETED -> null;
        };
    }
}
