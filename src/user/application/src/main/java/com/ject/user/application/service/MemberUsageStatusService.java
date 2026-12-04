package com.ject.user.application.service;

import com.ject.common.core.time.ServiceTime;
import com.ject.user.application.dto.MemberUsageStatus;
import com.ject.user.application.port.MemberRepository;
import com.ject.user.application.port.ReportRepository;
import com.ject.user.application.query.MemberUsageStatusQuery;
import com.ject.user.domain.domain.Member;
import com.ject.user.domain.exception.MemberNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * 다른 BC에 주는 회원 본인의 이용 상태 조회. 내 정보(MB-2)가 보여주는 노쇼 · 경고 · 이용 제한을 같은 값으로 모아 준다.
 */
@Service
@Transactional(readOnly = true)
public class MemberUsageStatusService implements MemberUsageStatusQuery {

    private final MemberRepository memberRepository;
    private final ReportRepository reportRepository;
    private final NoShowQueryService noShowQueryService;
    private final ServiceTime serviceTime;

    public MemberUsageStatusService(MemberRepository memberRepository, ReportRepository reportRepository,
                                    NoShowQueryService noShowQueryService, ServiceTime serviceTime) {
        this.memberRepository = memberRepository;
        this.reportRepository = reportRepository;
        this.noShowQueryService = noShowQueryService;
        this.serviceTime = serviceTime;
    }

    @Override
    public MemberUsageStatus getUsageStatus(Long memberId) {
        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new MemberNotFoundException(memberId));
        // 탈퇴한 회원은 본인 조회를 할 수 없어 없는 회원과 같게 답한다 (MemberService.getMyInfo와 같음)
        if (member.isWithdrawn()) {
            throw new MemberNotFoundException(memberId);
        }
        Instant now = serviceTime.now();
        return new MemberUsageStatus(noShowQueryService.getSummary(memberId),
                reportRepository.countWarnings(memberId),
                member.isRestrictedAt(now) ? member.getRestrictedUntil() : null);
    }
}
