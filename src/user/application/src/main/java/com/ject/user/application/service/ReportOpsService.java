package com.ject.user.application.service;

import com.ject.common.core.time.ServiceTime;
import com.ject.common.event.notification.OperationNoticeKind;
import com.ject.user.application.dto.ReportPage;
import com.ject.user.application.dto.ResolveReportCommand;
import com.ject.user.application.port.ReportRepository;
import com.ject.user.domain.domain.Report;
import com.ject.user.domain.domain.ReportAction;
import com.ject.user.domain.domain.ReportStatus;
import com.ject.user.domain.exception.InvalidReportResolutionException;
import com.ject.user.domain.exception.ReportNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 운영자가 신고를 보고 처리하는 경로 (운영 전용, PM 12/02).
 * 관리자 페이지(H)가 없는 동안 목록을 보고 조치를 기록하며, 회원 조치는 {@link MemberOpsService}에 맡긴다.
 */
@Service
@Transactional
public class ReportOpsService {

    /** 처리 기록은 테이블에도 남지만, 조치 흐름을 쫓을 수 있게 로그로도 남긴다 */
    private static final Logger log = LoggerFactory.getLogger(ReportOpsService.class);

    private static final int MAX_SIZE = 100;

    private final ReportRepository reportRepository;
    private final MemberOpsService memberOpsService;
    private final OperationNoticeSender operationNoticeSender;
    private final ServiceTime serviceTime;

    public ReportOpsService(ReportRepository reportRepository, MemberOpsService memberOpsService,
                            OperationNoticeSender operationNoticeSender, ServiceTime serviceTime) {
        this.reportRepository = reportRepository;
        this.memberOpsService = memberOpsService;
        this.operationNoticeSender = operationNoticeSender;
        this.serviceTime = serviceTime;
    }

    /**
     * 신고 목록. 처리할 신고부터 보도록 오래된 순으로 주고, 한 번에 최대 100건까지 준다.
     *
     * @param status 처리 상태로 좁힌다, null이면 전체
     * @param cursor 지난 쪽의 마지막 신고 id, null이면 처음부터
     */
    @Transactional(readOnly = true)
    public ReportPage getReports(String status, Long cursor, int size) {
        int limited = Math.clamp(size, 1, MAX_SIZE);
        List<Report> reports = reportRepository.findAllByStatus(statusOf(status), cursor, limited + 1);
        boolean hasNext = reports.size() > limited;
        List<Report> page = hasNext ? reports.subList(0, limited) : reports;
        List<ReportPage.ReportItem> items = page.stream()
                .map(report -> new ReportPage.ReportItem(report.getId(), report.getStatus().name(),
                        report.getAction() == null ? null : report.getAction().name(),
                        report.getTargetType().name(), report.getTargetId(), report.getReason().name(),
                        report.getDetail(), report.getReporterId(), report.getReportedMemberId(),
                        report.getReportedAt(), report.getResolvedAt(), report.getMemo()))
                .toList();
        Long nextCursor = hasNext ? items.getLast().reportId() : null;
        return new ReportPage(items, nextCursor, hasNext);
    }

    /**
     * 신고를 처리한다. 조치를 신고에 기록하고, 회원 조치가 필요한 조치면 함께 실행한다.
     * 이미 처리한 신고도 다시 처리해 조치를 바꿀 수 있고, 경고였다가 조치하지 않기로 바뀌면 경고 취소를 알린다.
     *
     * @throws ReportNotFoundException           없는 신고 (REPORT_005)
     * @throws InvalidReportResolutionException  조치에 필요한 값이 없을 때 (REPORT_006)
     */
    public void resolve(ResolveReportCommand command) {
        Report report = reportRepository.findById(command.reportId())
                .orElseThrow(() -> new ReportNotFoundException(command.reportId()));
        ReportAction action = actionOf(command.action());
        Long memberId = memberIdFor(report, action, command);

        boolean warningCanceled = report.resolve(action, command.memo(), serviceTime.now());
        reportRepository.save(report);
        log.info("신고 처리. reportId={}, action={}, memberId={}", report.getId(), action, memberId);

        switch (action) {
            case WARNED -> operationNoticeSender.send(memberId, OperationNoticeKind.WARNED);
            case RESTRICTED -> memberOpsService.restrict(memberId, command.until());
            case BANNED -> memberOpsService.ban(memberId);
            // 조치하지 않기로 했는데 경고였다면 경고를 되돌린다
            case NONE -> {
                if (warningCanceled && memberId != null) {
                    operationNoticeSender.send(memberId, OperationNoticeKind.WARNING_CANCELED);
                }
            }
            // 삭제 자체는 교환글 모듈의 운영 경로에서 한다 (#224). 여기서는 처리 기록만 남긴다
            case CONTENT_DELETED -> { }
        }
    }

    /**
     * 조치할 회원을 정한다. 신고에 신고당한 회원이 있으면 그 회원이고, 없으면 운영자가 지정한 회원이다.
     * 회원 신고는 신고 시점에 대상이 정해지고, 교환글 · 채팅방 신고는 대상 확인이 출시 후로 미뤄져 비어 있다 (PM 12/02).
     */
    private Long memberIdFor(Report report, ReportAction action, ResolveReportCommand command) {
        Long memberId = report.getReportedMemberId() != null ? report.getReportedMemberId() : command.memberId();
        boolean needsMember = action == ReportAction.WARNED
                || action == ReportAction.RESTRICTED
                || action == ReportAction.BANNED;
        if (needsMember && memberId == null) {
            throw new InvalidReportResolutionException(
                    "이 신고는 대상 회원이 정해지지 않아 조치할 회원(memberId)을 함께 보내야 합니다. reportId=" + report.getId());
        }
        if (action == ReportAction.RESTRICTED && command.until() == null) {
            throw new InvalidReportResolutionException(
                    "기간 이용 제한은 해제 일시(until)가 필요합니다. reportId=" + report.getId());
        }
        return memberId;
    }

    private static ReportStatus statusOf(String status) {
        return status == null ? null : ReportStatus.valueOf(status);
    }

    private static ReportAction actionOf(String action) {
        try {
            return ReportAction.valueOf(action);
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new InvalidReportResolutionException("알 수 없는 조치입니다. action=" + action);
        }
    }
}
