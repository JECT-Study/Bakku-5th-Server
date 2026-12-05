package com.ject.image.infrastructure.adapter;

import com.ject.exchange.application.contract.ExchangeParticipantLookup;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ImageExchangeAdapterTest {

    private final FakeExchangeParticipantLookup lookup = new FakeExchangeParticipantLookup();
    private final ImageExchangeAdapter adapter = new ImageExchangeAdapter(lookup);

    @Test
    @DisplayName("교환 · 회원으로 교환 도메인에 참여자인지 묻고 결과를 그대로 받는다")
    void isParticipant() {
        lookup.answer = true;

        assertTrue(adapter.isParticipant(10L, 3L));
        assertEquals(10L, lookup.receivedExchangeId);
        assertEquals(3L, lookup.receivedMemberId);
    }

    @Test
    @DisplayName("교환 도메인이 참여자가 아니라고 하면 false")
    void isParticipant_notParticipant() {
        lookup.answer = false;

        assertFalse(adapter.isParticipant(10L, 4L));
    }

    private static class FakeExchangeParticipantLookup implements ExchangeParticipantLookup {

        private boolean answer;
        private Long receivedExchangeId;
        private Long receivedMemberId;

        @Override
        public boolean isParticipant(Long exchangeId, Long memberId) {
            receivedExchangeId = exchangeId;
            receivedMemberId = memberId;
            return answer;
        }
    }
}
