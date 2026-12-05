package com.ject.user.application.service;

import com.ject.common.core.time.ServiceTime;
import com.ject.common.event.notification.OperationNoticeKind;
import com.ject.user.application.port.MemberRepository;
import com.ject.user.application.port.NoShowRecordRepository;
import com.ject.user.domain.domain.MannerScore;
import com.ject.user.domain.domain.Member;
import com.ject.user.domain.domain.MemberStatus;
import com.ject.user.domain.domain.NoShowRecord;
import com.ject.user.domain.exception.MemberNotFoundException;
import com.ject.user.domain.exception.NoShowRecordNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;

/**
 * 운영자가 못 만난 이유 기록을 보고 노쇼를 인정 · 취소하는 경로 (F-04-1 · H-02-2 · H-03-1).
 * 관리자 페이지(H)가 없는 동안 쓰는 경로라 화면 없이 요청 한 번으로 처리하고, 결과는 운영 안내 알림으로 알린다.
 *
 * <p>내 노쇼 기록 화면(MB-8)은 약속 일시 · 장소 · 상대가 교환 BC에 있어 출시 후다. 지금은 인정한 사실만 쌓아 둔다.
 */
@Service
@Transactional
public class NoShowOpsService {

    /** 누적 이용 제한을 세는 기간 (P-05-02) */
    private static final Duration RESTRICTION_WINDOW = Duration.ofDays(90);
    private static final int SECOND_NO_SHOW = 2;
    private static final Duration SECOND_NO_SHOW_RESTRICTION = Duration.ofDays(7);
    private static final Duration THIRD_NO_SHOW_RESTRICTION = Duration.ofDays(30);

    private static final Logger log = LoggerFactory.getLogger(NoShowOpsService.class);

    private final NoShowRecordRepository noShowRecordRepository;
    private final MemberRepository memberRepository;
    private final MemberOpsService memberOpsService;
    private final OperationNoticeSender operationNoticeSender;
    private final ServiceTime serviceTime;

    public NoShowOpsService(NoShowRecordRepository noShowRecordRepository, MemberRepository memberRepository,
                            MemberOpsService memberOpsService, OperationNoticeSender operationNoticeSender,
                            ServiceTime serviceTime) {
        this.noShowRecordRepository = noShowRecordRepository;
        this.memberRepository = memberRepository;
        this.memberOpsService = memberOpsService;
        this.operationNoticeSender = operationNoticeSender;
        this.serviceTime = serviceTime;
    }

    /**
     * 노쇼를 인정한다. 매너 지표를 10 내리고 본인에게만 알린다 (F-04-2, F-06-1).
     * 같은 약속을 두 번 인정해도 한 번만 반영한다(운영자가 다시 눌러도 더 깎이지 않는다).
     *
     * @param memo 운영자가 남기는 판단 근거, 없으면 null
     * @throws MemberNotFoundException 없는 회원 · 탈퇴한 회원 (MEMBER_201)
     */
    public void confirm(Long memberId, Long appointmentId, String memo) {
        Member member = getActionable(memberId);
        Instant now = serviceTime.now();
        NoShowRecord existing = noShowRecordRepository.findByMemberIdAndAppointmentId(memberId, appointmentId)
                .orElse(null);
        if (existing != null && existing.isActive()) {
            log.info("운영 조치: 이미 인정된 노쇼. memberId={}, appointmentId={}", memberId, appointmentId);
            return;
        }
        if (existing == null) {
            // 같은 약속을 동시에 두 번 인정하면 늦은 요청은 아무것도 하지 않는다 (결정 C8)
            if (noShowRecordRepository.saveIfAbsent(NoShowRecord.confirm(memberId, appointmentId, memo, now))
                    .isEmpty()) {
                log.info("운영 조치: 이미 인정된 노쇼. memberId={}, appointmentId={}", memberId, appointmentId);
                return;
            }
        } else {
            existing.reconfirm(now);
            noShowRecordRepository.update(existing);
        }
        memberRepository.addMannerScore(memberId, MannerScore.NO_SHOW_POINTS);
        log.info("운영 조치: 노쇼 인정. memberId={}, appointmentId={}", memberId, appointmentId);
        operationNoticeSender.send(memberId, OperationNoticeKind.NO_SHOW_RECORDED);
        restrictIfRepeated(member, now);
    }

    /**
     * 이의 제기가 받아들여져 인정을 취소한다. 매너 지표를 되돌리고 본인에게 알린다 (H-03-1).
     * 이용 제한은 자동으로 풀지 않는다 — 운영자가 제한 해제 경로로 판단한다.
     *
     * @throws MemberNotFoundException        없는 회원 · 탈퇴한 회원 (MEMBER_201)
     * @throws NoShowRecordNotFoundException  인정된 기록이 아닐 때 (NOSHOW_001)
     */
    public void cancel(Long memberId, Long noShowId) {
        getActionable(memberId);
        NoShowRecord record = noShowRecordRepository.findActive(memberId, noShowId)
                .orElseThrow(() -> new NoShowRecordNotFoundException(noShowId));
        record.cancel(serviceTime.now());
        noShowRecordRepository.update(record);
        memberRepository.addMannerScore(memberId, -MannerScore.NO_SHOW_POINTS);
        log.info("운영 조치: 노쇼 인정 취소. memberId={}, noShowId={}", memberId, noShowId);
        operationNoticeSender.send(memberId, OperationNoticeKind.NO_SHOW_CANCELED);
    }

    /**
     * 90일 안에 인정된 노쇼가 2회면 7일, 3회 이상이면 30일 제한한다 (P-05-02).
     * 영구 정지된 회원은 기간 제한으로 내리지 않고, 이미 더 긴 제한이 걸려 있으면 해제일을 앞당기지 않는다.
     */
    private void restrictIfRepeated(Member member, Instant now) {
        if (member.getStatus() == MemberStatus.BANNED) {
            return;
        }
        int count = noShowRecordRepository.countActiveConfirmedSince(member.getId(),
                now.minus(RESTRICTION_WINDOW));
        if (count < SECOND_NO_SHOW) {
            return;
        }
        Duration period = count == SECOND_NO_SHOW ? SECOND_NO_SHOW_RESTRICTION : THIRD_NO_SHOW_RESTRICTION;
        Instant until = now.plus(period);
        Instant current = member.getRestrictedUntil();
        if (current != null && current.isAfter(until)) {
            until = current;
        }
        log.info("운영 조치: 노쇼 누적 이용 제한. memberId={}, count={}, until={}", member.getId(), count, until);
        memberOpsService.restrict(member.getId(), until);
    }

    private Member getActionable(Long memberId) {
        return memberRepository.findById(memberId)
                .filter(member -> !member.isWithdrawn())
                .orElseThrow(() -> new MemberNotFoundException(memberId));
    }
}
