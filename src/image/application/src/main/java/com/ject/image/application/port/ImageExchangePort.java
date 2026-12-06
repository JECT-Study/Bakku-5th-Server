package com.ject.image.application.port;

public interface ImageExchangePort {

    // 교환 신청자 · 게시자면 true, 아니거나 교환이 없으면 false
    boolean isParticipant(Long exchangeId, Long memberId);
}
