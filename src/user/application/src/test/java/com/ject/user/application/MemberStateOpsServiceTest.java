package com.ject.user.application;

import com.ject.user.application.dto.OpsMemberState;
import com.ject.user.application.service.MemberStateOpsService;
import com.ject.user.application.service.NoShowQueryService;
import com.ject.user.domain.domain.BirthDate;
import com.ject.user.domain.domain.Gender;
import com.ject.user.domain.domain.Member;
import com.ject.user.domain.domain.MemberStatus;
import com.ject.user.domain.domain.Nickname;
import com.ject.user.domain.domain.Report;
import com.ject.user.domain.domain.ReportAction;
import com.ject.user.domain.domain.ReportReason;
import com.ject.user.domain.domain.ReportStatus;
import com.ject.user.domain.domain.ReportTargetType;
import com.ject.user.domain.domain.SocialProvider;
import com.ject.user.domain.exception.MemberNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MemberStateOpsServiceTest {

    private static final Instant JOINED_AT = Instant.parse("2026-11-01T03:00:00Z");
    private static final Instant RESTRICTED_UNTIL = Instant.parse("2026-12-12T03:00:00Z");

    private FakeMemberRepository memberRepository;
    private FakeReportRepository reportRepository;
    private MemberStateOpsService memberStateOpsService;
    private long warningSequence = 2;

    @BeforeEach
    void setUp() {
        memberRepository = new FakeMemberRepository();
        reportRepository = new FakeReportRepository();
        memberStateOpsService = new MemberStateOpsService(memberRepository, reportRepository,
                new NoShowQueryService(new FakeNoShowRecordRepository(), new FakeNoShowAppointmentPort(),
                        memberRepository));
    }

    @Test
    @DisplayName("제한 중인 회원은 상태 · 해제 일시 · 누적 경고를 함께 준다")
    void getState() {
        // given
        Long memberId = saveMember(MemberStatus.RESTRICTED, RESTRICTED_UNTIL);
        saveWarning(memberId);
        saveWarning(memberId);

        // when
        OpsMemberState state = memberStateOpsService.getState(memberId);

        // then
        assertEquals("RESTRICTED", state.status());
        assertEquals(RESTRICTED_UNTIL, state.restrictedUntil());
        assertEquals(2, state.warningCount());
        assertEquals(0, state.noShow().confirmedCount());
        assertEquals(JOINED_AT, state.createdAt());
    }

    @Test
    @DisplayName("탈퇴한 회원도 그대로 보여줘 조치가 왜 막히는지 알 수 있게 한다")
    void getState_withdrawnMember() {
        // given
        Long memberId = saveMember(MemberStatus.WITHDRAWN, null);

        // when
        OpsMemberState state = memberStateOpsService.getState(memberId);

        // then
        assertEquals("WITHDRAWN", state.status());
        assertNull(state.restrictedUntil());
    }

    @Test
    @DisplayName("없는 회원은 MEMBER_201")
    void getState_notFound() {
        assertThrows(MemberNotFoundException.class, () -> memberStateOpsService.getState(999L));
    }

    private Long saveMember(MemberStatus status, Instant restrictedUntil) {
        Member member = Member.restore(null, SocialProvider.KAKAO, "hash-" + status, new Nickname("쿠로미덕후"),
                new BirthDate(LocalDate.of(2001, 3, 15)), Gender.FEMALE, status, restrictedUntil, 0, false,
                JOINED_AT, null, null, JOINED_AT, null);
        return memberRepository.save(member).getId();
    }

    private void saveWarning(Long memberId) {
        Report report = Report.restore(null, warningSequence++, ReportTargetType.MEMBER, memberId,
                ReportReason.INAPPROPRIATE_CONTENT, null, memberId, JOINED_AT, ReportStatus.RESOLVED, ReportAction.WARNED,
                JOINED_AT, null);
        reportRepository.saveIfAbsent(report);
    }
}
