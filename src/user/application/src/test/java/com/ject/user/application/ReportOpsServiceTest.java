package com.ject.user.application;

import com.ject.common.core.time.ServiceTime;
import com.ject.common.event.notification.NotificationRequested;
import com.ject.common.event.notification.OperationNoticeKind;
import com.ject.user.application.dto.ReportPage;
import com.ject.user.application.dto.ResolveReportCommand;
import com.ject.user.application.service.MemberOpsService;
import com.ject.user.application.service.OperationNoticeSender;
import com.ject.user.application.service.ReportOpsService;
import com.ject.user.domain.domain.BirthDate;
import com.ject.user.domain.domain.Gender;
import com.ject.user.domain.domain.Member;
import com.ject.user.domain.domain.MemberStatus;
import com.ject.user.domain.domain.Nickname;
import com.ject.user.domain.domain.Report;
import com.ject.user.domain.domain.ReportReason;
import com.ject.user.domain.domain.ReportTargetType;
import com.ject.user.domain.domain.SocialProvider;
import com.ject.user.domain.exception.InvalidReportResolutionException;
import com.ject.user.domain.exception.MemberNotFoundException;
import com.ject.user.domain.exception.ReportNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReportOpsServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-02T03:00:00Z");
    private static final Instant REPORTED_AT = Instant.parse("2026-12-01T03:00:00Z");
    private static final Instant UNTIL = NOW.plusSeconds(7 * 24 * 60 * 60);

    private FakeReportRepository reportRepository;
    private FakeMemberRepository memberRepository;
    private List<Object> publishedEvents;
    private ReportOpsService reportOpsService;

    @BeforeEach
    void setUp() {
        reportRepository = new FakeReportRepository();
        memberRepository = new FakeMemberRepository();
        publishedEvents = new ArrayList<>();
        ServiceTime serviceTime = new ServiceTime(Clock.fixed(NOW, ZoneId.of("Asia/Seoul")));
        OperationNoticeSender noticeSender = new OperationNoticeSender(publishedEvents::add);
        MemberOpsService memberOpsService = new MemberOpsService(memberRepository, new FakeRefreshTokenRepository(),
                noticeSender, event -> { }, serviceTime);
        reportOpsService = new ReportOpsService(reportRepository, memberOpsService, serviceTime);
    }

    @Test
    @DisplayName("신고 목록은 오래된 순으로 주고 다음 쪽 커서를 알려준다")
    void getReports() {
        // given
        Long reportedId = saveMember("신고당한사람");
        saveReport(1L, reportedId);
        saveReport(2L, reportedId);
        saveReport(3L, reportedId);

        // when
        ReportPage page = reportOpsService.getReports(null, null, 2);

        // then
        assertEquals(2, page.reports().size());
        assertEquals(List.of(1L, 2L), page.reports().stream().map(ReportPage.ReportItem::reportId).toList());
        assertTrue(page.hasNext());
        assertEquals(2L, page.nextCursor());

        ReportPage next = reportOpsService.getReports(null, page.nextCursor(), 2);
        assertEquals(List.of(3L), next.reports().stream().map(ReportPage.ReportItem::reportId).toList());
        assertFalse(next.hasNext());
        assertNull(next.nextCursor());
    }

    @Test
    @DisplayName("처리 상태로 좁혀 처리할 신고만 볼 수 있다")
    void getReportsByStatus() {
        // given
        Long reportedId = saveMember("신고당한사람");
        Long resolvedReportId = saveReport(1L, reportedId);
        saveReport(2L, reportedId);
        reportOpsService.resolve(new ResolveReportCommand(resolvedReportId, "NONE", null, null, null));

        // when
        ReportPage pending = reportOpsService.getReports("PENDING", null, 20);
        ReportPage resolved = reportOpsService.getReports("RESOLVED", null, 20);

        // then
        assertEquals(List.of(2L), pending.reports().stream().map(ReportPage.ReportItem::reportId).toList());
        assertEquals(List.of(resolvedReportId),
                resolved.reports().stream().map(ReportPage.ReportItem::reportId).toList());
        assertEquals("NONE", resolved.reports().getFirst().action());
    }

    @Test
    @DisplayName("목록은 한 번에 100건까지만 준다")
    void getReportsLimitsSize() {
        Long reportedId = saveMember("신고당한사람");
        for (long reporterId = 1; reporterId <= 101; reporterId++) {
            saveReport(reporterId, reportedId);
        }

        assertEquals(100, reportOpsService.getReports(null, null, 500).reports().size());
    }

    @Test
    @DisplayName("경고로 처리하면 기록을 남기고 경고 알림을 보낸다")
    void resolveWithWarning() {
        // given
        Long reportedId = saveMember("신고당한사람");
        Long reportId = saveReport(1L, reportedId);

        // when
        reportOpsService.resolve(new ResolveReportCommand(reportId, "WARNED", null, null, "욕설 확인"));

        // then
        Report report = reportRepository.findById(reportId).orElseThrow();
        assertEquals("RESOLVED", report.getStatus().name());
        assertEquals("WARNED", report.getAction().name());
        assertEquals(NOW, report.getResolvedAt());
        assertEquals("욕설 확인", report.getMemo());
        assertEquals(OperationNoticeKind.WARNED.name(), noticeKindOf(reportedId));
        assertEquals(MemberStatus.ACTIVE, memberRepository.findById(reportedId).orElseThrow().getStatus());
    }

    @Test
    @DisplayName("기간 제한으로 처리하면 회원 상태까지 바꾼다")
    void resolveWithRestriction() {
        // given
        Long reportedId = saveMember("신고당한사람");
        Long reportId = saveReport(1L, reportedId);

        // when
        reportOpsService.resolve(new ResolveReportCommand(reportId, "RESTRICTED", null, UNTIL, null));

        // then
        Member member = memberRepository.findById(reportedId).orElseThrow();
        assertEquals(MemberStatus.RESTRICTED, member.getStatus());
        assertEquals(UNTIL, member.getRestrictedUntil());
        assertEquals(OperationNoticeKind.RESTRICTED.name(), noticeKindOf(reportedId));
    }

    @Test
    @DisplayName("영구 정지로 처리하면 회원을 정지한다")
    void resolveWithBan() {
        Long reportedId = saveMember("신고당한사람");
        Long reportId = saveReport(1L, reportedId);

        reportOpsService.resolve(new ResolveReportCommand(reportId, "BANNED", null, null, null));

        assertEquals(MemberStatus.BANNED, memberRepository.findById(reportedId).orElseThrow().getStatus());
        assertEquals(OperationNoticeKind.BANNED.name(), noticeKindOf(reportedId));
    }

    @Test
    @DisplayName("경고를 취소하면 경고 취소 알림을 보낸다")
    void resolveCancelsWarning() {
        // given
        Long reportedId = saveMember("신고당한사람");
        Long reportId = saveReport(1L, reportedId);
        reportOpsService.resolve(new ResolveReportCommand(reportId, "WARNED", null, null, null));
        publishedEvents.clear();

        // when
        reportOpsService.resolve(new ResolveReportCommand(reportId, "NONE", null, null, "오해였음"));

        // then
        assertEquals(OperationNoticeKind.WARNING_CANCELED.name(), noticeKindOf(reportedId));
        assertEquals("NONE", reportRepository.findById(reportId).orElseThrow().getAction().name());
    }

    @Test
    @DisplayName("조치하지 않기로 하면 알림을 보내지 않는다")
    void resolveWithoutAction() {
        Long reportedId = saveMember("신고당한사람");
        Long reportId = saveReport(1L, reportedId);

        reportOpsService.resolve(new ResolveReportCommand(reportId, "NONE", null, null, null));

        assertTrue(publishedEvents.isEmpty());
    }

    @Test
    @DisplayName("글 삭제는 기록만 남긴다 (삭제는 교환글 모듈에서 한다)")
    void resolveWithContentDeleted() {
        Long reportId = savePostReport();

        reportOpsService.resolve(new ResolveReportCommand(reportId, "CONTENT_DELETED", null, null, "판매 유도"));

        assertEquals("CONTENT_DELETED", reportRepository.findById(reportId).orElseThrow().getAction().name());
        assertTrue(publishedEvents.isEmpty());
    }

    @Test
    @DisplayName("대상 회원이 없는 신고는 조치할 회원을 함께 보내야 한다 (REPORT_006)")
    void resolveNeedsMemberId() {
        // given
        Long reportId = savePostReport();
        Long writerId = saveMember("글쓴사람");

        // when · then
        assertThrows(InvalidReportResolutionException.class, () ->
                reportOpsService.resolve(new ResolveReportCommand(reportId, "WARNED", null, null, null)));
        assertEquals("PENDING", reportRepository.findById(reportId).orElseThrow().getStatus().name());

        reportOpsService.resolve(new ResolveReportCommand(reportId, "WARNED", writerId, null, null));
        assertEquals(OperationNoticeKind.WARNED.name(), noticeKindOf(writerId));
    }

    @Test
    @DisplayName("기간 제한은 해제 일시가 필요하고, 알 수 없는 조치는 받지 않는다 (REPORT_006)")
    void resolveWithInvalidRequest() {
        Long reportedId = saveMember("신고당한사람");
        Long reportId = saveReport(1L, reportedId);

        assertThrows(InvalidReportResolutionException.class, () ->
                reportOpsService.resolve(new ResolveReportCommand(reportId, "RESTRICTED", null, null, null)));
        assertThrows(InvalidReportResolutionException.class, () ->
                reportOpsService.resolve(new ResolveReportCommand(reportId, "DELETE_ACCOUNT", null, null, null)));
        assertEquals("PENDING", reportRepository.findById(reportId).orElseThrow().getStatus().name());
    }

    @Test
    @DisplayName("없는 회원 · 탈퇴한 회원을 지정하면 조치하지 않는다 (MEMBER_201)")
    void resolveWithUnknownMember() {
        // given
        Long reportId = savePostReport();
        Long withdrawnId = saveMember("탈퇴할사람");
        Member withdrawn = memberRepository.findById(withdrawnId).orElseThrow();
        withdrawn.withdraw(NOW);
        memberRepository.save(withdrawn);

        // when · then
        assertThrows(MemberNotFoundException.class, () ->
                reportOpsService.resolve(new ResolveReportCommand(reportId, "WARNED", 999L, null, null)));
        assertThrows(MemberNotFoundException.class, () ->
                reportOpsService.resolve(new ResolveReportCommand(reportId, "WARNED", withdrawnId, null, null)));
        assertTrue(publishedEvents.isEmpty());
    }

    @Test
    @DisplayName("없는 신고는 처리하지 않는다 (REPORT_005)")
    void resolveMissingReport() {
        assertThrows(ReportNotFoundException.class, () ->
                reportOpsService.resolve(new ResolveReportCommand(999L, "NONE", null, null, null)));
    }

    private String noticeKindOf(Long memberId) {
        assertEquals(1, publishedEvents.size());
        NotificationRequested event = (NotificationRequested) publishedEvents.getFirst();
        assertEquals(List.of(memberId), event.receiverIds());
        return event.params().get(NotificationRequested.OPERATION_NOTICE_KIND);
    }

    /** 신고자 id는 신고당한 회원과 겹치지 않게 100을 더해 쓴다 */
    private Long saveReport(Long reporterId, Long reportedMemberId) {
        return reportRepository.saveIfAbsent(Report.create(reporterId + 100, ReportTargetType.MEMBER, reportedMemberId,
                ReportReason.INAPPROPRIATE_CONTENT, null, REPORTED_AT)).orElseThrow();
    }

    private Long savePostReport() {
        return reportRepository.saveIfAbsent(Report.create(101L, ReportTargetType.POST, 10L,
                ReportReason.SALES_INDUCEMENT, null, REPORTED_AT)).orElseThrow();
    }

    private Long saveMember(String nickname) {
        Member member = Member.restore(null, SocialProvider.KAKAO, "hash-" + nickname, new Nickname(nickname),
                new BirthDate(LocalDate.of(2001, 3, 15)), Gender.FEMALE, MemberStatus.ACTIVE, null, 0, false,
                REPORTED_AT, null, null, REPORTED_AT, null);
        return memberRepository.save(member).getId();
    }
}
