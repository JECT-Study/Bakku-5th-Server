package com.ject.chat.application.event;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * {@code ChatTimelineMessageService}가 카드·시스템 메시지를 실제로 저장·갱신했을 때만 발행한다 (#277).
 * chat api listener가 커밋 뒤 이 변경을 현재 참여자별 {@code ROOM_STATE_UPDATED}로 매핑해 발행한다. chat
 * 타임라인 트랜잭션 안에서 발행한다
 */
public record ChatRoomStateChanged(List<Long> chatRoomIds, ChatRoomStateChangeReason reason) {

    public ChatRoomStateChanged {
        Objects.requireNonNull(chatRoomIds);
        chatRoomIds.forEach(Objects::requireNonNull);
        Objects.requireNonNull(reason);
        chatRoomIds = dedupePreservingOrder(chatRoomIds);
    }

    private static List<Long> dedupePreservingOrder(List<Long> chatRoomIds) {
        Set<Long> seen = new LinkedHashSet<>(chatRoomIds);
        return List.copyOf(new ArrayList<>(seen));
    }
}
