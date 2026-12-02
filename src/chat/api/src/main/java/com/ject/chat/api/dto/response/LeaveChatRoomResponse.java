package com.ject.chat.api.dto.response;

import com.ject.chat.application.dto.LeaveChatRoomResult;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "채팅방 나가기 결과")
public record LeaveChatRoomResponse(
        @Schema(description = "나간 채팅방 ID", example = "5")
        Long chatRoomId,

        @Schema(description = "질문 전 확정 약속을 실제로 취소했는지. 약속이 없거나 이미 교환이 끝난 경우는 false", example = "true")
        boolean appointmentCanceled,

        @Schema(description = "매너 지표 감점이 실제로 적용되었는지. 이번 출시 범위에서는 항상 false", example = "false")
        boolean penaltyApplied
) {
    public static LeaveChatRoomResponse from(LeaveChatRoomResult result) {
        return new LeaveChatRoomResponse(
                result.chatRoomId(), result.appointmentCanceled(), result.penaltyApplied());
    }
}
