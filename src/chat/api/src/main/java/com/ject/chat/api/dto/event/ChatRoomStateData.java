package com.ject.chat.api.dto.event;

import com.ject.chat.api.dto.enums.InputDisabledReason;
import com.ject.chat.api.dto.enums.LeaveImpact;
import com.ject.chat.api.dto.enums.RoomStatus;
import com.ject.chat.application.dto.ChatInputDisabledReason;
import com.ject.chat.application.dto.ChatRoomAccessStatus;
import com.ject.chat.application.dto.ChatRoomDetailResult;
import com.ject.chat.application.dto.ChatRoomLeaveImpact;

/**
 * {@code ROOM_STATE_UPDATED} 이벤트 data (#198, #210). {@code api.dto.response}의 package-private
 * {@code EnumMapper}를 공유하지 않고 이 안에서 명시적으로 enum을 변환한다 (plan #210 참고)
 *
 * @param status              입력 가능 상태
 * @param inputDisabledReason 입력창을 막는 사유. 입력 가능하면 null
 * @param leaveImpact         나가기 확인 팝업 종류
 * @param notificationEnabled 수신 회원의 이 방 알림 설정
 * @param reason              이 방 상태 이벤트를 만든 원인
 */
public record ChatRoomStateData(
        RoomStatus status,
        InputDisabledReason inputDisabledReason,
        LeaveImpact leaveImpact,
        boolean notificationEnabled,
        ChatRoomStateReason reason
) {

    public static ChatRoomStateData from(ChatRoomDetailResult result, ChatRoomStateReason reason) {
        return new ChatRoomStateData(
                toRoomStatus(result.status()),
                toInputDisabledReason(result.inputDisabledReason()),
                toLeaveImpact(result.leaveImpact()),
                result.notificationEnabled(),
                reason);
    }

    private static RoomStatus toRoomStatus(ChatRoomAccessStatus status) {
        return switch (status) {
            case OPEN -> RoomStatus.OPEN;
            case READ_ONLY -> RoomStatus.READ_ONLY;
        };
    }

    private static InputDisabledReason toInputDisabledReason(ChatInputDisabledReason reason) {
        if (reason == null) {
            return null;
        }
        return switch (reason) {
            case BLOCKED -> InputDisabledReason.BLOCKED;
            case COUNTERPART_WITHDRAWN -> InputDisabledReason.COUNTERPART_WITHDRAWN;
            case COUNTERPART_RESTRICTED -> InputDisabledReason.COUNTERPART_RESTRICTED;
            case MEMBER_RESTRICTED -> InputDisabledReason.MEMBER_RESTRICTED;
            case COUNTERPART_LEFT -> InputDisabledReason.COUNTERPART_LEFT;
            case OTHER_EXCHANGE_COMPLETED -> InputDisabledReason.OTHER_EXCHANGE_COMPLETED;
        };
    }

    private static LeaveImpact toLeaveImpact(ChatRoomLeaveImpact leaveImpact) {
        return switch (leaveImpact) {
            case NONE -> LeaveImpact.NONE;
            case UNILATERAL_CANCEL -> LeaveImpact.UNILATERAL_CANCEL;
            case COMPLETE_EXCHANGE -> LeaveImpact.COMPLETE_EXCHANGE;
        };
    }
}
