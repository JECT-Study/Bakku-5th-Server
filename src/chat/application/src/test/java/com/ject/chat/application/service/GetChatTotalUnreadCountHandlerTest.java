package com.ject.chat.application.service;

import com.ject.chat.application.dto.*;
import com.ject.chat.application.dto.query.GetChatTotalUnreadCountQuery;
import com.ject.chat.application.port.ChatMemberPort;
import com.ject.chat.application.port.ChatRoomListReader;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

@Tag("210-chat-room-state-realtime-sync")
class GetChatTotalUnreadCountHandlerTest {

    @Test
    @Tag("AC:210-chat-room-state-realtime-sync:AC-6")
    @Tag("AC:210-chat-room-state-realtime-sync:AC-7")
    @DisplayName("CH-1과 같은 차단 관계 제외 목록으로 전체 안 읽은 수를 조회한다")
    void handle_sumsUnreadCountWithBlockRelatedMembersExcluded() {
        FakeMemberPort memberPort = new FakeMemberPort();
        FakeListReader listReader = new FakeListReader();
        GetChatTotalUnreadCountHandler handler = new GetChatTotalUnreadCountHandler(listReader, memberPort);

        Integer result = handler.handle(new GetChatTotalUnreadCountQuery(101L));

        assertEquals(7, result);
        assertEquals(101L, listReader.viewerId);
        assertEquals(List.of(202L, 303L), listReader.excludedIds);
    }

    private static final class FakeListReader implements ChatRoomListReader {
        Long viewerId;
        List<Long> excludedIds;
        @Override public List<Row> findPage(Condition condition, ChatRoomCursor cursor, int limit) { return List.of(); }
        @Override public int sumUnreadCount(Long viewerId, List<Long> excludedCounterpartIds) {
            this.viewerId = viewerId;
            this.excludedIds = List.copyOf(excludedCounterpartIds);
            return 7;
        }
        @Override public Optional<Row> findByChatRoomId(Long viewerId, Long chatRoomId,
                                                        List<Long> excludedCounterpartIds) {
            return Optional.empty();
        }
    }

    private static final class FakeMemberPort implements ChatMemberPort {
        @Override public ChatMemberInfo getSummary(Long memberId) { throw new UnsupportedOperationException(); }
        @Override public List<ChatMemberInfo> getSummaries(Collection<Long> memberIds) { return List.of(); }
        @Override public boolean isBlocked(Long memberId, Long counterpartId) { return false; }
        @Override public List<Long> getBlockRelatedMemberIds(Long memberId) { return List.of(202L, 303L); }
        @Override public ChatMemberRestriction getRestriction(Long memberId) { return new ChatMemberRestriction(false); }
        @Override public com.ject.chat.application.dto.ChatMemberUsageStatus getUsageStatus(Long memberId) {
            return new com.ject.chat.application.dto.ChatMemberUsageStatus(
                    new com.ject.chat.application.dto.ChatNoShowSummary(0, 0), 0, null);
        }
    }
}
