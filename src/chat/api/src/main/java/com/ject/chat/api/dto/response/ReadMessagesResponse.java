package com.ject.chat.api.dto.response;

import com.ject.chat.application.dto.ReadMessagesResult;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "읽음 처리 결과")
public record ReadMessagesResponse(
        @Schema(description = "채팅방 ID", example = "5")
        Long chatRoomId,

        @Schema(description = "저장된 읽음 위치 (요청값보다 클 수 있음)", example = "121")
        Long lastReadMessageId,

        @Schema(description = "갱신 후 안 읽은 수", example = "0")
        Integer unreadCount
) {

    public static ReadMessagesResponse from(ReadMessagesResult result) {
        return new ReadMessagesResponse(result.chatRoomId(), result.lastReadMessageId(), result.unreadCount());
    }
}
