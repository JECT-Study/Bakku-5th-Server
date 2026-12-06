package com.ject.chat.api.controller.api;

import com.ject.chat.api.dto.response.CursorPageResponse;
import com.ject.chat.api.dto.response.MessageResponse;
import com.ject.common.web.response.ApiResponse;
import io.swagger.v3.oas.annotations.Hidden;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 신고 채팅방 메시지 운영 조회 경로. X-Ops-Key 헤더로만 부를 수 있고(user api의 OpsAuthenticationFilter가
 * {@code /api/ops/*}를 지킨다), Swagger 문서에는 내보내지 않는다.
 */
@Hidden
@RequestMapping("/api/ops/chat-rooms/{chatRoomId}/messages")
public interface OpsChatMessageApi {

    @GetMapping
    ApiResponse<CursorPageResponse<MessageResponse>> getMessages(
            @PathVariable("chatRoomId") Long chatRoomId,
            @Parameter(description = "이전 응답의 nextCursor")
            @RequestParam(value = "cursor", required = false) String cursor,
            @Parameter(description = "1~100, 기본 30")
            @RequestParam(value = "size", defaultValue = "30") @Min(1) @Max(100) Integer size);
}
