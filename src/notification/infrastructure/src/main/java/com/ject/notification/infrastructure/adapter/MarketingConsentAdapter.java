package com.ject.notification.infrastructure.adapter;

import com.ject.notification.application.dto.MarketingConsentValue;
import com.ject.notification.application.port.MarketingConsentPort;
import com.ject.user.application.dto.MarketingConsent;
import com.ject.user.application.query.MarketingConsentQuery;
import org.springframework.stereotype.Component;

/**
 * 설정 &gt; 알림의 마케팅 토글을 회원 쪽 값(MB-7)에 연결한다. 알림 설정 테이블에는 저장하지 않는다.
 */
@Component
public class MarketingConsentAdapter implements MarketingConsentPort {

    private final MarketingConsentQuery marketingConsentQuery;

    public MarketingConsentAdapter(MarketingConsentQuery marketingConsentQuery) {
        this.marketingConsentQuery = marketingConsentQuery;
    }

    @Override
    public MarketingConsentValue get(Long memberId) {
        return toValue(marketingConsentQuery.getConsent(memberId));
    }

    @Override
    public MarketingConsentValue change(Long memberId, boolean agreed) {
        return toValue(marketingConsentQuery.changeConsent(memberId, agreed));
    }

    private static MarketingConsentValue toValue(MarketingConsent consent) {
        return new MarketingConsentValue(consent.agreed(), consent.changedAt());
    }
}
