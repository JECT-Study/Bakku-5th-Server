package com.ject.user.application.service;

import com.ject.common.core.time.ServiceTime;
import com.ject.common.event.member.MemberRestricted;
import com.ject.common.event.notification.OperationNoticeKind;
import com.ject.user.application.port.MemberRepository;
import com.ject.user.application.port.RefreshTokenRepository;
import com.ject.user.domain.domain.Member;
import com.ject.user.domain.exception.MemberNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * 운영자가 신고를 처리할 때 하는 회원 조치 (운영 전용 경로에서만 부른다, PM 12/02).
 * 관리자 페이지(H)가 생기기 전까지 쓰는 경로라 화면 없이 요청 한 번으로 조치하고, 결과는 운영 안내 알림으로 알린다.
 */
@Service
@Transactional
public class MemberOpsService {

    /** 운영 조치는 누가 언제 무엇을 했는지 남겨 심사 · 문의에 답할 수 있게 한다 */
    private static final Logger log = LoggerFactory.getLogger(MemberOpsService.class);

    private final MemberRepository memberRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final OperationNoticeSender operationNoticeSender;
    private final ApplicationEventPublisher eventPublisher;
    private final ServiceTime serviceTime;

    public MemberOpsService(MemberRepository memberRepository, RefreshTokenRepository refreshTokenRepository,
                            OperationNoticeSender operationNoticeSender, ApplicationEventPublisher eventPublisher,
                            ServiceTime serviceTime) {
        this.memberRepository = memberRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.operationNoticeSender = operationNoticeSender;
        this.eventPublisher = eventPublisher;
        this.serviceTime = serviceTime;
    }

    /**
     * 경고. 상태는 바꾸지 않고 경고를 받았음을 알린다. 누적 경고는 신고 처리 기록으로 센다 (A-03-1).
     *
     * @throws MemberNotFoundException 없는 회원 · 탈퇴한 회원 (MEMBER_201)
     */
    public void warn(Long memberId) {
        requireActionable(memberId);
        log.info("운영 조치: 경고. memberId={}", memberId);
        operationNoticeSender.send(memberId, OperationNoticeKind.WARNED);
    }

    /**
     * 경고 취소. 잘못 준 경고를 되돌렸음을 알린다.
     *
     * @throws MemberNotFoundException 없는 회원 · 탈퇴한 회원 (MEMBER_201)
     */
    public void cancelWarning(Long memberId) {
        requireActionable(memberId);
        log.info("운영 조치: 경고 취소. memberId={}", memberId);
        operationNoticeSender.send(memberId, OperationNoticeKind.WARNING_CANCELED);
    }

    /**
     * 기간 이용 제한. 제한 중에도 보기는 되므로 로그인은 그대로 두고 쓰기만 막힌다 (P-05-01).
     * 제한된 회원의 확정 약속은 다른 파트가 {@link MemberRestricted}를 받아 취소한다 (PM 12/02 요청 4).
     *
     * @param until 제한이 풀리는 시각 (7일 · 30일)
     * @throws MemberNotFoundException  없는 회원 · 탈퇴한 회원 (MEMBER_201)
     * @throws IllegalArgumentException 제한이 풀리는 시각이 지금이거나 지난 때
     */
    public void restrict(Long memberId, Instant until) {
        Member member = getMember(memberId);
        Instant now = serviceTime.now();
        member.restrictUntil(until, now);
        memberRepository.save(member);
        log.info("운영 조치: 기간 이용 제한. memberId={}, until={}", memberId, until);
        operationNoticeSender.send(memberId, OperationNoticeKind.RESTRICTED);
        eventPublisher.publishEvent(new MemberRestricted(memberId, until, false, now));
    }

    /**
     * 영구 정지. 다음 요청부터 로그인할 수 없고(MEMBER_003), 리프레시 토큰을 지워 토큰 재발급도 막는다 (A-03-1).
     *
     * @throws MemberNotFoundException 없는 회원 · 탈퇴한 회원 (MEMBER_201)
     */
    public void ban(Long memberId) {
        Member member = getMember(memberId);
        Instant now = serviceTime.now();
        member.ban();
        memberRepository.save(member);
        refreshTokenRepository.deleteAllByMemberId(memberId);
        log.info("운영 조치: 영구 정지. memberId={}", memberId);
        operationNoticeSender.send(memberId, OperationNoticeKind.BANNED);
        eventPublisher.publishEvent(new MemberRestricted(memberId, null, true, now));
    }

    /**
     * 기간 이용 제한 · 영구 정지 해제. 정지로 지운 리프레시 토큰은 되살리지 않으므로 다시 로그인하면 된다.
     * 제한 때 취소한 약속도 되살리지 않아 이벤트를 발행하지 않는다.
     *
     * @throws MemberNotFoundException 없는 회원 · 탈퇴한 회원 (MEMBER_201)
     */
    public void liftRestriction(Long memberId) {
        Member member = getMember(memberId);
        member.liftRestriction();
        memberRepository.save(member);
        log.info("운영 조치: 이용 제한 해제. memberId={}", memberId);
        operationNoticeSender.send(memberId, OperationNoticeKind.RESTRICTION_LIFTED);
    }

    private Member getMember(Long memberId) {
        return memberRepository.findById(memberId)
                .orElseThrow(() -> new MemberNotFoundException(memberId));
    }

    /**
     * 상태를 바꾸지 않는 조치도 조치할 수 있는 회원인지 확인한다. 없는 회원 · 탈퇴한 회원에게는 알리지 않는다.
     */
    private void requireActionable(Long memberId) {
        if (getMember(memberId).isWithdrawn()) {
            throw new MemberNotFoundException(memberId);
        }
    }
}
