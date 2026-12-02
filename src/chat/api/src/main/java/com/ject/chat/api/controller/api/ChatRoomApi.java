package com.ject.chat.api.controller.api;

import com.ject.chat.api.dto.enums.ChatRoomDirection;
import com.ject.chat.api.dto.enums.ChatRoomListStatus;
import com.ject.chat.api.dto.request.ReadMessagesRequest;
import com.ject.chat.api.dto.request.UpdateRoomNotificationRequest;
import com.ject.chat.api.dto.response.ChatRoomListResponse;
import com.ject.chat.api.dto.response.ChatRoomResponse;
import com.ject.chat.api.dto.response.ChatRoomSummaryResponse;
import com.ject.chat.api.dto.response.CursorPageResponse;
import com.ject.chat.api.dto.response.LeaveChatRoomResponse;
import com.ject.chat.api.dto.response.ReadMessagesResponse;
import com.ject.common.web.auth.LoginMember;
import com.ject.common.web.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Tag(name = "Chat Room", description = "채팅 목록 · 채팅방 상세 · 읽음 처리 · 방 알림 · 나가기")
@RequestMapping("/api/v1")
public interface ChatRoomApi {

    @Operation(summary = "CH-1 채팅 목록", description = "최근 메시지 시각 내림차순입니다. 내가 나간 방과 차단한 상대와의 방은 제외하고, 상대가 나간 방 · 교환이 끝난 방은 그대로 남깁니다. status · direction은 생략하면 전체이며, 응답의 totalUnreadCount는 필터 · 페이지와 무관한 채팅 탭 배지 값입니다.")
    @GetMapping("/members/me/chat-rooms")
    ApiResponse<ChatRoomListResponse> getChatRooms(
            @Parameter(hidden = true) @LoginMember Long memberId,
            @Parameter(description = "게시글 상태 필터. 생략하면 전체")
            @RequestParam(value = "status", required = false) ChatRoomListStatus status,
            @Parameter(description = "요청 방향 필터. 생략하면 전체")
            @RequestParam(value = "direction", required = false) ChatRoomDirection direction,
            @Parameter(description = "이전 응답의 nextCursor. 첫 요청은 생략")
            @RequestParam(value = "cursor", required = false) String cursor,
            @Parameter(description = "1~50, 기본 20")
            @RequestParam(value = "size", defaultValue = "20") @Min(1) @Max(50) Integer size);

    @Operation(summary = "게시글별 받은 요청 채팅 목록", description = "로그인 회원이 작성한 게시글의 받은 요청 방 중 요청자가 나가지 않은 방만 최근 메시지 시각 내림차순으로 조회합니다. 다른 회원의 게시글이면 403, 없는 게시글이면 404입니다.")
    @GetMapping("/posts/{postId}/chat-rooms")
    ApiResponse<CursorPageResponse<ChatRoomSummaryResponse>> getPostChatRooms(
            @Parameter(hidden = true) @LoginMember Long memberId,
            @PathVariable("postId") Long postId,
            @Parameter(description = "이전 응답의 nextCursor. 첫 요청은 생략")
            @RequestParam(value = "cursor", required = false) String cursor,
            @Parameter(description = "1~50, 기본 20")
            @RequestParam(value = "size", defaultValue = "20") @Min(1) @Max(50) Integer size);

    @Operation(summary = "CH-2 채팅방 상세", description = "채팅방 진입 시 입력창 상태, 상대 정보, 나가기 팝업 종류를 조회합니다.")
    @GetMapping("/chat-rooms/{chatRoomId}")
    ApiResponse<ChatRoomResponse> getChatRoom(@Parameter(hidden = true) @LoginMember Long memberId,
                                              @PathVariable("chatRoomId") Long chatRoomId);

    @Operation(summary = "CH-5 읽음 처리", description = "채팅방에 들어가거나, 방에 있는 동안 새 메시지를 받으면 호출합니다. 안 읽은 수 계산 기준만 바꾸며 상대에게 읽음 표시는 보여주지 않습니다. 저장된 값보다 작은 ID가 오면 무시합니다.")
    @PostMapping("/chat-rooms/{chatRoomId}/read")
    ApiResponse<ReadMessagesResponse> readMessages(@Parameter(hidden = true) @LoginMember Long memberId,
                                                   @PathVariable("chatRoomId") Long chatRoomId,
                                                   @Valid @RequestBody ReadMessagesRequest request);

    @Operation(summary = "CH-6 이 방 알림 끄기 · 켜기", description = "운영 안내를 제외한 이 방의 푸시를 전부 끄고 켭니다. 앱 내 알림 목록 저장은 유지되고, 운영 안내 푸시는 알림을 꺼도 발송됩니다.")
    @PutMapping("/chat-rooms/{chatRoomId}/notification")
    ApiResponse<ChatRoomResponse> updateNotification(@Parameter(hidden = true) @LoginMember Long memberId,
                                                     @PathVariable("chatRoomId") Long chatRoomId,
                                                     @Valid @RequestBody UpdateRoomNotificationRequest request);

    @Operation(summary = "CH-7 채팅방 나가기", description = "나간 방에는 다시 들어올 수 없습니다. FE는 CH-2 상세 조회의 leaveImpact로 사전 확인 팝업 종류를 고른 뒤 호출하고, 이 API는 그 시점에 실제로 처리된 약속 취소 · 매너 지표 반영 결과를 반환합니다.")
    @PostMapping("/chat-rooms/{chatRoomId}/leave")
    ApiResponse<LeaveChatRoomResponse> leaveChatRoom(@Parameter(hidden = true) @LoginMember Long memberId,
                                                     @PathVariable("chatRoomId") Long chatRoomId);
}
