package com.ject.chat.api.dto.response;

import com.ject.chat.api.dto.enums.PostStatus;
import com.ject.chat.api.dto.enums.RoomBadge;
import com.ject.chat.application.dto.ChatRoomSummaryResult;
import com.ject.common.web.image.ImageUrlResolver;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.ZoneId;

@Schema(description = "채팅 목록 항목")
public record ChatRoomSummaryResponse(
        @Schema(description = "채팅방 ID", example = "5")
        Long chatRoomId,

        @Schema(description = "교환 ID", example = "1")
        Long exchangeId,

        @Schema(description = "상대 요약")
        CounterpartSummaryResponse counterpart,

        @Schema(description = "교환글 요약")
        ChatPostResponse post,

        @Schema(description = "방 배지. 없으면 null", example = "RESERVED")
        RoomBadge badge,

        @Schema(description = "마지막 메시지. 메시지가 없으면 null")
        LastMessageResponse lastMessage,

        @Schema(description = "안 읽은 메시지 수 (실제 값). 99 초과 시 \"99+\" 표시는 FE", example = "3")
        Integer unreadCount,

        @Schema(description = "이 방 알림 켜짐 여부", example = "true")
        boolean notificationEnabled
) {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    /**
     * application 조회 결과를 응답으로 바꾸며, 게시글 대표 이미지 key를 {@code imageUrlResolver}로 URL로 변환한다
     */
    public static ChatRoomSummaryResponse from(ChatRoomSummaryResult result, ImageUrlResolver imageUrlResolver) {
        return new ChatRoomSummaryResponse(
                result.chatRoomId(),
                result.exchangeId(),
                new CounterpartSummaryResponse(
                        result.counterpart().userId(), result.counterpart().nickname(), result.counterpart().left()),
                new ChatPostResponse(
                        result.post().postId(),
                        result.post().thumbnailKey() == null ? null : imageUrlResolver.resolve(result.post().thumbnailKey()),
                        EnumMapper.map(result.post().status(), PostStatus.class)),
                EnumMapper.map(result.badge(), RoomBadge.class),
                new LastMessageResponse(
                        result.lastMessage().messageId(),
                        result.lastMessage().preview(),
                        result.lastMessage().sentAt() == null ? null
                                : result.lastMessage().sentAt().atZone(SEOUL).toOffsetDateTime()),
                result.unreadCount(),
                result.notificationEnabled());
    }
}
