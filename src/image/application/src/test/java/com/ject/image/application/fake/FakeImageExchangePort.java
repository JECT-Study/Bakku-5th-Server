package com.ject.image.application.fake;

import com.ject.image.application.port.ImageExchangePort;

import java.util.HashSet;
import java.util.Set;

public class FakeImageExchangePort implements ImageExchangePort {

    private final Set<String> participants = new HashSet<>();
    private int calls;

    public void givenParticipant(Long exchangeId, Long memberId) {
        participants.add(exchangeId + ":" + memberId);
    }

    @Override
    public boolean isParticipant(Long exchangeId, Long memberId) {
        calls++;
        return participants.contains(exchangeId + ":" + memberId);
    }

    public int calls() {
        return calls;
    }
}
