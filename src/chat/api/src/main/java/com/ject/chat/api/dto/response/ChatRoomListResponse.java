package com.ject.chat.api.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "전체 채팅 목록. 채팅 탭 배지용 총 안 읽은 수를 포함한다")
public record ChatRoomListResponse(
        @Schema(description = "목록")
        List<ChatRoomSummaryResponse> content,

        @Schema(description = "다음 페이지 커서. 마지막이면 null", example = "eyJ0IjoiMjAyNi0xMC0xMlQxNDozMDowMFoiLCJpZCI6MTIwfQ")
        String nextCursor,

        @Schema(description = "다음 페이지 존재 여부", example = "true")
        boolean hasNext,

        @Schema(description = "필터·페이지와 무관한, 노출 가능한 전체 방의 안 읽은 수 합계 (채팅 탭 배지와 같은 값, 실제 정수)", example = "7")
        int totalUnreadCount
) {
}
