package com.ject.user.application.service;

import com.ject.user.application.dto.OpsAccess;
import com.ject.user.application.dto.OpsAccessPage;
import com.ject.user.application.port.OpsAccessLogRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 운영 전용 경로 열람 · 조치 기록 (PM 12/04, 1년 이상 보관).
 * 기록은 운영 경로 필터가 남기고, 운영자는 같은 경로에서 다시 조회한다.
 */
@Service
public class OpsAccessLogService {

    private static final int MAX_SIZE = 100;

    private final OpsAccessLogRepository opsAccessLogRepository;

    public OpsAccessLogService(OpsAccessLogRepository opsAccessLogRepository) {
        this.opsAccessLogRepository = opsAccessLogRepository;
    }

    /**
     * 기록을 남긴다. 실패는 부르는 쪽(필터)이 로그로 남기고 운영 조치는 그대로 통과시킨다.
     */
    @Transactional
    public void record(OpsAccess access) {
        opsAccessLogRepository.save(access);
    }

    /**
     * 열람 기록 목록. 최근 기록부터 주고, 한 번에 최대 100건까지 준다.
     *
     * @param actor  이 운영자의 기록만, null이면 전체
     * @param cursor 지난 쪽의 마지막 기록 id, null이면 처음부터
     */
    @Transactional(readOnly = true)
    public OpsAccessPage getAccesses(String actor, Long cursor, int size) {
        int limited = Math.clamp(size, 1, MAX_SIZE);
        List<OpsAccessPage.OpsAccessItem> found = opsAccessLogRepository.findPage(blankToNull(actor), cursor,
                limited + 1);
        boolean hasNext = found.size() > limited;
        List<OpsAccessPage.OpsAccessItem> page = hasNext ? found.subList(0, limited) : found;
        Long nextCursor = hasNext ? page.getLast().accessId() : null;
        return new OpsAccessPage(page, nextCursor, hasNext);
    }

    private static String blankToNull(String actor) {
        return actor == null || actor.isBlank() ? null : actor.trim();
    }
}
