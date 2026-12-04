package com.ject.user.application.port;

import com.ject.user.application.dto.OpsAccess;
import com.ject.user.application.dto.OpsAccessPage;

import java.util.List;

public interface OpsAccessLogRepository {

    void save(OpsAccess access);

    /**
     * 열람 기록을 최근 순으로 가져온다.
     *
     * @param actor    이 운영자의 기록만, null이면 전체
     * @param cursorId 이 id보다 작은 기록부터, null이면 처음부터
     * @param size     가져올 개수
     */
    List<OpsAccessPage.OpsAccessItem> findPage(String actor, Long cursorId, int size);
}
