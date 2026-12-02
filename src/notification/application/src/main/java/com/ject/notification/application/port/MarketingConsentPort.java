package com.ject.notification.application.port;

import com.ject.notification.application.dto.MarketingConsentValue;

/**
 * 마케팅 정보 수신 동의는 회원 쪽(MB-7)에 있는 값이다. 알림 설정 화면에서도 같이 보여 주고 바꿀 수 있어야 해서
 * 알림 설정으로 따로 저장하지 않고 회원 쪽 값을 그대로 읽고 쓴다 (값이 두 군데로 갈라지지 않게 한다).
 */
public interface MarketingConsentPort {

    MarketingConsentValue get(Long memberId);

    MarketingConsentValue change(Long memberId, boolean agreed);
}
