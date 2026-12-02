package com.ject.user.application;

import com.ject.user.application.port.ReportRepository;
import com.ject.user.domain.domain.Report;
import com.ject.user.domain.domain.ReportAction;
import com.ject.user.domain.domain.ReportStatus;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

class FakeReportRepository implements ReportRepository {

    private final Map<Long, Report> store = new LinkedHashMap<>();
    private long sequence = 0;

    @Override
    public Optional<Long> saveIfAbsent(Report report) {
        boolean exists = store.values().stream()
                .anyMatch(saved -> Objects.equals(saved.getReporterId(), report.getReporterId())
                        && saved.getTargetType() == report.getTargetType()
                        && Objects.equals(saved.getTargetId(), report.getTargetId()));
        if (exists) {
            return Optional.empty();
        }
        long id = ++sequence;
        store.put(id, withId(id, report));
        return Optional.of(id);
    }

    @Override
    public Optional<Report> findById(Long id) {
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public void save(Report report) {
        store.put(report.getId(), report);
    }

    @Override
    public List<Report> findAllByStatus(ReportStatus status, Long cursorId, int size) {
        return store.values().stream()
                .filter(report -> status == null || report.getStatus() == status)
                .filter(report -> cursorId == null || report.getId() > cursorId)
                .sorted((a, b) -> Long.compare(a.getId(), b.getId()))
                .limit(size)
                .toList();
    }

    @Override
    public int countWarnings(Long memberId) {
        return (int) store.values().stream()
                .filter(report -> Objects.equals(report.getReportedMemberId(), memberId))
                .filter(report -> report.getAction() == ReportAction.WARNED)
                .count();
    }

    List<Report> saved() {
        return new ArrayList<>(store.values());
    }

    private static Report withId(Long id, Report report) {
        return Report.restore(id, report.getReporterId(), report.getTargetType(), report.getTargetId(),
                report.getReason(), report.getDetail(), report.getReportedMemberId(), report.getReportedAt(),
                report.getStatus(), report.getAction(), report.getResolvedAt(), report.getMemo());
    }
}
