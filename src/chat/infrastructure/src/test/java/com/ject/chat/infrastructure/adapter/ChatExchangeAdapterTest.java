package com.ject.chat.infrastructure.adapter;

import com.ject.chat.application.dto.ChatLeaveExchangeAction;
import com.ject.chat.application.dto.ChatLeaveExchangeResult;
import com.ject.exchange.application.contract.ChatRoomExchangeQuery;
import com.ject.exchange.application.contract.ChatRoomExchangeState;
import com.ject.exchange.application.contract.ChatRoomLeaveAction;
import com.ject.exchange.application.contract.ChatRoomLeaveCommand;
import com.ject.exchange.application.contract.ChatRoomLeaveResult;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

@Tag("183-chatroom-exit-exchange")
class ChatExchangeAdapterTest {

    @Test
    @Tag("AC:183-chatroom-exit-exchange:AC-15")
    @DisplayName("exchange 나가기 계약의 action과 완료 게시글 ID를 chat 타입으로 변환한다")
    void leave_mapsExchangeContractResult() {
        ChatRoomLeaveCommand command = (exchangeId, memberId) ->
                new ChatRoomLeaveResult(ChatRoomLeaveAction.EXCHANGE_COMPLETED, List.of(10L, 20L));
        ChatExchangeAdapter adapter = new ChatExchangeAdapter(unusedQuery(), command);

        ChatLeaveExchangeResult result = adapter.leave(1L, 101L);

        assertEquals(ChatLeaveExchangeAction.EXCHANGE_COMPLETED, result.action());
        assertEquals(List.of(10L, 20L), result.completedPostIds());
    }

    @Test
    @Tag("AC:183-chatroom-exit-exchange:AC-14")
    @DisplayName("exchange 나가기 계약의 예외를 삼키거나 변환하지 않는다")
    void leave_propagatesContractFailure() {
        RuntimeException failure = new RuntimeException("exchange failure");
        ChatRoomLeaveCommand command = (exchangeId, memberId) -> { throw failure; };
        ChatExchangeAdapter adapter = new ChatExchangeAdapter(unusedQuery(), command);

        RuntimeException thrown = assertThrows(RuntimeException.class, () -> adapter.leave(1L, 101L));

        assertSame(failure, thrown);
    }

    private static ChatRoomExchangeQuery unusedQuery() {
        return new ChatRoomExchangeQuery() {
            @Override
            public ChatRoomExchangeState getChatRoomState(Long exchangeId, Long viewerId) {
                throw new UnsupportedOperationException();
            }
        };
    }
}
