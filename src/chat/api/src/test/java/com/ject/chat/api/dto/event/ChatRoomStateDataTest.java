package com.ject.chat.api.dto.event;

import com.ject.chat.api.dto.enums.InputDisabledReason;
import com.ject.chat.api.dto.enums.LeaveImpact;
import com.ject.chat.api.dto.enums.RoomStatus;
import com.ject.chat.application.dto.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

@Tag("210-chat-room-state-realtime-sync")
class ChatRoomStateDataTest {

    @Test
    @Tag("AC:210-chat-room-state-realtime-sync:AC-5")
    @DisplayName("CH-2 상세 스냅샷을 #198 ROOM_STATE_UPDATED data로 명시적으로 변환한다")
    void from_mapsRoomDetailSnapshotToAsyncApiContract() {
        ChatRoomDetailResult detail = new ChatRoomDetailResult(5L, 1L,
                ChatRoomAccessStatus.READ_ONLY, ChatInputDisabledReason.COUNTERPART_LEFT,
                new CounterpartDetail(202L, "상대", 3, true), false,
                ChatRoomLeaveImpact.COMPLETE_EXCHANGE, 117L, usageStatus());

        ChatRoomStateData data = ChatRoomStateData.from(detail,
                ChatRoomStateReason.PARTICIPANT_STATUS_CHANGED);

        assertEquals(RoomStatus.READ_ONLY, data.status());
        assertEquals(InputDisabledReason.COUNTERPART_LEFT, data.inputDisabledReason());
        assertEquals(LeaveImpact.COMPLETE_EXCHANGE, data.leaveImpact());
        assertEquals(false, data.notificationEnabled());
        assertEquals(ChatRoomStateReason.PARTICIPANT_STATUS_CHANGED, data.reason());
    }

    @Test
    @DisplayName("입력 가능한 상세 상태는 null 비활성 사유를 유지한다")
    void from_openRoom_keepsNullDisabledReason() {
        ChatRoomDetailResult detail = new ChatRoomDetailResult(5L, 1L,
                ChatRoomAccessStatus.OPEN, null,
                new CounterpartDetail(202L, "상대", 3, false), true,
                ChatRoomLeaveImpact.NONE, null, usageStatus());

        ChatRoomStateData data = ChatRoomStateData.from(detail, ChatRoomStateReason.NOTIFICATION_CHANGED);

        assertEquals(RoomStatus.OPEN, data.status());
        assertNull(data.inputDisabledReason());
        assertEquals(LeaveImpact.NONE, data.leaveImpact());
    }
    private static ChatMemberUsageStatus usageStatus() {
        return new ChatMemberUsageStatus(new ChatNoShowSummary(0, 0), 0, null);
    }
}
