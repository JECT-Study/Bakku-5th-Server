package com.ject.user.application.query;

import com.ject.user.application.dto.MarketingConsent;

/**
 * 다른 BC가 마케팅 정보 수신 동의를 읽고 바꾸는 계약 (MB-7). 설정 &gt; 알림의 토글 중 마케팅이 이 값이라
 * 알림 쪽에서 따로 저장하지 않고 이 계약으로 회원 쪽 값을 그대로 쓴다 (NT-5 · NT-6).
 */
public interface MarketingConsentQuery {

    /**
     * @throws com.ject.user.domain.exception.MemberNotFoundException 없는 회원 · 탈퇴한 회원 (MEMBER_201)
     */
    MarketingConsent getConsent(Long memberId);

    /**
     * 같은 값이면 변경 일시를 바꾸지 않는다.
     *
     * @throws com.ject.user.domain.exception.MemberNotFoundException 없는 회원 · 탈퇴한 회원 (MEMBER_201)
     */
    MarketingConsent changeConsent(Long memberId, boolean agreed);
}
