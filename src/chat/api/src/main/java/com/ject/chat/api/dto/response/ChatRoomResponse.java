package com.ject.chat.api.dto.response;

import com.ject.chat.api.dto.enums.InputDisabledReason;
import com.ject.chat.api.dto.enums.LeaveImpact;
import com.ject.chat.api.dto.enums.RoomStatus;
import com.ject.chat.application.dto.ChatRoomDetailResult;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;

@Schema(description = "채팅방 상세")
public record ChatRoomResponse(
        @Schema(description = "채팅방 ID", example = "5")
        Long chatRoomId,

        @Schema(description = "교환 ID. 상단 교환 카드는 Exchange API E-2, A-3으로 조회", example = "1")
        Long exchangeId,

        @Schema(description = "채팅방 상태", example = "OPEN")
        RoomStatus status,

        @Schema(description = "입력창 대신 보여줄 안내. 입력 가능하면 null")
        InputDisabledReason inputDisabledReason,

        @Schema(description = "상대 정보")
        CounterpartResponse counterpart,

        @Schema(description = "이 방 알림 켜짐 여부", example = "true")
        boolean notificationEnabled,

        @Schema(description = "나가기 확인 팝업 종류", example = "NONE")
        LeaveImpact leaveImpact,

        @Schema(description = "내가 마지막으로 읽은 메시지 ID. 없으면 null", example = "117")
        Long myLastReadMessageId,

        @Schema(description = "내 노쇼 요약. 상대 정보에는 포함되지 않는다")
        NoShowSummaryResponse noShow,

        @Schema(description = "내 위반 경고 누적 횟수. 기록이 없으면 0", example = "0")
        int warningCount,

        @Schema(description = "내 기간 이용 제한 해제 일시. 제한 중이 아니면 null", example = "2026-12-20T00:00:00+09:00")
        OffsetDateTime restrictedUntil
) {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    public static ChatRoomResponse from(ChatRoomDetailResult result) {
        return new ChatRoomResponse(
                result.chatRoomId(),
                result.exchangeId(),
                EnumMapper.map(result.status(), RoomStatus.class),
                EnumMapper.map(result.inputDisabledReason(), InputDisabledReason.class),
                CounterpartResponse.from(result.counterpart()),
                result.notificationEnabled(),
                EnumMapper.map(result.leaveImpact(), LeaveImpact.class),
                result.myLastReadMessageId(),
                NoShowSummaryResponse.from(result.memberUsageStatus().noShow()),
                result.memberUsageStatus().warningCount(),
                toSeoul(result.memberUsageStatus().restrictedUntil())
        );
    }

    private static OffsetDateTime toSeoul(Instant instant) {
        return instant == null ? null : instant.atZone(SEOUL).toOffsetDateTime();
    }
}
