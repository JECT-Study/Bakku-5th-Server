package com.ject.user.application.port;

import com.ject.user.domain.domain.Report;
import com.ject.user.domain.domain.ReportStatus;

import java.util.List;
import java.util.Optional;

/**
 * 신고 저장소 출력 포트. 구현은 infrastructure가 담당한다.
 */
public interface ReportRepository {

    /**
     * 같은 신고자가 같은 대상을 신고한 적이 없을 때만 저장한다. 같은 요청이 동시에 와도 한 행만 남는다 (결정 C8).
     *
     * @return 새 신고 id, 이미 신고했으면 empty
     */
    Optional<Long> saveIfAbsent(Report report);

    Optional<Report> findById(Long id);

    /**
     * 처리 기록을 저장한다. 신고 내용 자체는 바뀌지 않는다.
     */
    void save(Report report);

    /**
     * 운영자가 볼 신고 목록. 오래된 신고부터 본다.
     *
     * @param status   PENDING · RESOLVED, null이면 전체
     * @param cursorId 이 id보다 큰 신고부터, null이면 처음부터
     * @param size     가져올 개수
     */
    List<Report> findAllByStatus(ReportStatus status, Long cursorId, int size);

    /**
     * 누적 경고 횟수 (A-03-1). 신고 처리에서 경고로 기록된 건수를 센다.
     */
    int countWarnings(Long memberId);
}
