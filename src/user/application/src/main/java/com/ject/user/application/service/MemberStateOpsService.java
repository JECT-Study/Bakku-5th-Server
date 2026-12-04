package com.ject.user.application.service;

import com.ject.user.application.dto.OpsMemberState;
import com.ject.user.application.port.MemberRepository;
import com.ject.user.application.port.ReportRepository;
import com.ject.user.domain.domain.Member;
import com.ject.user.domain.exception.MemberNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 운영자가 조치를 판단할 때 보는 회원 상태 (운영 전용 경로에서만 부른다, PM 12/02).
 * 경고 누적 · 제한 여부 · 노쇼를 한 번에 봐서 DB를 직접 보지 않아도 되게 한다.
 */
@Service
@Transactional(readOnly = true)
public class MemberStateOpsService {

    private final MemberRepository memberRepository;
    private final ReportRepository reportRepository;
    private final NoShowQueryService noShowQueryService;

    public MemberStateOpsService(MemberRepository memberRepository, ReportRepository reportRepository,
                                 NoShowQueryService noShowQueryService) {
        this.memberRepository = memberRepository;
        this.reportRepository = reportRepository;
        this.noShowQueryService = noShowQueryService;
    }

    /**
     * 조치가 왜 막히는지도 알 수 있게 탈퇴한 회원(WITHDRAWN)도 그대로 보여준다.
     * 닉네임 · 생년월일 같은 개인정보는 조치에 필요하지 않아 담지 않는다 (PM 12/04).
     *
     * @throws MemberNotFoundException 없는 회원 (MEMBER_201)
     */
    public OpsMemberState getState(Long memberId) {
        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new MemberNotFoundException(memberId));
        return new OpsMemberState(member.getId(), member.getStatus().name(), member.getRestrictedUntil(),
                reportRepository.countWarnings(memberId), noShowQueryService.getSummary(memberId),
                member.getCompletedCount(), member.getMannerScore().displayed(), member.getCreatedAt());
    }
}
