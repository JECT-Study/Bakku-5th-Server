package com.ject.user.application;

import com.ject.common.core.time.ServiceTime;
import com.ject.user.application.dto.MemberUsageStatus;
import com.ject.user.application.dto.NoShowSummary;
import com.ject.user.application.port.NoShowAppointmentPort.NoShowAppointmentView;
import com.ject.user.application.service.MemberUsageStatusService;
import com.ject.user.application.service.NoShowQueryService;
import com.ject.user.domain.domain.BirthDate;
import com.ject.user.domain.domain.Gender;
import com.ject.user.domain.domain.Member;
import com.ject.user.domain.domain.MemberStatus;
import com.ject.user.domain.domain.Nickname;
import com.ject.user.domain.domain.NoShowRecord;
import com.ject.user.domain.domain.Report;
import com.ject.user.domain.domain.ReportAction;
import com.ject.user.domain.domain.ReportReason;
import com.ject.user.domain.domain.ReportTargetType;
import com.ject.user.domain.domain.SocialProvider;
import com.ject.user.domain.exception.MemberNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MemberUsageStatusServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-04T03:00:00Z");
    private static final Instant JOINED_AT = Instant.parse("2026-11-01T03:00:00Z");

    private FakeMemberRepository memberRepository;
    private FakeReportRepository reportRepository;
    private FakeNoShowRecordRepository noShowRecordRepository;
    private FakeNoShowAppointmentPort noShowAppointmentPort;
    private MemberUsageStatusService memberUsageStatusService;
    private Long memberId;
    private Long counterpartId;

    @BeforeEach
    void setUp() {
        memberRepository = new FakeMemberRepository();
        reportRepository = new FakeReportRepository();
        noShowRecordRepository = new FakeNoShowRecordRepository();
        noShowAppointmentPort = new FakeNoShowAppointmentPort();
        NoShowQueryService noShowQueryService = new NoShowQueryService(noShowRecordRepository,
                noShowAppointmentPort, memberRepository);
        memberUsageStatusService = new MemberUsageStatusService(memberRepository, reportRepository,
                noShowQueryService, new ServiceTime(Clock.fixed(NOW, ZoneId.of("Asia/Seoul"))));
        memberId = saveMember("쿠로미덕후", MemberStatus.ACTIVE, null);
        counterpartId = saveMember("하치와레러버", MemberStatus.ACTIVE, null);
    }

    @Test
    @DisplayName("노쇼 인정 · 확인 중 수와 경고 횟수, 이용 제한 해제 일시를 함께 준다")
    void getUsageStatus() {
        // given
        Instant until = NOW.plusSeconds(7 * 24 * 3600);
        Long restrictedId = saveMember("제한회원", MemberStatus.RESTRICTED, until);
        reported(412L);
        reported(413L);
        confirm(restrictedId, 413L);
        warn(restrictedId);

        // when
        MemberUsageStatus status = memberUsageStatusService.getUsageStatus(restrictedId);

        // then
        assertEquals(new MemberUsageStatus(new NoShowSummary(1, 1), 1, until), status);
    }

    @Test
    @DisplayName("기록이 없으면 노쇼 수와 경고 횟수는 0, 이용 제한 해제 일시는 null")
    void getUsageStatus_empty() {
        // given · when
        MemberUsageStatus status = memberUsageStatusService.getUsageStatus(memberId);

        // then
        assertEquals(new MemberUsageStatus(new NoShowSummary(0, 0), 0, null), status);
    }

    @Test
    @DisplayName("해제 일시가 지난 제한은 제한 중이 아니라 해제 일시를 주지 않는다")
    void getUsageStatus_expiredRestriction() {
        // given
        Long expiredId = saveMember("풀린회원", MemberStatus.RESTRICTED, NOW.minusSeconds(1));

        // when & then
        assertNull(memberUsageStatusService.getUsageStatus(expiredId).restrictedUntil());
    }

    @Test
    @DisplayName("취소된 경고는 횟수에서 빠진다")
    void getUsageStatus_canceledWarning() {
        // given
        Report report = warn(memberId);
        report.resolve(ReportAction.NONE, null, NOW);
        reportRepository.save(report);

        // when & then
        assertEquals(0, memberUsageStatusService.getUsageStatus(memberId).warningCount());
    }

    @Test
    @DisplayName("없는 회원 · 탈퇴한 회원이면 MEMBER_201 예외를 던진다")
    void getUsageStatus_missingMember() {
        // given
        Member withdrawn = memberRepository.findById(counterpartId).orElseThrow();
        withdrawn.withdraw(NOW);
        memberRepository.save(withdrawn);

        // when & then
        assertThrows(MemberNotFoundException.class, () -> memberUsageStatusService.getUsageStatus(999L));
        assertThrows(MemberNotFoundException.class, () -> memberUsageStatusService.getUsageStatus(counterpartId));
    }

    /** 상대가 노쇼로 지목한 약속. 포트 대역은 어느 회원으로 조회해도 같은 목록을 준다 */
    private void reported(Long appointmentId) {
        noShowAppointmentPort.addReported(new NoShowAppointmentView(appointmentId, counterpartId,
                NOW.minusSeconds(86400), "홍대입구역 9번 출구", NOW));
    }

    private void confirm(Long noShowMemberId, Long appointmentId) {
        noShowRecordRepository.saveIfAbsent(NoShowRecord.confirm(noShowMemberId, appointmentId, null, NOW))
                .orElseThrow();
    }

    /** 신고를 경고로 처리해 경고 1회를 남긴다 */
    private Report warn(Long reportedMemberId) {
        Long reportId = reportRepository.saveIfAbsent(Report.create(reportedMemberId + 100, ReportTargetType.MEMBER,
                reportedMemberId, ReportReason.INAPPROPRIATE_CONTENT, null, JOINED_AT)).orElseThrow();
        Report report = reportRepository.findById(reportId).orElseThrow();
        report.resolve(ReportAction.WARNED, null, NOW);
        reportRepository.save(report);
        return report;
    }

    private Long saveMember(String nickname, MemberStatus status, Instant restrictedUntil) {
        Member member = Member.restore(null, SocialProvider.KAKAO, "hash-" + nickname, new Nickname(nickname),
                new BirthDate(LocalDate.of(2001, 3, 15)), Gender.FEMALE, status, restrictedUntil, 0, false,
                JOINED_AT, null, null, JOINED_AT, null);
        return memberRepository.save(member).getId();
    }
}
