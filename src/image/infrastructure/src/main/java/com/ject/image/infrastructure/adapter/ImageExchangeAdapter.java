package com.ject.image.infrastructure.adapter;

import com.ject.exchange.application.contract.ExchangeParticipantLookup;
import com.ject.image.application.port.ImageExchangePort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ImageExchangeAdapter implements ImageExchangePort {

    private final ExchangeParticipantLookup exchangeParticipantLookup;

    @Override
    public boolean isParticipant(Long exchangeId, Long memberId) {
        return exchangeParticipantLookup.isParticipant(exchangeId, memberId);
    }
}
