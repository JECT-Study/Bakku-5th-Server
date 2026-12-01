package com.ject.user.application.service;

import com.ject.user.application.dto.MarketingConsent;
import com.ject.user.application.port.MemberRepository;
import com.ject.user.application.query.MarketingConsentQuery;
import com.ject.user.domain.domain.Member;
import com.ject.user.domain.exception.MemberNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 다른 BC에 주는 마케팅 정보 수신 동의 조회 · 변경. 바꾸는 쪽은 회원 서비스(MB-7)에 맡겨 값을 바꾸는 길을 하나로 둔다.
 */
@Service
@Transactional(readOnly = true)
public class MarketingConsentService implements MarketingConsentQuery {

    private final MemberRepository memberRepository;
    private final MemberService memberService;

    public MarketingConsentService(MemberRepository memberRepository, MemberService memberService) {
        this.memberRepository = memberRepository;
        this.memberService = memberService;
    }

    @Override
    public MarketingConsent getConsent(Long memberId) {
        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new MemberNotFoundException(memberId));
        if (member.isWithdrawn()) {
            throw new MemberNotFoundException(memberId);
        }
        return new MarketingConsent(member.isMarketingAgreed(), member.getMarketingChangedAt());
    }

    /**
     * 클래스가 읽기 전용이라 쓰기 트랜잭션을 따로 지정한다. 지정하지 않으면 회원 쪽 변경이 읽기 전용 트랜잭션에 합류해 저장되지 않는다.
     */
    @Transactional
    @Override
    public MarketingConsent changeConsent(Long memberId, boolean agreed) {
        return memberService.updateMarketingConsent(memberId, agreed);
    }
}
