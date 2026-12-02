package com.ject.user.infrastructure.persistence.mapper;

import com.ject.user.application.port.ReportRepository;
import com.ject.user.domain.domain.Report;
import com.ject.user.domain.domain.ReportStatus;
import com.ject.user.infrastructure.persistence.entity.ReportJpaEntity;
import com.ject.user.infrastructure.persistence.repository.ReportJpaRepository;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class ReportRepositoryAdapter implements ReportRepository {

    private final ReportJpaRepository reportJpaRepository;

    public ReportRepositoryAdapter(ReportJpaRepository reportJpaRepository) {
        this.reportJpaRepository = reportJpaRepository;
    }

    @Override
    public Optional<Long> saveIfAbsent(Report report) {
        return reportJpaRepository.insertIfAbsent(report.getReporterId(), report.getTargetType().name(),
                report.getTargetId(), report.getReason().name(), report.getDetail(), report.getReportedMemberId(),
                report.getReportedAt());
    }

    @Override
    public Optional<Report> findById(Long id) {
        return reportJpaRepository.findById(id).map(ReportJpaEntity::toDomain);
    }

    @Override
    public void save(Report report) {
        reportJpaRepository.findById(report.getId()).ifPresent(entity ->
                entity.applyResolution(report.getStatus(), report.getAction(), report.getResolvedAt(),
                        report.getMemo()));
    }

    @Override
    public int countWarnings(Long memberId) {
        return (int) reportJpaRepository.countWarnings(memberId);
    }

    @Override
    public List<Report> findAllByStatus(ReportStatus status, Long cursorId, int size) {
        return reportJpaRepository.findPage(status, cursorId, Limit.of(size)).stream()
                .map(ReportJpaEntity::toDomain)
                .toList();
    }
}
